package app.aaral.vault.telegram

/**
 * Pure planning/parsing logic for Telegram backup, kept free of
 * Android and TDLib types so it is unit-testable on the JVM.
 *
 * The encrypted .aaralbak file is uploaded to the user's own private
 * "Aaral Backup" channel as a document. Telegram caps a single file
 * at 2 GB (4 GB for Premium), so a larger backup is split into parts
 * the way TeleVault splits big uploads. Every part message carries a
 * machine-readable caption:
 *
 *   Aaral encrypted backup
 *   id=<backupId> part=<i>/<n> size=<totalBytes>
 *
 * Restore scans the channel newest-first, groups parts by backup id,
 * and takes the newest complete set. Only the encrypted backup ever
 * leaves the phone; Telegram cannot read it, and it opens only with
 * the 24-word recovery key.
 */
object TelegramBackupLogic {

    /** Private channel the backup lives in (created on first use). */
    const val CHANNEL_TITLE = "Aaral Backup"
    const val CHANNEL_DESCRIPTION =
        "Encrypted Aaral vault backup. Only your recovery key can open it."

    /** Stay safely under Telegram's 2 GB per-file limit. */
    const val MAX_PART_BYTES: Long = 1_900_000_000L

    data class Part(val index: Int, val offset: Long, val length: Long)

    /** Splits [totalBytes] into upload parts of at most [maxPart]. */
    fun planParts(totalBytes: Long,
                  maxPart: Long = MAX_PART_BYTES): List<Part> {
        require(totalBytes > 0) { "backup is empty" }
        require(maxPart > 0) { "part size must be positive" }
        val parts = mutableListOf<Part>()
        var offset = 0L
        var index = 1
        while (offset < totalBytes) {
            val length = minOf(maxPart, totalBytes - offset)
            parts.add(Part(index, offset, length))
            offset += length
            index++
        }
        return parts
    }

    fun partFileName(backupId: String, part: Part, partCount: Int): String =
        if (partCount == 1) "aaral-backup.aaralbak"
        else "aaral-backup-$backupId.part%03d.aaralbak".format(part.index)

    fun caption(backupId: String, partIndex: Int, partCount: Int,
                totalBytes: Long): String =
        "Aaral encrypted backup\n" +
            "id=$backupId part=$partIndex/$partCount size=$totalBytes"

    data class Caption(val backupId: String, val partIndex: Int,
                       val partCount: Int, val totalBytes: Long)

    private val CAPTION_RE = Regex(
        """id=([A-Za-z0-9_-]+) part=(\d+)/(\d+) size=(\d+)""")

    /** Parses a backup caption, or null for any other message. */
    fun parseCaption(text: String?): Caption? {
        if (text.isNullOrBlank()) return null
        if (!text.contains("Aaral encrypted backup")) return null
        val m = CAPTION_RE.find(text) ?: return null
        val partIndex = m.groupValues[2].toIntOrNull() ?: return null
        val partCount = m.groupValues[3].toIntOrNull() ?: return null
        val totalBytes = m.groupValues[4].toLongOrNull() ?: return null
        if (partIndex < 1 || partCount < 1 || partIndex > partCount ||
            totalBytes <= 0) return null
        return Caption(m.groupValues[1], partIndex, partCount, totalBytes)
    }

    /** One backup message found in the channel. */
    data class FoundPart(val messageId: Long, val fileId: Int,
                         val fileSize: Long, val dateSec: Long,
                         val caption: Caption)

    /**
     * Picks the newest complete backup set from [found] (any order).
     * Returns its parts sorted by part index, or null when no complete
     * set exists. A set is complete when every part 1..n is present
     * exactly once and the part sizes add up to the declared total.
     */
    fun newestCompleteSet(found: List<FoundPart>): List<FoundPart>? {
        val byId = found.groupBy { it.caption.backupId }
        var best: List<FoundPart>? = null
        var bestDate = Long.MIN_VALUE
        for ((_, parts) in byId) {
            val count = parts.first().caption.partCount
            if (parts.any { it.caption.partCount != count }) continue
            val byIndex = parts.groupBy { it.caption.partIndex }
            if (byIndex.size != count) continue
            if ((1..count).any { byIndex[it]?.size != 1 }) continue
            val sorted = (1..count).map { byIndex.getValue(it).first() }
            if (sorted.sumOf { it.fileSize } !=
                sorted.first().caption.totalBytes) continue
            val date = sorted.maxOf { it.dateSec }
            if (date > bestDate) {
                bestDate = date
                best = sorted
            }
        }
        return best
    }

    /** Friendly message for common TDLib auth errors. */
    fun friendlyAuthError(message: String?): String {
        val m = message ?: return "Telegram error. Try again."
        val flood = Regex("""FLOOD_WAIT_(\d+)""").find(m)
        return when {
            flood != null ->
                "Telegram rate limit: wait ${flood.groupValues[1]} " +
                    "seconds, then try again."
            m.contains("PHONE_NUMBER_INVALID") ->
                "Invalid phone number. Use full international format, " +
                    "e.g. +8801XXXXXXXXX."
            m.contains("PHONE_CODE_INVALID") ->
                "Wrong code. Check the code in Telegram/SMS and try again."
            m.contains("PHONE_CODE_EXPIRED") ->
                "Code expired. Request a new code and try again."
            m.contains("PASSWORD_HASH_INVALID") -> "Wrong 2FA password."
            m.contains("API_ID_INVALID") || m.contains("API_HASH_INVALID") ->
                "api_id/api_hash rejected by Telegram. Check them at " +
                    "my.telegram.org and try again."
            else -> "Telegram error: $m"
        }
    }

    /** api_id must be a positive number, api_hash a 32-char hex string. */
    fun validCredentials(apiId: String, apiHash: String): Boolean {
        val id = apiId.trim().toIntOrNull() ?: return false
        if (id <= 0) return false
        return apiHash.trim().matches(Regex("[0-9a-fA-F]{32}"))
    }

    // ---- connected-account identity (v0.6.1) ------------------------------
    // Settings must say plainly WHICH Telegram account is connected
    // (photo, name, @username, phone) or that login is not finished.
    // These pure helpers turn TDLib's GetMe fields into display values.

    /** "First Last" from GetMe, or null when both parts are blank. */
    fun displayName(firstName: String?, lastName: String?): String? =
        listOfNotNull(firstName, lastName)
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { null }

    /**
     * The account's public username without the "@", from TDLib's
     * activeUsernames (first non-blank wins), or null when the
     * account has no username.
     */
    fun normalizeUsername(activeUsernames: Array<String>?): String? =
        activeUsernames
            ?.map { it.trim().removePrefix("@") }
            ?.firstOrNull { it.isNotEmpty() }

    /** "@username" for display, or null when there is none. */
    fun formatUsername(username: String?): String? {
        val clean = username?.trim()?.removePrefix("@")
        return if (clean.isNullOrEmpty()) null else "@$clean"
    }

    /**
     * Phone number for display in international format. TDLib returns
     * digits without the leading "+" (e.g. "8801XXXXXXXXX"); the "+"
     * is added back. Null when the account reports no number.
     */
    fun formatPhone(phoneNumber: String?): String? {
        val raw = phoneNumber?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return "+$digits"
    }

    /** Avatar fallback letter when the account has no profile photo. */
    fun accountInitial(name: String?, username: String?): String {
        val source = name?.trim()?.firstOrNull { it.isLetterOrDigit() }
            ?: username?.trim()?.removePrefix("@")
                ?.firstOrNull { it.isLetterOrDigit() }
        return source?.uppercase() ?: "?"
    }

    /**
     * One-line identity for snackbars, e.g.
     * "AH Rasel (@ahrasel, +8801XXXXXXXXX)". Parts that are missing
     * are left out; null when nothing is known.
     */
    fun profileSummary(name: String?, username: String?,
                       phone: String?): String? {
        val details = listOfNotNull(
            formatUsername(username), formatPhone(phone))
        val cleanName = name?.trim()?.ifEmpty { null }
        return when {
            cleanName != null && details.isNotEmpty() ->
                "$cleanName (${details.joinToString(", ")})"
            cleanName != null -> cleanName
            details.isNotEmpty() -> details.joinToString(", ")
            else -> null
        }
    }
}
