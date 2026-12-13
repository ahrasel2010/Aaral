package app.aaral.vault.media

/**
 * Pure decision logic for deleting gallery originals after locking
 * (no Android APIs, unit-tested).
 *
 * Android normally requires its own consent dialog
 * (MediaStore.createDeleteRequest) before an app may delete media it
 * does not own. The only way to delete without that popup is the
 * powerful MANAGE_EXTERNAL_STORAGE ("All files access") permission,
 * which the user must explicitly switch on in Settings and grant in
 * Android's system settings. Without both, locking falls back to the
 * consent-dialog path — originals are never silently kept or silently
 * deleted.
 */
object AutoDelete {

    /**
     * True only when the user turned "Auto-delete originals" on AND
     * Android actually granted All files access (API 30+). On older
     * Android there is no All-files-access switch; the legacy direct
     * delete / recoverable-dialog path in MainActivity applies instead.
     */
    fun shouldDeleteDirectly(
        userEnabled: Boolean,
        sdkInt: Int,
        allFilesAccessGranted: Boolean
    ): Boolean = userEnabled && sdkInt >= 30 && allFilesAccessGranted

    /** Whether the Settings toggle can be offered on this Android. */
    fun isSupported(sdkInt: Int): Boolean = sdkInt >= 30

    /**
     * Maps a direct-delete batch outcome to the deleteStatus string the
     * UI reports. [unresolved] originals could not even be identified,
     * so they still need manual deletion even if the rest succeeded.
     */
    fun statusFor(deleted: Int, total: Int, unresolved: Int): String = when {
        total == 0 -> if (unresolved > 0) "unsupported" else "none"
        deleted == total && unresolved == 0 -> "deleted"
        deleted > 0 -> "partial"
        else -> "unsupported"
    }
}
