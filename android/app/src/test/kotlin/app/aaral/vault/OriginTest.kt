package app.aaral.vault

import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.media.MediaNames
import app.aaral.vault.vault.UnlockResult
import app.aaral.vault.vault.VaultCore
import app.aaral.vault.vault.VaultManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * v0.3.1 tests: original-location metadata (index v4), unlock
 * destination selection, and backup preserving the origin so a restore
 * on another phone still unlocks back to the same folder.
 */
class OriginTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // ---- destination selection ----------------------------------------------

    @Test
    fun unlockReturnsToOriginalFolder() {
        assertEquals("DCIM/Camera",
            MediaNames.unlockRelativePath("image/jpeg", "DCIM/Camera"))
        assertEquals("Pictures/WhatsApp",
            MediaNames.unlockRelativePath("image/jpeg", "Pictures/WhatsApp/"))
        assertEquals("Movies/WhatsApp Video",
            MediaNames.unlockRelativePath("video/mp4", "Movies/WhatsApp Video"))
        assertEquals("Download/Tax 2026",
            MediaNames.unlockRelativePath("application/pdf", "Download/Tax 2026"))
        assertEquals("Documents/IDs",
            MediaNames.unlockRelativePath("application/pdf", "Documents/IDs"))
        assertTrue(MediaNames.returnsToOrigin("image/jpeg", "DCIM/Camera"))
    }

    @Test
    fun unlockFallsBackWhenOriginUnknownOrUnsafe() {
        // No origin recorded (locked before v0.3.1): old defaults.
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/jpeg", null))
        assertEquals("Download/Aaral",
            MediaNames.unlockRelativePath("application/pdf", null))
        // Unsafe / unknown roots are never honoured.
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/jpeg", "../../etc"))
        assertEquals("Pictures/Aaral",
            MediaNames.unlockRelativePath("image/jpeg", "Android/data/x"))
        assertNull(MediaNames.sanitizeRelativePath("../DCIM"))
        assertNull(MediaNames.sanitizeRelativePath(""))
        assertNull(MediaNames.sanitizeRelativePath(null))
        // Incompatible home for the type falls back too.
        assertEquals("Download/Aaral",
            MediaNames.unlockRelativePath("application/zip", "DCIM/Camera"))
        assertFalse(MediaNames.returnsToOrigin("image/jpeg", null))
        // "Downloads" normalises to the MediaStore spelling.
        assertEquals("Download/Bills",
            MediaNames.unlockRelativePath("application/pdf", "Downloads/Bills"))
    }

    @Test
    fun safDocumentIdHelpers() {
        assertEquals("primary:Download/sub",
            MediaNames.safParentDocId("primary:Download/sub/file.pdf"))
        assertEquals("Download/sub",
            MediaNames.relativePathFromDocId("primary:Download/sub/file.pdf"))
        assertNull(MediaNames.safParentDocId("primary:file.pdf"))
        assertNull(MediaNames.relativePathFromDocId("primary:file.pdf"))
        assertNull(MediaNames.relativePathFromDocId("1234-5678:Download/f.pdf"))
        assertNull(MediaNames.safParentDocId(null))
        assertNull(MediaNames.safParentDocId("no-colon"))
    }

    @Test
    fun originFolderNameForAutoAlbum() {
        assertEquals("Camera", MediaNames.originFolderName("DCIM/Camera"))
        assertEquals("WhatsApp",
            MediaNames.originFolderName("Pictures/WhatsApp"))
        assertEquals("Screenshots",
            MediaNames.originFolderName("DCIM/Screenshots"))
        assertEquals("Download", MediaNames.originFolderName("Download"))
        assertEquals("IDs", MediaNames.originFolderName("Download/IDs"))
        assertNull(MediaNames.originFolderName(null))
        assertNull(MediaNames.originFolderName("../../etc"))
    }

    // ---- index v4 roundtrip / migration --------------------------------------

    private fun newVault(name: String): VaultCore {
        val dir = File(tmp.root, name)
        return VaultCore(dir, SoftwareDeviceCipher(), kdfIterations = 10_000)
    }

    @Test
    fun originMetadataSurvivesLockUnlock() {
        val vault = newVault("origin")
        vault.createVault("135790".toCharArray())
        val album = vault.createAlbum("Family")
        val photo = vault.importFile(
            "IMG_1.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(2_000)), null, album.id,
            originPath = "DCIM/Camera")
        val doc = vault.importFile(
            "nid.pdf", "application/pdf",
            ByteArrayInputStream(Crypto.randomBytes(2_000)), null,
            originPath = "Download/IDs",
            originDoc = "com.android.externalstorage.documents|" +
                "primary:Download/IDs/nid.pdf")
        // Locked before v0.3.1 (no origin): stays null, unlock defaults.
        val old = vault.importFile(
            "old.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(1_000)), null)

        vault.lock()
        assertTrue(vault.unlock("135790".toCharArray()) is UnlockResult.Success)
        val byId = vault.list().associateBy { it.id }
        assertEquals("DCIM/Camera", byId[photo.id]?.originPath)
        assertEquals(album.id, byId[photo.id]?.albumId)
        assertEquals("Download/IDs", byId[doc.id]?.originPath)
        assertEquals(
            "com.android.externalstorage.documents|primary:Download/IDs/nid.pdf",
            byId[doc.id]?.originDoc)
        assertNull(byId[old.id]?.originPath)
        assertNull(byId[old.id]?.originDoc)
    }

    // ---- backup keeps the origin ----------------------------------------------

    @Test
    fun backupPreservesOriginMetadata() {
        val srcRoot = tmp.newFolder("origin-backup-src")
        val src = VaultManager(srcRoot, SoftwareDeviceCipher(),
            kdfIterations = 10_000)
        src.real.createVault("135790".toCharArray())
        src.real.lock()
        src.unlock("135790".toCharArray())
        src.current.importFile(
            "IMG_9.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(3_000)), null,
            originPath = "Pictures/WhatsApp")
        src.current.importFile(
            "passport.pdf", "application/pdf",
            ByteArrayInputStream(Crypto.randomBytes(3_000)), null,
            originPath = "Documents/IDs",
            originDoc = "com.android.externalstorage.documents|" +
                "primary:Documents/IDs/passport.pdf")
        val words = RecoveryPhrase.generate()
        src.real.storeRecoverySlot(words)
        val out = ByteArrayOutputStream()
        src.exportBackup(out)

        val dstRoot = tmp.newFolder("origin-backup-dst")
        val dst = VaultManager(dstRoot, SoftwareDeviceCipher(),
            kdfIterations = 10_000)
        assertEquals("ok", dst.restoreBackup(
            ByteArrayInputStream(out.toByteArray()), words,
            "555555".toCharArray()))
        val byName = dst.current.list().associateBy { it.name }
        assertEquals("Pictures/WhatsApp", byName["IMG_9.jpg"]?.originPath)
        assertEquals("Documents/IDs", byName["passport.pdf"]?.originPath)
        assertEquals(
            "com.android.externalstorage.documents|" +
                "primary:Documents/IDs/passport.pdf",
            byName["passport.pdf"]?.originDoc)
        // And the restored origin still drives the unlock destination.
        assertEquals("Pictures/WhatsApp",
            MediaNames.unlockRelativePath(
                "image/jpeg", byName["IMG_9.jpg"]?.originPath))
    }
}
