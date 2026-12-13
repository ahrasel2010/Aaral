package app.aaral.vault.media

/**
 * Pure helpers for the lock/unlock flows (no Android APIs, unit-tested):
 * where an unlocked file goes back to, and how its display name is made
 * safe and collision-free.
 */
object MediaNames {

    enum class Target {
        /** Pictures/Aaral — images and videos, visible in the gallery. */
        GALLERY,

        /** Downloads/Aaral — PDFs and every other file type. */
        DOWNLOADS
    }

    fun targetFor(mime: String): Target =
        if (mime.startsWith("image/") || mime.startsWith("video/")) {
            Target.GALLERY
        } else {
            Target.DOWNLOADS
        }

    private val ALLOWED_ROOTS = setOf(
        "DCIM", "Pictures", "Movies", "Download", "Documents",
        "Music", "Recordings", "Podcasts", "Audiobooks"
    )

    /**
     * Validates a stored original RELATIVE_PATH (e.g. "DCIM/Camera",
     * "Pictures/WhatsApp"). Returns the cleaned path, or null when it is
     * missing/unsafe (path traversal, unknown root, empty segments) so the
     * caller falls back to the default Aaral folder.
     */
    fun sanitizeRelativePath(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val segments = raw.replace('\\', '/').split('/')
            .map { it.trim() }.filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty() || segments.any { it == ".." }) return null
        val root = when (segments[0]) {
            "Downloads" -> "Download"
            else -> segments[0]
        }
        if (root !in ALLOWED_ROOTS) return null
        val cleaned = segments.map { seg ->
            seg.map { c -> if (c.code < 32 || c in ":*?\"<>|") '_' else c }
                .joinToString("").trim().trim('.').trim()
        }
        if (cleaned.any { it.isEmpty() }) return null
        return (listOf(root) + cleaned.drop(1)).joinToString("/")
    }

    /**
     * Where an unlocked file goes: back to its original folder when we
     * recorded one and it is a legal home for the file type, otherwise
     * the default Pictures/Aaral or Download/Aaral.
     */
    fun unlockRelativePath(mime: String, originPath: String?): String {
        val origin = sanitizeRelativePath(originPath)
        if (origin != null) {
            val root = origin.substringBefore('/')
            // MediaStore only accepts certain top-level folders per
            // collection (images: DCIM/Pictures, videos:
            // DCIM/Movies/Pictures, audio: Music/Recordings/Podcasts/
            // Audiobooks, downloads: Download/Documents). An origin
            // outside those (e.g. an image locked from Download/ or
            // Documents/) makes insert() throw, so it must fall back.
            val compatible = when {
                mime.startsWith("image/") ->
                    root in setOf("DCIM", "Pictures")
                mime.startsWith("video/") ->
                    root in setOf("DCIM", "Movies", "Pictures")
                mime.startsWith("audio/") ->
                    root in setOf("Music", "Recordings", "Podcasts",
                        "Audiobooks")
                else -> root in setOf("Download", "Documents")
            }
            if (compatible) return origin
        }
        return relativePathFor(targetFor(mime))
    }

    /**
     * Ordered unlock destinations to try: the original folder first
     * (when legal for the type), then the default Aaral folder. The
     * caller must try the next candidate when writing to one fails —
     * a single failed insert must never strand the file in the vault.
     */
    fun unlockCandidates(mime: String, originPath: String?): List<String> {
        val first = unlockRelativePath(mime, originPath)
        val fallback = relativePathFor(targetFor(mime))
        return if (first == fallback) listOf(first)
        else listOf(first, fallback)
    }

    /**
     * Normalises a stored MIME type for MediaStore insert: generic or
     * missing types are inferred from the file name extension, and
     * common aliases MediaStore rejects are mapped to standard types.
     */
    fun effectiveMime(name: String, mime: String): String {
        val m = mime.lowercase().substringBefore(';').trim()
        val aliases = mapOf(
            "image/x-png" to "image/png",
            "image/pjpeg" to "image/jpeg",
            "image/jpg" to "image/jpeg",
            "audio/x-m4a" to "audio/mp4",
            "audio/m4a" to "audio/mp4"
        )
        aliases[m]?.let { return it }
        if (m.isNotEmpty() && m != "application/octet-stream" &&
            m != "*/*" && '/' in m
        ) return m
        return when (name.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    /** True when [originPath] was recorded and will be honoured. */
    fun returnsToOrigin(mime: String, originPath: String?): Boolean {
        val origin = sanitizeRelativePath(originPath) ?: return false
        return unlockRelativePath(mime, originPath) == origin
    }

    /**
     * Parent document id for a SAF document id such as
     * "primary:Download/sub/file.pdf" -> "primary:Download/sub".
     * Null when the file sits at a volume root or the id is unusable.
     */
    fun safParentDocId(docId: String?): String? {
        if (docId.isNullOrBlank()) return null
        val volume = docId.substringBefore(':', "")
        val path = docId.substringAfter(':', "")
        if (volume.isEmpty() || !path.contains('/')) return null
        val parent = path.substringBeforeLast('/')
        if (parent.isEmpty() || parent.split('/').any { it == ".." }) return null
        return "$volume:$parent"
    }

    /**
     * Original folder as a RELATIVE_PATH from a SAF document id:
     * "primary:Download/sub/file.pdf" -> "Download/sub". Null for
     * non-primary volumes or root-level files.
     */
    fun relativePathFromDocId(docId: String?): String? {
        if (docId.isNullOrBlank()) return null
        if (docId.substringBefore(':', "") != "primary") return null
        val parent = safParentDocId(docId) ?: return null
        return sanitizeRelativePath(parent.substringAfter(':'))
    }

    /**
     * Folder name a locked file's auto-album takes: the leaf of its
     * original folder ("DCIM/Camera" -> "Camera",
     * "Pictures/WhatsApp" -> "WhatsApp", "Download" -> "Download").
     * Null when no origin was recorded.
     */
    fun originFolderName(originPath: String?): String? {
        val clean = sanitizeRelativePath(originPath) ?: return null
        return clean.substringAfterLast('/').takeIf { it.isNotBlank() }
    }

    /** MediaStore RELATIVE_PATH for the target (API 29+). */
    fun relativePathFor(target: Target): String = when (target) {
        Target.GALLERY -> "Pictures/Aaral"
        Target.DOWNLOADS -> "Download/Aaral"
    }

    /**
     * Strips any path components and characters that are unsafe in a
     * display name. Never returns an empty name.
     */
    fun sanitizeDisplayName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base
            .map { c -> if (c.code < 32 || c in "/\\:*?\"<>|") '_' else c }
            .joinToString("")
            .trim()
            .trim('.')
            .trim()
        return cleaned.ifEmpty { "file" }
    }

    /**
     * Returns [desired] if free, otherwise "name (1).ext", "name (2).ext",
     * ... Comparison is case-insensitive, matching typical gallery storage.
     * Used on pre-API-29 devices where we write a real file; on API 29+
     * MediaStore also de-duplicates, and this keeps behaviour identical.
     */
    fun uniqueDisplayName(existing: Set<String>, desired: String): String {
        val taken = existing.mapTo(HashSet()) { it.lowercase() }
        if (desired.lowercase() !in taken) return desired
        val dot = desired.lastIndexOf('.')
        val stem = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var n = 1
        while (true) {
            val candidate = "$stem ($n)$ext"
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }
}
