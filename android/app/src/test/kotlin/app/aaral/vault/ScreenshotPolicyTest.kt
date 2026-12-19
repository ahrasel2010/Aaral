package app.aaral.vault

import app.aaral.vault.security.BooleanStore
import app.aaral.vault.security.ScreenshotPolicy
import app.aaral.vault.security.ScreenshotPreference
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.6.2 "Block screenshots" switch: default ON, persisted across
 * restarts, decoy isolation (hidden there, always blocked, real
 * choice never leaks or changes), and PIN / recovery-key screens
 * (plus the locked state) always blocked even when the switch is OFF.
 */
class ScreenshotPolicyTest {

    /** In-memory stand-in for SharedPreferences. */
    private class FakeStore : BooleanStore {
        val values = mutableMapOf<String, Boolean>()
        override fun getBoolean(key: String, default: Boolean): Boolean =
            values[key] ?: default
        override fun putBoolean(key: String, value: Boolean) {
            values[key] = value
        }
    }

    @Test
    fun defaultIsBlockedWhenNeverSet() {
        val pref = ScreenshotPreference(FakeStore())
        assertTrue(pref.blockScreenshots)
        assertTrue(pref.shouldBlock(
            sessionUnlocked = true, decoySession = false,
            sensitiveScreen = false))
    }

    @Test
    fun choicePersistsAcrossRestart() {
        val store = FakeStore()
        val first = ScreenshotPreference(store)
        assertTrue(first.set(false, sessionUnlocked = true, decoySession = false))
        // A fresh instance over the same store = app restart.
        val afterRestart = ScreenshotPreference(store)
        assertFalse(afterRestart.blockScreenshots)
        assertFalse(afterRestart.shouldBlock(
            sessionUnlocked = true, decoySession = false,
            sensitiveScreen = false))
        // Turning it back on persists too.
        assertTrue(afterRestart.set(true, sessionUnlocked = true,
            decoySession = false))
        assertTrue(ScreenshotPreference(store).blockScreenshots)
    }

    @Test
    fun offAllowsScreenshotsOnlyInUnlockedRealVault() {
        val store = FakeStore()
        val pref = ScreenshotPreference(store)
        pref.set(false, sessionUnlocked = true, decoySession = false)
        assertFalse(pref.shouldBlock(
            sessionUnlocked = true, decoySession = false,
            sensitiveScreen = false))
        // Locked (unlock/setup screen) still blocks.
        assertTrue(pref.shouldBlock(
            sessionUnlocked = false, decoySession = false,
            sensitiveScreen = false))
    }

    @Test
    fun pinAndRecoveryScreensAlwaysBlock() {
        val store = FakeStore()
        val pref = ScreenshotPreference(store)
        pref.set(false, sessionUnlocked = true, decoySession = false)
        // Sensitive screen (PIN entry / recovery key) blocks even with
        // the switch OFF in the unlocked real vault.
        assertTrue(pref.shouldBlock(
            sessionUnlocked = true, decoySession = false,
            sensitiveScreen = true))
        assertTrue(ScreenshotPolicy.shouldBlock(
            preferenceBlock = false, sessionUnlocked = true,
            decoySession = false, sensitiveScreen = true))
    }

    @Test
    fun decoyAlwaysBlocksAndNeverSeesRealChoice() {
        val store = FakeStore()
        val pref = ScreenshotPreference(store)
        pref.set(false, sessionUnlocked = true, decoySession = false)
        // Decoy session: blocked, and the reported value is the
        // neutral default, not the real OFF choice.
        assertTrue(pref.shouldBlock(
            sessionUnlocked = true, decoySession = true,
            sensitiveScreen = false))
        assertTrue(pref.reported(decoySession = true))
        assertFalse(pref.reported(decoySession = false))
    }

    @Test
    fun decoyCannotChangeThePreference() {
        val store = FakeStore()
        val pref = ScreenshotPreference(store)
        pref.set(false, sessionUnlocked = true, decoySession = false)
        // A change attempt from the decoy is refused and the stored
        // real choice is untouched.
        assertFalse(pref.set(true, sessionUnlocked = true, decoySession = true))
        assertFalse(ScreenshotPreference(store).blockScreenshots)
    }

    @Test
    fun lockedSessionCannotChangeThePreference() {
        val store = FakeStore()
        val pref = ScreenshotPreference(store)
        assertFalse(pref.set(false, sessionUnlocked = false,
            decoySession = false))
        assertTrue(ScreenshotPreference(store).blockScreenshots)
        assertFalse(ScreenshotPolicy.canChange(
            sessionUnlocked = false, decoySession = false))
        assertFalse(ScreenshotPolicy.canChange(
            sessionUnlocked = true, decoySession = true))
        assertTrue(ScreenshotPolicy.canChange(
            sessionUnlocked = true, decoySession = false))
    }
}
