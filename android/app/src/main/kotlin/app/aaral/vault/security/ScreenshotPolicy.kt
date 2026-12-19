package app.aaral.vault.security

/**
 * Screenshot blocking policy (v0.6.2).
 *
 * The user can turn screenshot blocking off in Settings (real vault
 * only, default ON — the pre-v0.6.2 FLAG_SECURE behaviour). Three
 * things stay blocked no matter what the switch says:
 *
 *  - the decoy vault (the switch is hidden there, and the real
 *    preference must not leak into a decoy session),
 *  - PIN entry and recovery-key screens ("sensitive screens", flagged
 *    by the UI layer while they are visible),
 *  - the locked state (unlock / setup screens).
 *
 * Pure JVM logic over a tiny boolean-store seam so persistence,
 * decoy isolation and the always-blocked cases are unit-testable
 * without Android. MainActivity adapts SharedPreferences to
 * [BooleanStore] and applies the result to the window flags.
 */
object ScreenshotPolicy {

    /** SharedPreferences key for the user's choice. */
    const val PREF_BLOCK_SCREENSHOTS = "block_screenshots"

    /** Default when the user has never touched the switch: block. */
    const val DEFAULT_BLOCK = true

    /** Whether FLAG_SECURE must be on for the current screen/session. */
    fun shouldBlock(
        preferenceBlock: Boolean,
        sessionUnlocked: Boolean,
        decoySession: Boolean,
        sensitiveScreen: Boolean
    ): Boolean =
        sensitiveScreen || !sessionUnlocked || decoySession || preferenceBlock

    /**
     * The preference value reported to the UI. A decoy session always
     * hears the neutral default (blocked), never the real choice, so
     * the decoy reveals nothing about the real vault's setting.
     */
    fun reportedPreference(preferenceBlock: Boolean, decoySession: Boolean): Boolean =
        if (decoySession) DEFAULT_BLOCK else preferenceBlock

    /** Only an unlocked real-vault session may change the switch. */
    fun canChange(sessionUnlocked: Boolean, decoySession: Boolean): Boolean =
        sessionUnlocked && !decoySession
}

/** Minimal key/value seam over SharedPreferences (fakeable in tests). */
interface BooleanStore {
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
}

/**
 * The persisted "Block screenshots" preference. A new instance over
 * the same store (app restart) reads the saved choice back.
 */
class ScreenshotPreference(private val store: BooleanStore) {

    /** The stored choice; [ScreenshotPolicy.DEFAULT_BLOCK] if unset. */
    val blockScreenshots: Boolean
        get() = store.getBoolean(
            ScreenshotPolicy.PREF_BLOCK_SCREENSHOTS,
            ScreenshotPolicy.DEFAULT_BLOCK
        )

    /** What the UI may see (neutral in a decoy session). */
    fun reported(decoySession: Boolean): Boolean =
        ScreenshotPolicy.reportedPreference(blockScreenshots, decoySession)

    /**
     * Persist a new choice if this session may change it. Returns
     * true when the value was stored; a decoy or locked session
     * changes nothing and returns false.
     */
    fun set(block: Boolean, sessionUnlocked: Boolean, decoySession: Boolean): Boolean {
        if (!ScreenshotPolicy.canChange(sessionUnlocked, decoySession)) return false
        store.putBoolean(ScreenshotPolicy.PREF_BLOCK_SCREENSHOTS, block)
        return true
    }

    /** FLAG_SECURE decision for the current session/screen. */
    fun shouldBlock(
        sessionUnlocked: Boolean,
        decoySession: Boolean,
        sensitiveScreen: Boolean
    ): Boolean = ScreenshotPolicy.shouldBlock(
        preferenceBlock = blockScreenshots,
        sessionUnlocked = sessionUnlocked,
        decoySession = decoySession,
        sensitiveScreen = sensitiveScreen
    )
}
