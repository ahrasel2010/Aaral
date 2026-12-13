package app.aaral.vault

import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import app.aaral.vault.crypto.KdfParams
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.vault.UnlockResult
import app.aaral.vault.vault.VaultCore
import app.aaral.vault.vault.VaultManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Phase 4 hardening tests: large files across chunk boundaries,
 * interrupted import cleanup, corrupt index behaviour, Argon2id
 * migration of a PBKDF2 vault, and backup roundtrip after migration.
 */
class Phase4Test {

    @get:Rule
    val tmp = TemporaryFolder()

    // One device cipher per test: a fresh instance is a different
    // "device" and correctly cannot open the vault.
    private val cipher = SoftwareDeviceCipher()
    private fun newVault(dir: File) =
        VaultCore(dir, cipher, kdfIterations = 10_000)

    @Test
    fun largeFileAcrossChunkBoundariesRoundtrips() {
        val dir = tmp.newFolder("large")
        val vault = newVault(dir)
        vault.createVault("135790".toCharArray())
        // Just over two 1 MiB chunks, plus an exact-boundary file.
        for (size in listOf(1024 * 1024, 1024 * 1024 + 1, 2_621_440)) {
            val data = Crypto.randomBytes(size)
            val entry = vault.importFile(
                "big-$size.bin", "application/octet-stream",
                ByteArrayInputStream(data), null)
            assertEquals(size.toLong(), entry.size)
            val digest = MessageDigest.getInstance("SHA-256").digest(data)
            assertTrue(vault.verifyEntry(entry.id, digest))
            assertArrayEquals(data, vault.readFileBytes(entry.id))
        }
        vault.lock()
        val reopened = newVault(dir)
        assertEquals(UnlockResult.Success,
            reopened.unlock("135790".toCharArray()))
        assertEquals(3, reopened.list().size)
    }

    @Test
    fun interruptedImportLeavesNoArtefacts() {
        val dir = tmp.newFolder("interrupted")
        val vault = newVault(dir)
        vault.createVault("135790".toCharArray())
        val good = vault.importFile(
            "good.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(5_000)), null)
        // A stream that dies halfway (storage full / source vanished).
        val dying = object : InputStream() {
            private var sent = 0
            override fun read(): Int = throw IOException("source vanished")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (sent > 100_000) throw IOException("source vanished")
                val n = minOf(len, 10_000)
                sent += n
                return n
            }
        }
        try {
            vault.importFile("dying.jpg", "image/jpeg", dying, null)
            fail("import should have thrown")
        } catch (e: IOException) {
            // expected
        }
        // Index unchanged, no partial files left behind.
        assertEquals(listOf(good.id), vault.list().map { it.id })
        val leftovers = File(dir, "files").listFiles()
            ?.filter { it.name != "${good.id}.bin" } ?: emptyList()
        assertTrue("leftovers: $leftovers", leftovers.isEmpty())
        // Vault still fully usable afterwards.
        vault.lock()
        val reopened = newVault(dir)
        assertEquals(UnlockResult.Success,
            reopened.unlock("135790".toCharArray()))
        assertEquals(1, reopened.list().size)
    }

    @Test
    fun corruptIndexFailsClosedNotHalfUnlocked() {
        val dir = tmp.newFolder("corrupt-index")
        val vault = newVault(dir)
        vault.createVault("135790".toCharArray())
        vault.importFile("a.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(2_000)), null)
        vault.lock()
        // Damage the encrypted index.
        val index = File(dir, "index.bin")
        val bytes = index.readBytes()
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 0xFF).toByte()
        index.writeBytes(bytes)

        val reopened = newVault(dir)
        try {
            reopened.unlock("135790".toCharArray())
            fail("corrupt index must not unlock")
        } catch (e: IllegalStateException) {
            // expected: restore-from-backup error, vault stays locked
        }
        assertFalse(reopened.isUnlocked)
        // PIN check also fails closed rather than claiming success.
        assertFalse(reopened.checkPin("135790".toCharArray()))
    }

    @Test
    fun pbkdf2VaultMigratesToArgon2idOnUnlock() {
        val dir = tmp.newFolder("migrate")
        val cipher = SoftwareDeviceCipher()
        // Pre-v0.4 vault: PBKDF2 slot (fast test iterations).
        val old = VaultCore(dir, cipher, kdfIterations = 10_000)
        old.createVault("246810".toCharArray())
        val data = Crypto.randomBytes(50_000)
        val entry = old.importFile("photo.jpg", "image/jpeg",
            ByteArrayInputStream(data), null)
        old.lock()

        // v0.4 app: new slots are Argon2id (small test parameters).
        val argon = KdfParams.Argon2(
            timeCost = 1, memoryKiB = 8 * 1024, parallelism = 1)
        val upgraded = VaultCore(dir, cipher, newSlotKdf = argon)
        // Same PIN opens the old vault and migrates the slot.
        assertEquals(UnlockResult.Success,
            upgraded.unlock("246810".toCharArray()))
        assertArrayEquals(data, upgraded.readFileBytes(entry.id))
        upgraded.lock()

        // Meta now records Argon2id (version 2, kdf id 2).
        val meta = File(dir, "meta.bin").readBytes()
        assertEquals(2, meta[9].toInt())   // meta version
        assertEquals(2, meta[10].toInt())  // KDF_ARGON2ID

        // Wrong PIN still fails; right PIN still works after migration.
        val again = VaultCore(dir, cipher, newSlotKdf = argon)
        assertEquals(UnlockResult.WrongPin,
            again.unlock("999999".toCharArray()))
        assertEquals(UnlockResult.Success,
            again.unlock("246810".toCharArray()))
        assertArrayEquals(data, again.readFileBytes(entry.id))
    }

    @Test
    fun newVaultUsesArgon2idSlot() {
        val dir = tmp.newFolder("argon-new")
        val cipher = SoftwareDeviceCipher()
        val argon = KdfParams.Argon2(
            timeCost = 1, memoryKiB = 8 * 1024, parallelism = 1)
        val vault = VaultCore(dir, cipher, newSlotKdf = argon)
        vault.createVault("135790".toCharArray())
        vault.lock()
        val meta = File(dir, "meta.bin").readBytes()
        assertEquals(2, meta[9].toInt())
        assertEquals(2, meta[10].toInt())
        val reopened = VaultCore(dir, cipher, newSlotKdf = argon)
        assertTrue(reopened.checkPin("135790".toCharArray()))
        assertFalse(reopened.checkPin("135791".toCharArray()))
    }

    @Test
    fun backupRoundtripStillWorksAfterArgonMigration() {
        val root = tmp.newFolder("mgr")
        val cipher = SoftwareDeviceCipher()
        val manager = VaultManager(root, cipher, kdfIterations = 10_000)
        manager.real.createVault("135790".toCharArray())
        manager.lock()
        check(manager.unlock("135790".toCharArray())
            is app.aaral.vault.vault.ManagerUnlock.Success)
        val words = RecoveryPhrase.generate()
        manager.real.storeRecoverySlot(words)
        val data = Crypto.randomBytes(30_000)
        manager.real.importFile("doc.pdf", "application/pdf",
            ByteArrayInputStream(data), null)
        val backup = ByteArrayOutputStream()
        manager.exportBackup(backup)
        manager.lock()

        // Fresh install restore (new PIN slot is created on restore).
        val root2 = tmp.newFolder("mgr2")
        val restored = VaultManager(root2, cipher, kdfIterations = 10_000)
        val status = restored.restoreBackup(
            ByteArrayInputStream(backup.toByteArray()), words,
            "975310".toCharArray())
        assertEquals("ok", status)
        val items = restored.real.list()
        assertEquals(1, items.size)
        assertArrayEquals(data, restored.real.readFileBytes(items[0].id))
    }
}
