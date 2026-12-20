package app.aaral.vault.media

/**
 * Pure decision logic for deleting DOCUMENT originals after locking
 * (no Android APIs, unit-tested).
 *
 * Why this exists (v0.6.5): locking a document picked through
 * ACTION_OPEN_DOCUMENT only ever tried (1) granted folder access,
 * (2) DocumentsContract.deleteDocument on the picker URI, and
 * (3) direct path delete when the auto-delete switch was ON and All
 * files access was granted. On Xiaomi/HyperOS the picker often hands
 * back a URI without a write grant (or a provider that does not
 * support delete), so (2) throws/false, (3) never ran with the switch
 * off, and documents — unlike photos — had no MediaStore
 * createDeleteRequest consent fallback at all. The original stayed in
 * the file manager.
 *
 * The delete order is fixed and every step needs the consent that
 * belongs to it; nothing here ever deletes silently beyond what the
 * user already granted:
 *   a. granted folder access (user granted the folder in Settings)
 *   b. SAF deleteDocument (the picker's own write grant)
 *   c. All files access path delete — silently only when the
 *      auto-delete switch is ON (that switch IS the consent);
 *      with the switch off it needs an explicit explanation dialog
 *      first, never a silent bypass of the switch
 *   d. MediaStore batch createDeleteRequest (Android's consent
 *      popup, preceded by Aaral's English explanation)
 *   e. manual: tell the user plainly the original is still there
 *
 * Callers must only pass originals whose encrypted copy already
 * verified byte-for-byte (SHA-256). This object never decides that.
 */
object DocumentDelete {

    /**
     * What we know about one verified original. [relativePath] is the
     * folder under primary storage ("Download", "Documents/Sub", ""
     * for the storage root) or null when unknown. [size] is the
     * verified plaintext size in bytes, or -1 when unknown.
     */
    data class Identity(
        val relativePath: String?,
        val displayName: String?,
        val size: Long
    )

    /**
     * One MediaStore row that might be the original. [collection] is
     * a caller label ("downloads", "files", "images", ...) used only
     * to build the row URI; [id] is the MediaStore _ID, shared across
     * collections for the same file.
     */
    data class Row(
        val id: Long,
        val collection: String,
        val relativePath: String?,
        val displayName: String?,
        val size: Long
    )

    enum class Step {
        FOLDER_ACCESS,
        SAF_DELETE,
        /** Switch ON + All files access: the switch is the consent. */
        ALL_FILES_DIRECT,
        /** All files access granted but switch OFF: ask first. */
        ALL_FILES_WITH_CONSENT,
        MEDIASTORE_CONSENT,
        MANUAL
    }

    /**
     * The ordered delete steps available for one original. MANUAL is
     * always the last resort. With the auto-delete switch off there
     * is never an ALL_FILES_DIRECT step, even when All files access
     * is granted — that path is ALL_FILES_WITH_CONSENT or the
     * MediaStore consent popup.
     */
    fun plan(
        folderAccessCovers: Boolean,
        safDeletable: Boolean,
        autoDeleteDirect: Boolean,
        allFilesAccess: Boolean,
        hasKnownPath: Boolean,
        hasMediaRow: Boolean
    ): List<Step> {
        val steps = mutableListOf<Step>()
        if (folderAccessCovers) steps.add(Step.FOLDER_ACCESS)
        if (safDeletable) steps.add(Step.SAF_DELETE)
        if (hasKnownPath && autoDeleteDirect) {
            steps.add(Step.ALL_FILES_DIRECT)
        } else if (hasKnownPath && allFilesAccess) {
            steps.add(Step.ALL_FILES_WITH_CONSENT)
        }
        if (hasMediaRow) steps.add(Step.MEDIASTORE_CONSENT)
        steps.add(Step.MANUAL)
        return steps
    }

    /**
     * Normalises a relative folder path for comparison: trims
     * slashes, folds the "Downloads" spelling MediaStore sometimes
     * uses into "Download". Null stays null (unknown); "" means the
     * storage root. Returns null for unsafe paths (".." segments).
     */
    fun normalizeRelativePath(raw: String?): String? {
        if (raw == null) return null
        val segments = raw.replace('\\', '/').split('/')
            .map { it.trim() }.filter { it.isNotEmpty() && it != "." }
        if (segments.any { it == ".." }) return null
        if (segments.isEmpty()) return ""
        val root = if (segments[0].equals("Downloads", ignoreCase = true)) {
            "Download"
        } else {
            segments[0]
        }
        return (listOf(root) + segments.drop(1)).joinToString("/")
    }

    /**
     * (relativePath, displayName) from a primary-storage SAF document
     * id such as "primary:Download/Sub/file.pdf" ->
     * ("Download/Sub", "file.pdf"), or "primary:file.pdf" ->
     * ("", "file.pdf"). Unlike MediaNames.relativePathFromDocId this
     * does not restrict the top-level folder: documents legitimately
     * live under Android/media/..., MIUI/... and other roots the
     * unlock-origin sanitiser rejects, and refusing to even name
     * their path was one reason they never got deleted. Null for
     * non-primary volumes, empty names and ".." traversal.
     */
    fun rawPathFromDocId(docId: String?): Pair<String, String>? {
        if (docId.isNullOrBlank()) return null
        if (!docId.substringBefore(':', "").equals("primary", true)) {
            return null
        }
        val path = docId.substringAfter(':', "")
        if (path.isEmpty()) return null
        val name = path.substringAfterLast('/')
        if (name.isEmpty() || name == "." || name == ".." ||
            name.contains('\\')
        ) return null
        val parent = path.substringBeforeLast('/', "")
        val rel = normalizeRelativePath(parent) ?: return null
        return rel to name
    }

    /**
     * True only when a MediaStore row is provably the same file:
     * RELATIVE_PATH, DISPLAY_NAME and SIZE must ALL match. Unknown
     * identity path/name/size never matches — a wrong file must
     * never be offered for deletion.
     */
    fun matches(identity: Identity, row: Row): Boolean {
        val identityRel = normalizeRelativePath(identity.relativePath)
            ?: return false
        val rowRel = normalizeRelativePath(row.relativePath ?: "")
            ?: return false
        if (!identityRel.equals(rowRel, ignoreCase = true)) return false
        val identityName = identity.displayName?.trim().orEmpty()
        val rowName = row.displayName?.trim().orEmpty()
        if (identityName.isEmpty() || rowName.isEmpty()) return false
        if (!identityName.equals(rowName, ignoreCase = true)) return false
        if (identity.size < 0 || row.size < 0) return false
        return identity.size == row.size
    }

    /**
     * The single MediaStore row provably identical to [identity], or
     * null. The same file appears in several collections (Downloads
     * and Files share the _ID), so rows are de-duplicated by id
     * first, keeping the caller's collection preference order. Two
     * DIFFERENT files matching name+path+size are ambiguous and
     * return null: neither is offered for deletion.
     */
    fun matchRow(identity: Identity, rows: List<Row>): Row? {
        val byId = LinkedHashMap<Long, Row>()
        for (row in rows) {
            if (!byId.containsKey(row.id)) byId[row.id] = row
        }
        val matched = byId.values.filter { matches(identity, it) }
        return if (matched.size == 1) matched[0] else null
    }

    /**
     * Maps a document-delete batch outcome to the deleteStatus the UI
     * reports: deleted | partial | kept | declined | unsupported |
     * none. "kept" means the user chose Keep originals; "declined"
     * means Android's consent popup was refused; "unsupported" means
     * no path could delete and the user must do it manually. Any
     * original left behind makes the batch at best "partial" once
     * something was deleted — never a plain success.
     */
    fun statusFor(
        deleted: Int,
        total: Int,
        keptByUser: Boolean = false,
        declinedConsent: Boolean = false
    ): String = when {
        total == 0 -> "none"
        deleted >= total -> "deleted"
        deleted > 0 -> "partial"
        keptByUser -> "kept"
        declinedConsent -> "declined"
        else -> "unsupported"
    }
}
