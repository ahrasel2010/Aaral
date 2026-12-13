package app.aaral.vault

import app.aaral.vault.media.AutoDelete
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.3.2 tests: popup-free auto-delete is allowed only when the user
 * switched it on AND Android granted All files access on API 30+.
 * Every other combination must fall back to the consent dialog.
 */
class AutoDeleteTest {

    @Test
    fun directDeleteOnlyWhenEnabledAndGranted() {
        assertTrue(AutoDelete.shouldDeleteDirectly(true, 30, true))
        assertTrue(AutoDelete.shouldDeleteDirectly(true, 35, true))
        // Toggle off: consent dialog path.
        assertFalse(AutoDelete.shouldDeleteDirectly(false, 35, true))
        // Permission not granted: consent dialog path.
        assertFalse(AutoDelete.shouldDeleteDirectly(true, 35, false))
        // No All-files-access switch before API 30.
        assertFalse(AutoDelete.shouldDeleteDirectly(true, 29, true))
        assertFalse(AutoDelete.shouldDeleteDirectly(true, 26, true))
    }

    @Test
    fun supportStartsAtApi30() {
        assertFalse(AutoDelete.isSupported(29))
        assertTrue(AutoDelete.isSupported(30))
    }

    @Test
    fun statusMapping() {
        assertEquals("deleted", AutoDelete.statusFor(3, 3, 0))
        assertEquals("partial", AutoDelete.statusFor(3, 3, 1))
        assertEquals("partial", AutoDelete.statusFor(1, 3, 0))
        assertEquals("unsupported", AutoDelete.statusFor(0, 3, 0))
        assertEquals("unsupported", AutoDelete.statusFor(0, 0, 2))
        assertEquals("none", AutoDelete.statusFor(0, 0, 0))
    }
}
