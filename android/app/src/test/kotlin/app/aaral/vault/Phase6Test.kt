package app.aaral.vault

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

    @Test
    fun friendlyAuthErrors() {
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "[420] FLOOD_WAIT_37").contains("37"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "PHONE_CODE_INVALID").contains("Wrong code"))
        assertTrue(TelegramBackupLogic.friendlyAuthError(
            "API_ID_INVALID").contains("my.telegram.org"))
    }
}
