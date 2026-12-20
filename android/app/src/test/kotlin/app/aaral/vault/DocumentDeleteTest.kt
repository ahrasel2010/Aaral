package app.aaral.vault

import app.aaral.vault.media.DocumentDelete
import app.aaral.vault.media.DocumentDelete.Row
import app.aaral.vault.media.DocumentDelete.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.6.5 regression: locking a document left the original in the
 * file manager. The document path only tried folder access, SAF
 * deleteDocument (which HyperOS's picker defeats by granting read
 * only) and direct path delete when the auto-delete switch was ON;
 * unlike photos it had no MediaStore consent fallback. These tests
 * pin the delete order, the consent rules, the MediaStore row
 * matching (never delete a wrong file) and the status mapping.
 */
class DocumentDeleteTest {

    // ---- delete-path selection -------------------------------------------

    @Test
    fun fullOrderWhenEverythingAvailable() {
        assertEquals(
            listOf(
                Step.FOLDER_ACCESS, Step.SAF_DELETE,
                Step.ALL_FILES_DIRECT, Step.MEDIASTORE_CONSENT,
                Step.MANUAL),
            DocumentDelete.plan(
                folderAccessCovers = true, safDeletable = true,
                autoDeleteDirect = true, allFilesAccess = true,
                hasKnownPath = true, hasMediaRow = true))
    }

    @Test
    fun switchOffNeverDeletesSilentlyWithAllFilesAccess() {
        // All files access granted but auto-delete switch OFF: the
        // path delete needs an explanation dialog first, and the
        // MediaStore consent popup remains available after it.
        val steps = DocumentDelete.plan(
            folderAccessCovers = false, safDeletable = true,
            autoDeleteDirect = false, allFilesAccess = true,
            hasKnownPath = true, hasMediaRow = true)
        assertFalse(steps.contains(Step.ALL_FILES_DIRECT))
        assertEquals(
            listOf(
                Step.SAF_DELETE, Step.ALL_FILES_WITH_CONSENT,
                Step.MEDIASTORE_CONSENT, Step.MANUAL),
            steps)
    }

    @Test
    fun hyperOsReadOnlyPickerStillReachesConsentPopup() {
        // No folder grant, SAF delete will fail (read-only grant),
        // no All files access: MediaStore consent is the fallback
        // documents never had before v0.6.5.
        assertEquals(
            listOf(Step.SAF_DELETE, Step.MEDIASTORE_CONSENT, Step.MANUAL),
            DocumentDelete.plan(
                folderAccessCovers = false, safDeletable = true,
                autoDeleteDirect = false, allFilesAccess = false,
                hasKnownPath = true, hasMediaRow = true))
    }

    @Test
    fun nothingAvailableMeansManualOnly() {
        assertEquals(
            listOf(Step.MANUAL),
            DocumentDelete.plan(
                folderAccessCovers = false, safDeletable = false,
                autoDeleteDirect = false, allFilesAccess = false,
                hasKnownPath = false, hasMediaRow = false))
    }

    @Test
    fun unknownPathSkipsAllFilesSteps() {
        // Even with the switch on, an unknown path cannot be
        // path-deleted; consent popup / manual remain.
        assertEquals(
            listOf(Step.SAF_DELETE, Step.MEDIASTORE_CONSENT, Step.MANUAL),
            DocumentDelete.plan(
                folderAccessCovers = false, safDeletable = true,
                autoDeleteDirect = true, allFilesAccess = true,
                hasKnownPath = false, hasMediaRow = true))
    }

    // ---- docId path parsing ------------------------------------------------

    @Test
    fun rawPathFromDocId() {
        assertEquals(
            "Download" to "file.pdf",
            DocumentDelete.rawPathFromDocId("primary:Download/file.pdf"))
        assertEquals(
            "Documents/Sub" to "a b.docx",
            DocumentDelete.rawPathFromDocId(
                "primary:Documents/Sub/a b.docx"))
        // Roots the unlock-origin sanitiser rejects must still parse:
        // documents really live there.
        assertEquals(
            "Android/media/com.whatsapp/WhatsApp/Media" to "doc.pdf",
            DocumentDelete.rawPathFromDocId(
                "primary:Android/media/com.whatsapp/WhatsApp/Media/doc.pdf"))
        assertEquals(
            "" to "root.pdf",
            DocumentDelete.rawPathFromDocId("primary:root.pdf"))
        assertNull(DocumentDelete.rawPathFromDocId("1234-5678:Download/f.pdf"))
        assertNull(DocumentDelete.rawPathFromDocId("primary:Download/../f.pdf"))
        assertNull(DocumentDelete.rawPathFromDocId("primary:Download/"))
        assertNull(DocumentDelete.rawPathFromDocId("document:123"))
        assertNull(DocumentDelete.rawPathFromDocId(null))
    }

    // ---- MediaStore row matching -------------------------------------------

    private val identity = DocumentDelete.Identity(
        relativePath = "Download", displayName = "report.pdf", size = 12345)

    @Test
    fun exactRowMatches() {
        val row = Row(7, "downloads", "Download/", "report.pdf", 12345)
        assertTrue(DocumentDelete.matches(identity, row))
        assertEquals(row, DocumentDelete.matchRow(identity, listOf(row)))
    }

    @Test
    fun downloadsSpellingAndCaseStillMatch() {
        assertTrue(DocumentDelete.matches(
            identity, Row(7, "files", "Downloads/", "Report.PDF", 12345)))
    }

    @Test
    fun anyMismatchNeverMatches() {
        // Different folder.
        assertFalse(DocumentDelete.matches(
            identity, Row(7, "downloads", "Documents/", "report.pdf", 12345)))
        // Different name.
        assertFalse(DocumentDelete.matches(
            identity, Row(7, "downloads", "Download/", "other.pdf", 12345)))
        // Different size: same name, different file.
        assertFalse(DocumentDelete.matches(
            identity, Row(7, "downloads", "Download/", "report.pdf", 999)))
        // Unknown identity parts never match.
        assertFalse(DocumentDelete.matches(
            identity.copy(relativePath = null),
            Row(7, "downloads", "Download/", "report.pdf", 12345)))
        assertFalse(DocumentDelete.matches(
            identity.copy(displayName = null),
            Row(7, "downloads", "Download/", "report.pdf", 12345)))
        assertFalse(DocumentDelete.matches(
            identity.copy(size = -1),
            Row(7, "downloads", "Download/", "report.pdf", 12345)))
        // Unknown row size never matches.
        assertFalse(DocumentDelete.matches(
            identity, Row(7, "downloads", "Download/", "report.pdf", -1)))
    }

    @Test
    fun sameFileInTwoCollectionsIsOneMatch() {
        // Downloads and Files share the _ID for the same file; the
        // caller's preference order (Downloads first) wins.
        val downloads = Row(7, "downloads", "Download/", "report.pdf", 12345)
        val files = Row(7, "files", "Download/", "report.pdf", 12345)
        assertEquals(
            downloads,
            DocumentDelete.matchRow(identity, listOf(downloads, files)))
    }

    @Test
    fun ambiguousRowsAreNeverOffered() {
        // Two different files, same folder+name+size: size cannot
        // tell them apart, so neither may be deleted.
        val a = Row(7, "downloads", "Download/", "report.pdf", 12345)
        val b = Row(8, "downloads", "Download/", "report.pdf", 12345)
        assertNull(DocumentDelete.matchRow(identity, listOf(a, b)))
        assertNull(DocumentDelete.matchRow(identity, emptyList()))
    }

    @Test
    fun rootFileMatchesEmptyRelativePath() {
        val rootIdentity = DocumentDelete.Identity("", "root.pdf", 10)
        assertTrue(DocumentDelete.matches(
            rootIdentity, Row(3, "files", null, "root.pdf", 10)))
        assertFalse(DocumentDelete.matches(
            rootIdentity, Row(3, "files", "Download/", "root.pdf", 10)))
    }

    // ---- status mapping ------------------------------------------------------

    @Test
    fun statusMapping() {
        assertEquals("deleted", DocumentDelete.statusFor(3, 3))
        assertEquals("partial", DocumentDelete.statusFor(2, 3))
        assertEquals("partial",
            DocumentDelete.statusFor(1, 3, keptByUser = true))
        assertEquals("kept",
            DocumentDelete.statusFor(0, 3, keptByUser = true))
        assertEquals("declined",
            DocumentDelete.statusFor(0, 3, declinedConsent = true))
        assertEquals("unsupported", DocumentDelete.statusFor(0, 3))
        assertEquals("none", DocumentDelete.statusFor(0, 0))
    }
}
