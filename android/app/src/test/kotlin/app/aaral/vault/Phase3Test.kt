package app.aaral.vault

import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.vault.ManagerUnlock
import app.aaral.vault.vault.VaultManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Phase 3 tests: decoy vault isolation, recovery phrase, forgot-PIN
 * recovery, encrypted backup roundtrip and atomic restore.
 */
class Phase3Test {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun newManager(name: String): VaultManager {
        val root = tmp.newFolder(name)
        return VaultManager(root, SoftwareDeviceCipher(), kdfIterations = 10_000)
    }

    private fun VaultManager.createReal(pin: String = "135790") {
        real.createVault(pin.toCharArray())
        real.lock()
        val r = unlock(pin.toCharArray())
        check(r is ManagerUnlock.Success && !r.decoy)
    }

    private fun importBytes(m: VaultManager, name: String, data: ByteArray) =
        m.current.importFile(name, "image/jpeg", ByteArrayInputStream(data), null)

    // ---- recovery phrase ---------------------------------------------------

    @Test
    fun bip39KnownVectorAndChecksum() {
        // All-zero entropy is the classic BIP39 test vector.
        val words = RecoveryPhrase.fromEntropy(ByteArray(32))
        assertEquals(24, words.size)
        assertEquals(List(23) { "abandon" } + "art", words)
        assertTrue(RecoveryPhrase.isValid(words))
        // One word changed -> checksum (almost certainly) breaks; use a
        // word that definitely breaks it for this vector.
        val broken = words.toMutableList().also { it[23] = "zoo" }
        assertFalse(RecoveryPhrase.isValid(broken))
        assertFalse(RecoveryPhrase.isValid(words.drop(1)))
        assertFalse(RecoveryPhrase.isValid(List(24) { "notaword" }))
        val generated = RecoveryPhrase.generate()
        assertTrue(RecoveryPhrase.isValid(generated))
        assertEquals(generated, RecoveryPhrase.normalize(
            generated.joinToString("  \n").uppercase()))
    }

    // ---- decoy vault ---------------------------------------------------------

    @Test
    fun decoyIsFullySeparateVault() {
        val m = newManager("decoy")
        m.createReal()
        val realData = Crypto.randomBytes(3_000)
        importBytes(m, "real-secret.jpg", realData)
        val album = m.current.createAlbum("Real album")

        // Wrong real PIN and same-as-real decoy PIN are refused.
        assertEquals("wrong", m.setupDecoy("000000".toCharArray(), "246810".toCharArray()))
        assertEquals("same", m.setupDecoy("135790".toCharArray(), "135790".toCharArray()))
        assertEquals("ok", m.setupDecoy("135790".toCharArray(), "246810".toCharArray()))
        assertEquals("exists", m.setupDecoy("135790".toCharArray(), "111111".toCharArray()))

        // Decoy PIN opens an empty, separate vault.
        m.lock()
        val r = m.unlock("246810".toCharArray())
        assertTrue(r is ManagerUnlock.Success && r.decoy)
        assertEquals(0, m.current.list().size)
        assertEquals(0, m.current.listAlbums().size)
        val decoyData = Crypto.randomBytes(2_000)
        importBytes(m, "holiday.jpg", decoyData)
        assertEquals(1, m.current.list().size)

        // Real PIN still opens the real vault with only its own files.
        m.lock()
        val r2 = m.unlock("135790".toCharArray())
        assertTrue(r2 is ManagerUnlock.Success && !r2.decoy)
        val items = m.current.list()
        assertEquals(1, items.size)
        assertEquals("real-secret.jpg", items[0].name)
        assertArrayEquals(realData, m.current.readFileBytes(items[0].id))
        assertEquals(album.id, m.current.listAlbums()[0].id)
    }

    @Test
    fun decoyUseDoesNotCountAsFailedRealAttempt() {
        val m = newManager("decoy-lockout")
        m.createReal()
        assertEquals("ok", m.setupDecoy("135790".toCharArray(), "246810".toCharArray()))
        // Open the decoy many times: the real vault must never lock out.
        repeat(7) {
            m.lock()
            assertTrue(m.unlock("246810".toCharArray()) is ManagerUnlock.Success)
        }
        m.lock()
        assertTrue(m.unlock("135790".toCharArray()) is ManagerUnlock.Success)
        // Wrong PINs do lock out, for both vaults.
        m.lock()
        repeat(4) {
            assertTrue(m.unlock("999999".toCharArray()) is ManagerUnlock.WrongPin)
        }
        assertTrue(m.unlock("999999".toCharArray()) is ManagerUnlock.LockedOut)
        assertTrue(m.unlock("135790".toCharArray()) is ManagerUnlock.LockedOut)
        assertTrue(m.unlock("246810".toCharArray()) is ManagerUnlock.LockedOut)
    }

    @Test
    fun pinChangeCannotCollideWithOtherVault() {
        val m = newManager("pin-collide")
        m.createReal()
        assertEquals("ok", m.setupDecoy("135790".toCharArray(), "246810".toCharArray()))
        // Real PIN cannot become the decoy PIN and vice versa.
        assertEquals("same", m.changeActivePin("135790".toCharArray(), "246810".toCharArray()))
        assertEquals("ok", m.changeActivePin("135790".toCharArray(), "112233".toCharArray()))
        m.lock()
        assertTrue(m.unlock("246810".toCharArray()) is ManagerUnlock.Success)
        assertEquals("same", m.changeActivePin("246810".toCharArray(), "112233".toCharArray()))
        // Removing the decoy needs the real PIN and deletes only the decoy.
        m.lock()
        assertTrue(m.unlock("112233".toCharArray()) is ManagerUnlock.Success)
        assertEquals("wrong", m.removeDecoy("246810".toCharArray()))
        assertEquals("ok", m.removeDecoy("112233".toCharArray()))
        assertFalse(m.decoyConfigured)
        m.lock()
        assertTrue(m.unlock("246810".toCharArray()) is ManagerUnlock.WrongPin)
        assertTrue(m.unlock("112233".toCharArray()) is ManagerUnlock.Success)
    }

    // ---- recovery / forgot PIN ----------------------------------------------

    @Test
    fun forgotPinRecoveryResetsPin() {
        val m = newManager("recovery")
        m.createReal()
        val data = Crypto.randomBytes(4_000)
        importBytes(m, "nid.jpg", data)
        val words = RecoveryPhrase.generate()
        m.real.storeRecoverySlot(words)
        assertTrue(m.real.hasRecoverySlot())
        m.lock()

        // Wrong (but checksum-valid) phrase is refused.
        val wrongWords = RecoveryPhrase.generate()
        assertTrue(m.recoverWithPhrase(wrongWords) is ManagerUnlock.WrongPin)
        assertFalse(m.real.isUnlocked)

        // Correct phrase opens the real vault; new PIN is forced.
        val r = m.recoverWithPhrase(words)
        assertTrue(r is ManagerUnlock.Success && !r.decoy)
        assertEquals(1, m.current.list().size)
        assertTrue(m.resetPinAfterRecovery("998877".toCharArray()))
        m.lock()
        assertTrue(m.unlock("135790".toCharArray()) is ManagerUnlock.WrongPin)
        assertTrue(m.unlock("998877".toCharArray()) is ManagerUnlock.Success)
        val item = m.current.list()[0]
        assertArrayEquals(data, m.current.readFileBytes(item.id))
    }

    // ---- backup ---------------------------------------------------------------

    private fun managerWithBackup(name: String): Triple<VaultManager, List<String>, ByteArray> {
        val m = newManager(name)
        m.createReal()
        val data = Crypto.randomBytes(50_000)
        val album = m.current.createAlbum("Docs")
        m.current.importFile("passport.pdf", "application/pdf",
            ByteArrayInputStream(data), Crypto.randomBytes(500), album.id)
        importBytes(m, "photo.jpg", Crypto.randomBytes(3_000))
        val words = RecoveryPhrase.generate()
        m.real.storeRecoverySlot(words)
        val out = ByteArrayOutputStream()
        m.exportBackup(out)
        return Triple(m, words, out.toByteArray())
    }

    @Test
    fun backupRoundtripToFreshInstall() {
        val (_, words, backup) = managerWithBackup("backup-src")
        // Backup bytes contain no plaintext names.
        assertFalse(String(backup, Charsets.ISO_8859_1).contains("passport"))

        val fresh = newManager("backup-dst")
        // Wrong phrase does not open it and creates nothing.
        val wrong = RecoveryPhrase.generate()
        assertEquals("wrongPhrase", fresh.restoreBackup(
            ByteArrayInputStream(backup), wrong, "555555".toCharArray()))
        assertFalse(fresh.real.exists())

        assertEquals("ok", fresh.restoreBackup(
            ByteArrayInputStream(backup), words, "555555".toCharArray()))
        assertTrue(fresh.real.isUnlocked)
        val items = fresh.current.list()
        assertEquals(2, items.size)
        assertEquals(1, fresh.current.listAlbums().size)
        val pdf = items.first { it.name == "passport.pdf" }
        assertEquals(50_000, fresh.current.readFileBytes(pdf.id).size)
        assertTrue(fresh.current.readThumbnail(pdf.id) != null)
        // Recovery slot came along: forgot-PIN works on the new phone.
        fresh.lock()
        assertTrue(fresh.unlock("135790".toCharArray()) is ManagerUnlock.WrongPin)
        assertTrue(fresh.recoverWithPhrase(words) is ManagerUnlock.Success)
    }

    @Test
    fun failedRestoreLeavesExistingVaultIntact() {
        val (_, words, backup) = managerWithBackup("backup-src2")
        val m = newManager("backup-existing")
        m.createReal("121212")
        val keepData = Crypto.randomBytes(2_500)
        importBytes(m, "keep.jpg", keepData)

        // Truncated backup.
        val truncated = backup.copyOf(backup.size / 2)
        assertEquals("corrupt", m.restoreBackup(
            ByteArrayInputStream(truncated), words, "343434".toCharArray()))
        // Bit-flipped backup (payload authentication must fail).
        val flipped = backup.copyOf()
        flipped[flipped.size - 5] = (flipped[flipped.size - 5].toInt() xor 1).toByte()
        assertEquals("corrupt", m.restoreBackup(
            ByteArrayInputStream(flipped), words, "343434".toCharArray()))
        // Garbage file.
        assertEquals("corrupt", m.restoreBackup(
            ByteArrayInputStream(Crypto.randomBytes(1_000)), words,
            "343434".toCharArray()))

        // Existing vault untouched and still opens with its PIN.
        m.lock()
        assertTrue(m.unlock("121212".toCharArray()) is ManagerUnlock.Success)
        val items = m.current.list()
        assertEquals(1, items.size)
        assertArrayEquals(keepData, m.current.readFileBytes(items[0].id))

        // A good restore does replace it.
        assertEquals("ok", m.restoreBackup(
            ByteArrayInputStream(backup), words, "343434".toCharArray()))
        assertEquals(2, m.current.list().size)
        m.lock()
        assertTrue(m.unlock("343434".toCharArray()) is ManagerUnlock.Success)
    }

    @Test
    fun backupExcludesDecoy() {
        val m = newManager("backup-decoy")
        m.createReal()
        importBytes(m, "real.jpg", Crypto.randomBytes(2_000))
        assertEquals("ok", m.setupDecoy("135790".toCharArray(), "246810".toCharArray()))
        m.lock()
        assertTrue(m.unlock("246810".toCharArray()) is ManagerUnlock.Success)
        importBytes(m, "decoy-only.jpg", Crypto.randomBytes(2_000))
        m.lock()
        assertTrue(m.unlock("135790".toCharArray()) is ManagerUnlock.Success)
        val words = RecoveryPhrase.generate()
        m.real.storeRecoverySlot(words)
        val out = ByteArrayOutputStream()
        m.exportBackup(out)

        val fresh = newManager("backup-decoy-dst")
        assertEquals("ok", fresh.restoreBackup(
            ByteArrayInputStream(out.toByteArray()), words, "555555".toCharArray()))
        assertEquals(listOf("real.jpg"), fresh.current.list().map { it.name })
        assertFalse(fresh.decoyConfigured)
    }
}
