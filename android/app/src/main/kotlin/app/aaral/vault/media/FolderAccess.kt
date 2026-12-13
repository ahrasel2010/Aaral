package app.aaral.vault.media

/**
 * Pure logic for SAF folder access ("folder permission").
 *
 * The user can grant Aaral lasting read/write access to a folder
 * (e.g. DCIM, Pictures, Movies) through Android's folder picker
 * (ACTION_OPEN_DOCUMENT_TREE + persistable URI permission). Files
 * inside a granted folder can then be deleted after locking WITHOUT
 * Android's per-batch "Allow delete?" consent popup and WITHOUT the
 * powerful All files access permission. This is the Play-Store-safe
 * popup-free path.
 *
 * A granted tree is identified by its document id, e.g.
 * "primary:DCIM" or "primary:Pictures/WhatsApp" on internal storage.
 * A gallery file is identified by its MediaStore RELATIVE_PATH plus
 * display name, e.g. "DCIM/Camera" + "IMG_0001.jpg". This object maps
 * between the two so MainActivity can build a document URI inside the
 * granted tree and delete it via DocumentsContract.
 *
 * Android 11+ does not let users grant the Download folder (or the
 * storage root, Android/data, Android/obb) this way, so files from
 * there still use the consent-dialog path.
 */
object FolderAccess {

    /** Relative path part of a tree document id, or null if not primary storage. */
    fun treeRelativePath(treeDocId: String): String? {
        val colon = treeDocId.indexOf(':')
        if (colon < 0) return null
        val volume = treeDocId.substring(0, colon)
        if (!volume.equals("primary", ignoreCase = true)) return null
        val path = treeDocId.substring(colon + 1).trim('/')
        // The storage root itself can never be granted on Android 11+;
        // treat an empty path as unusable rather than "everything".
        return path.ifEmpty { null }
    }

    /** Friendly label for a granted tree, e.g. "DCIM" or "Pictures/WhatsApp". */
    fun treeLabel(treeDocId: String): String =
        treeRelativePath(treeDocId) ?: treeDocId.substringAfter(':', treeDocId)

    /**
     * True when [relativePath] (a MediaStore RELATIVE_PATH such as
     * "DCIM/Camera") is inside the granted tree [treeDocId].
     * Comparison is case-insensitive because MediaStore and SAF do not
     * always agree on folder-name casing.
     */
    fun covers(treeDocId: String, relativePath: String?): Boolean {
        val tree = treeRelativePath(treeDocId) ?: return false
        val rel = relativePath?.trim('/')?.ifEmpty { null } ?: return false
        return rel.equals(tree, ignoreCase = true) ||
            rel.startsWith("$tree/", ignoreCase = true)
    }

    /**
     * Document id of a file inside a granted tree, for
     * DocumentsContract.buildDocumentUriUsingTree. Null when the file
     * is not inside the tree or the name is unsafe.
     */
    fun documentIdFor(treeDocId: String, relativePath: String?,
                      displayName: String?): String? {
        if (!covers(treeDocId, relativePath)) return null
        val name = displayName?.trim().orEmpty()
        if (name.isEmpty() || name.contains('/') || name.contains('\\') ||
            name == "." || name == ".."
        ) return null
        val rel = relativePath!!.trim('/')
        return "primary:$rel/$name"
    }

    /** First granted tree covering [relativePath], or null. */
    fun coveringTree(treeDocIds: List<String>, relativePath: String?): String? =
        treeDocIds.firstOrNull { covers(it, relativePath) }
}
