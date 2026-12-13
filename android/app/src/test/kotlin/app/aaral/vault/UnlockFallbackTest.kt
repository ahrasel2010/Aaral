package app.aaral.vault

import app.aaral.vault.media.MediaNames
import app.aaral.vault.vault.UnlockResult
import app.aaral.vault.vault.VaultCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * v0.3.3 regression tests: unlocking small PNGs locked from folders
 * MediaStore will not accept for the images collection (Download/,
 * Documents/, Android/data/...) failed for every file, because the
 * origin path was tried once and never fell back. Destination
 * selection must now (a) only honour MediaStore-legal origin folders
 * per type and (b) always offer the default Aaral folder as the next
 * candidate to retry.
 */
class UnlockFallbackTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun imageFromDownloadFallsBackToPicturesAaral() {
        // The reported case: tiny PNGs (icons/thumbnails) locked from
        // a non-gallery folder. MediaStore rejects Download/Documents
        // as RELATIVE_PATH for the images collection.
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/png", "Download"))
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/png", "Documents/icons"))
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/png",
                "Android/data/com.example/cache"))
        assertEquals(listOf("Pictures/Aaral"),
            MediaNames.unlockCandidates("image/png", "Download"))
    }

    @Test
    fun candidatesRetryDefaultAfterOrigin() {
        // Legal origin first, default folder as the retry candidate.
        assertEquals(listOf("DCIM/Camera", "Pictures/Aaral"),
            MediaNames.unlockCandidates("image/jpeg", "DCIM/Camera"))
        assertEquals(listOf("Pictures/WhatsApp", "Pictures/Aaral"),
            MediaNames.unlockCandidates("image/png", "Pictures/WhatsApp"))
        assertEquals(listOf("Movies/WhatsApp Video", "Pictures/Aaral"),
            MediaNames.unlockCandidates("video/mp4", "Movies/WhatsApp Video"))
        assertEquals(listOf("Download/IDs", "Download/Aaral"),
            MediaNames.unlockCandidates("application/pdf", "Download/IDs"))
        // No origin: only the default.
        assertEquals(listOf("Pictures/Aaral"),
            MediaNames.unlockCandidates("image/png", null))
        // Video locked from Download also falls back (not a legal
        // home for the video collection).
        assertEquals(listOf("Pictures/Aaral"),
            MediaNames.unlockCandidates("video/mp4", "Download"))
    }

    @Test
    fun effectiveMimeNormalisesSmallPngs() {
        assertEquals("image/png", MediaNames.effectiveMime("7m.png", ""))
        assertEquals("image/png",
            MediaNames.effectiveMime("2K.9.png", "application/octet-stream"))
        assertEquals("image/png",
            MediaNames.effectiveMime("5P.png", "image/x-png"))
        assertEquals("image/png",
            MediaNames.effectiveMime("0Z.png", "image/png"))
        assertEquals("image/jpeg",
            MediaNames.effectiveMime("a.jpg", "image/jpg"))
        assertEquals("application/pdf",
            MediaNames.effectiveMime("nid.pdf", ""))
        assertEquals("application/octet-stream",
            MediaNames.effectiveMime("blob", ""))
    }

    @Test
    fun tinyPngRoundTripsThroughVault() {
        // 138-byte PNG, the size from the user's screenshot: import,
        // verify, decrypt back byte-for-byte, so the unlock write
        // path always has exact bytes/size to restore.
        val png = ByteArray(138) { (it * 7 % 251).toByte() }
        // PNG signature so it is a plausible tiny icon file.
        byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
            .copyInto(png)
        val vault = VaultCore(File(tmp.root, "tiny"),
            SoftwareDeviceCipher(), kdfIterations = 10_000)
        vault.createVault("135790".toCharArray())
        val entry = vault.importFile(
            "7m.png", "image/png", ByteArrayInputStream(png), null,
            originPath = "Download")
        assertEquals(138L, entry.size)
        val out = ByteArrayOutputStream()
        vault.writeDecrypted(entry.id, out)
        assertTrue(png.contentEquals(out.toByteArray()))
        vault.lock()
        assertTrue(vault.unlock("135790".toCharArray())
            is UnlockResult.Success)
        val restored = vault.list().single()
        assertEquals("Download", restored.originPath)
        // And its unlock destination is the fallback folder, not the
        // illegal origin.
        assertEquals(listOf("Pictures/Aaral"),
            MediaNames.unlockCandidates(
                MediaNames.effectiveMime(restored.name, restored.mime),
                restored.originPath))
    }
}
