package app.aaral.vault.drive

/**
 * Google Drive sync configuration — the ONE place to set it up.
 *
 * Drive sync is optional and off until the user connects it in
 * Settings. It needs a Google Cloud project owned by the developer:
 * Drive API enabled, an OAuth consent screen, and an Android OAuth
 * client for package "app.aaral.vault" with the signing certificate's
 * SHA-1 fingerprint. Step-by-step instructions (Bangla) are in
 * drive-setup-guide.md delivered with the app.
 *
 * Paste the OAuth Client ID here after creating it, OR enter it in
 * the app (Settings -> Google Drive -> Connect asks for it when this
 * is empty and stores it on the device). Until a Client ID is set,
 * the app politely reports that setup is still needed and never
 * tries to sign in.
 *
 * Scope is drive.appdata only: Aaral can see and manage just its own
 * hidden appDataFolder in the user's Drive — never their other
 * files. What is uploaded is the same encrypted .aaralbak backup as
 * the manual export; it can only be opened with the 24-word
 * recovery key, so Google (and anyone with the Drive account) sees
 * only ciphertext.
 */
object DriveConfig {
    /** OAuth Client ID from Google Cloud Console. Empty = not set up yet. */
    const val CLIENT_ID = ""

    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    /** Backup file name inside the Drive appDataFolder. */
    const val BACKUP_NAME = "aaral-backup.aaralbak"

    fun isConfigured(storedClientId: String?): Boolean =
        CLIENT_ID.isNotBlank() || !storedClientId.isNullOrBlank()

    /**
     * Extracts the connected account's email from a Drive
     * `about?fields=user(emailAddress,displayName)` response, so
     * Settings can show WHICH Google account is connected (v0.6.1).
     * Pure string parsing (no org.json) so it is unit-testable on
     * the JVM; returns null for anything that is not a plausible
     * email address. The email is display-only — the scope stays
     * drive.appdata and no extra Google scope is requested.
     */
    fun parseAccountEmail(aboutJson: String?): String? {
        if (aboutJson.isNullOrBlank()) return null
        val match = Regex(
            """"emailAddress"\s*:\s*"([^"\\]+)"""").find(aboutJson)
            ?: return null
        val email = match.groupValues[1].trim()
        val parts = email.split("@")
        if (parts.size != 2 || parts.any { it.isEmpty() } ||
            email.any { it.isWhitespace() } ||
            !parts[1].contains(".")) return null
        return email
    }
}
