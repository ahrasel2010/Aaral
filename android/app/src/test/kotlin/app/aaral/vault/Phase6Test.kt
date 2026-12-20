package app.aaral.vault

import app.aaral.vault.drive.DriveConfig
import app.aaral.vault.telegram.TelegramBackupLogic
import app.aaral.vault.telegram.TelegramBackupLogic.Caption
import app.aaral.vault.telegram.TelegramBackupLogic.FoundPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6 tests: Telegram backup part planning (split past
 * Telegram's per-file limit), caption roundtrip/parsing, newest
 * complete backup-set selection, credential validation and friendly
 * auth errors. TDLib itself needs a phone + real account, so the
 * network paths are verified on device, not here.
 */
class Phase6Test {

    // ---- part planning ---------------------------------------------------

    @Test
    fun smallBackupIsOnePart() {
        val parts = TelegramBackupLogic.planParts(5_000_000)
        assertEquals(1, parts.size)
        assertEquals(0L, parts[0].offset)
        assertEquals(5_000_000L, parts[0].length)
        assertEquals("aaral-backup.aaralbak",
            TelegramBackupLogic.partFileName("abc", parts[0], 1))
    }

    @Test
    fun bigBackupSplitsUnderTelegramLimit() {
        val total = 4_500_000_000L
        val parts = TelegramBackupLogic.planParts(total)
        assertEquals(3, parts.size)
        assertTrue(parts.all {
            it.length <= TelegramBackupLogic.MAX_PART_BYTES
        })
        assertEquals(total, parts.sumOf { it.length })
        var expectedOffset = 0L
        for ((i, part) in parts.withIndex()) {
            assertEquals(i + 1, part.index)
            assertEquals(expectedOffset, part.offset)
            expectedOffset += part.length
        }
        assertEquals("aaral-backup-xyz.part002.aaralbak",
            TelegramBackupLogic.partFileName("xyz", parts[1], 3))
    }

    @Test
    fun exactPartBoundaryDoesNotAddEmptyPart() {
        val max = TelegramBackupLogic.MAX_PART_BYTES
        assertEquals(1, TelegramBackupLogic.planParts(max).size)
        assertEquals(2, TelegramBackupLogic.planParts(max + 1).size)
    }

    // ---- captions ----------------------------------------------------------

    @Test
    fun captionRoundtrip() {
        val text = TelegramBackupLogic.caption("m3abc", 2, 3, 4_500_000_000L)
        val parsed = TelegramBackupLogic.parseCaption(text)
        assertEquals(Caption("m3abc", 2, 3, 4_500_000_000L), parsed)
    }

    @Test
    fun nonBackupCaptionsAreIgnored() {
        assertNull(TelegramBackupLogic.parseCaption(null))
        assertNull(TelegramBackupLogic.parseCaption(""))
        assertNull(TelegramBackupLogic.parseCaption("hello"))
        assertNull(TelegramBackupLogic.parseCaption(
            "id=abc part=1/1 size=10"))
        assertNull(TelegramBackupLogic.parseCaption(
            "Aaral encrypted backup\nid=abc part=3/2 size=10"))
        assertNull(TelegramBackupLogic.parseCaption(
            "Aaral encrypted backup\nid=abc part=1/1 size=0"))
    }

    // ---- newest complete set ------------------------------------------------

    private fun found(id: String, part: Int, count: Int, size: Long,
                      date: Long, msgId: Long) = FoundPart(
        messageId = msgId, fileId = msgId.toInt(), fileSize = size,
        dateSec = date, caption = Caption(id, part, count, 300))

    @Test
    fun picksNewestCompleteSet() {
        val found = listOf(
            found("old", 1, 1, 300, date = 100, msgId = 1),
            found("new", 2, 2, 100, date = 200, msgId = 3),
            found("new", 1, 2, 200, date = 199, msgId = 2))
        val set = TelegramBackupLogic.newestCompleteSet(found)
        assertEquals(listOf(2L, 3L), set!!.map { it.messageId })
    }

    @Test
    fun incompleteNewerSetFallsBackToOlderComplete() {
        val found = listOf(
            found("old", 1, 1, 300, date = 100, msgId = 1),
            // newer backup still uploading: part 2 missing
            found("new", 1, 2, 200, date = 200, msgId = 2))
        val set = TelegramBackupLogic.newestCompleteSet(found)
        assertEquals(listOf(1L), set!!.map { it.messageId })
    }

    @Test
    fun sizeMismatchIsNotComplete() {
        val found = listOf(
            found("bad", 1, 2, 200, date = 200, msgId = 1),
            found("bad", 2, 2, 50, date = 201, msgId = 2))
        assertNull(TelegramBackupLogic.newestCompleteSet(found))
        assertNull(TelegramBackupLogic.newestCompleteSet(emptyList()))
    }

    @Test
    fun duplicatePartIsNotComplete() {
        val found = listOf(
            found("dup", 1, 2, 200, date = 200, msgId = 1),
            found("dup", 1, 2, 200, date = 201, msgId = 2),
            found("dup", 2, 2, 100, date = 202, msgId = 3))
        assertNull(TelegramBackupLogic.newestCompleteSet(found))
    }

    // ---- credentials / errors ------------------------------------------------

    @Test
    fun credentialValidation() {
        assertTrue(TelegramBackupLogic.validCredentials(
            "12345678", "0123456789abcdef0123456789abcdef"))
        assertFalse(TelegramBackupLogic.validCredentials(
            "", "0123456789abcdef0123456789abcdef"))
        assertFalse(TelegramBackupLogic.validCredentials(
            "abc", "0123456789abcdef0123456789abcdef"))
        assertFalse(TelegramBackupLogic.validCredentials(
            "12345678", "short"))
        assertFalse(TelegramBackupLogic.validCredentials(
            "-5", "0123456789abcdef0123456789abcdef"))
    }

    // ---- connected-account identity (v0.6.1) ------------------------------

    @Test
    fun displayNameJoinsAndTrims() {
        assertEquals("AH Rasel",
            TelegramBackupLogic.displayName("AH", "Rasel"))
        assertEquals("AH Rasel",
            TelegramBackupLogic.displayName("  AH ", " Rasel  "))
        assertEquals("Rasel",
            TelegramBackupLogic.displayName("", "Rasel"))
        assertEquals("AH", TelegramBackupLogic.displayName("AH", null))
        assertNull(TelegramBackupLogic.displayName("", "  "))
        assertNull(TelegramBackupLogic.displayName(null, null))
    }

    @Test
    fun usernameNormalization() {
        assertEquals("ahrasel", TelegramBackupLogic.normalizeUsername(
            arrayOf("ahrasel")))
        assertEquals("ahrasel", TelegramBackupLogic.normalizeUsername(
            arrayOf("", " @ahrasel ")))
        assertNull(TelegramBackupLogic.normalizeUsername(emptyArray()))
        assertNull(TelegramBackupLogic.normalizeUsername(null))
        assertEquals("@ahrasel",
            TelegramBackupLogic.formatUsername("ahrasel"))
        assertEquals("@ahrasel",
            TelegramBackupLogic.formatUsername("@ahrasel"))
        assertNull(TelegramBackupLogic.formatUsername(""))
        assertNull(TelegramBackupLogic.formatUsername(null))
    }

    @Test
    fun phoneFormatting() {
        // TDLib returns digits without the leading +.
        assertEquals("+8801712345678",
            TelegramBackupLogic.formatPhone("8801712345678"))
        assertEquals("+8801712345678",
            TelegramBackupLogic.formatPhone("+8801712345678"))
        assertNull(TelegramBackupLogic.formatPhone(""))
        assertNull(TelegramBackupLogic.formatPhone(null))
        assertNull(TelegramBackupLogic.formatPhone("abc"))
    }

    @Test
    fun accountInitialAndSummary() {
        assertEquals("A",
            TelegramBackupLogic.accountInitial("AH Rasel", "ahrasel"))
        assertEquals("R",
            TelegramBackupLogic.accountInitial("rasel", null))
        assertEquals("A",
            TelegramBackupLogic.accountInitial(null, "@ahrasel"))
        assertEquals("?",
            TelegramBackupLogic.accountInitial(null, null))
        assertEquals("AH Rasel (@ahrasel, +8801712345678)",
            TelegramBackupLogic.profileSummary(
                "AH Rasel", "ahrasel", "8801712345678"))
        assertEquals("AH Rasel",
            TelegramBackupLogic.profileSummary("AH Rasel", null, null))
        assertEquals("@ahrasel",
            TelegramBackupLogic.profileSummary(null, "ahrasel", null))
        assertNull(TelegramBackupLogic.profileSummary(null, null, null))
    }

    @Test
    fun driveAccountEmailParsing() {
        assertEquals("rasel@example.com", DriveConfig.parseAccountEmail(
            "{\"user\":{\"displayName\":\"AH Rasel\"," +
                "\"emailAddress\":\"rasel@example.com\"}}"))
        assertEquals("a.b+c@sub.example.co", DriveConfig.parseAccountEmail(
            "{ \"emailAddress\" : \"a.b+c@sub.example.co\" }"))
        assertNull(DriveConfig.parseAccountEmail(null))
        assertNull(DriveConfig.parseAccountEmail(""))
        assertNull(DriveConfig.parseAccountEmail("{\"user\":{}}"))
        assertNull(DriveConfig.parseAccountEmail(
            "{\"emailAddress\":\"not-an-email\"}"))
        assertNull(DriveConfig.parseAccountEmail(
            "{\"emailAddress\":\"a b@example.com\"}"))
        assertNull(DriveConfig.parseAccountEmail(
            "{\"emailAddress\":\"a@localhost\"}"))
    }

    @Test
    fun friendlyAuthErrors() {
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "[420] FLOOD_WAIT_37").contains("37"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PHONE_CODE_INVALID").contains("Wrong code"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "API_ID_INVALID").contains("my.telegram.org"))
    }

    // v0.6.4: login-code clarity — expired/wrong/flood errors in
    // plain English with the wait spelled out, and the resend
    // countdown derived from codeInfo.timeout.
    @Test
    fun friendlyAuthErrorsCodeAndFlood() {
        val flood = TelegramBackupLogic.friendlyAuthError(
            "[420] FLOOD_WAIT_125")
        assertTrue(flood.contains("2 minutes 5 seconds"))
        assertFalse(flood.contains("[420]"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PHONE_CODE_EXPIRED").contains("expired"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PHONE_CODE_EXPIRED").contains("Resend code"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PHONE_NUMBER_FLOOD").contains("Too many"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PASSWORD_HASH_INVALID").contains("not your Aaral PIN"))
        assertEquals("45 seconds",
            TelegramBackupLogic.humanWait(45))
        assertEquals("1 minute", TelegramBackupLogic.humanWait(60))
        assertEquals("1 hour 3 minutes",
            TelegramBackupLogic.humanWait(3780))
    }

    @Test
    fun resendRemainingCountsDownFromTimeout() {
        assertEquals(90,
            TelegramBackupLogic.resendRemainingSec(90, 0))
        assertEquals(60,
            TelegramBackupLogic.resendRemainingSec(90, 30_000))
        assertEquals(0,
            TelegramBackupLogic.resendRemainingSec(90, 95_000))
        assertEquals(0,
            TelegramBackupLogic.resendRemainingSec(0, 0))
        assertEquals(0,
            TelegramBackupLogic.resendRemainingSec(-5, 0))
    }
}
