package app.aaral.vault

import app.aaral.vault.crypto.AesGcm
import app.aaral.vault.crypto.ChunkedCipher
import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import app.aaral.vault.crypto.Hkdf
import app.aaral.vault.crypto.Kdf
import app.aaral.vault.vault.UnlockResult
import app.aaral.vault.vault.VaultCore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

/** Software stand-in for the Android Keystore device layer. */
class SoftwareDeviceCipher : DeviceCipher {
    private val key = Crypto.randomBytes(32)
    override fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray =
        AesGcm.encrypt(key, plaintext, aad)
    override fun decrypt(blob: ByteArray, aad: ByteArray): ByteArray =
        AesGcm.decrypt(key, blob, aad)
}

class CryptoTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun expectFailure(block: () -> Unit) {
        try {
            block()
            fail("expected exception")
        } catch (e: Exception) {
            // expected: authentication / format failure, not silent success
        }
    }

    // ---- AES-GCM single-shot -------------------------------------------------

    @Test
    fun aesGcmRoundtrip() {
        val key = Crypto.randomBytes(32)
        val data = "গোপন ছবি".toByteArray(Charsets.UTF_8)
        val blob = AesGcm.encrypt(key, data, "aad".toByteArray())
        assertArrayEquals(data, AesGcm.decrypt(key, blob, "aad".toByteArray()))
    }

    @Test
    fun aesGcmWrongKeyAndTamperFail() {
        val key = Crypto.randomBytes(32)
        val blob = AesGcm.encrypt(key, ByteArray(100) { it.toByte() })
        expectFailure { AesGcm.decrypt(Crypto.randomBytes(32), blob) }
        val tampered = blob.copyOf()
        tampered[tampered.size - 1] = (tampered[tampered.size - 1].toInt() xor 1).toByte()
        expectFailure { AesGcm.decrypt(key, tampered) }
        expectFailure { AesGcm.decrypt(key, blob, "other-aad".toByteArray()) }
    }

    // ---- chunked cipher --------------------------------------------------------

    @Test
    fun chunkedRoundtripVariousSizes() {
        val key = Crypto.randomBytes(32)
        val chunk = 4096
        for (size in listOf(0, 1, 100, chunk - 1, chunk, chunk + 1, chunk * 3 + 17)) {
            val data = Crypto.randomBytes(size)
            val enc = ChunkedCipher.encryptBytes(key, data, chunk)
            assertArrayEquals("size=$size", data, ChunkedCipher.decryptBytes(key, enc))
        }
    }

    @Test
    fun chunkedTamperDetected() {
        val key = Crypto.randomBytes(32)
        val chunk = 4096
        val data = Crypto.randomBytes(chunk * 2 + 10)
        val enc = ChunkedCipher.encryptBytes(key, data, chunk)
        // Flip a byte in the first chunk.
        val t1 = enc.copyOf()
        t1[30] = (t1[30].toInt() xor 0xFF).toByte()
        expectFailure { ChunkedCipher.decryptBytes(key, t1) }
        // Flip a byte in the header (nonce prefix).
        val t2 = enc.copyOf()
        t2[15] = (t2[15].toInt() xor 0xFF).toByte()
        expectFailure { ChunkedCipher.decryptBytes(key, t2) }
        // Wrong key.
        expectFailure { ChunkedCipher.decryptBytes(Crypto.randomBytes(32), enc) }
    }

    @Test
    fun chunkedReorderDetected() {
        val key = Crypto.randomBytes(32)
        val chunk = 4096
        val data = Crypto.randomBytes(chunk * 3)
        val enc = ChunkedCipher.encryptBytes(key, data, chunk)
        val headerLen = 19
        val chunkLen = chunk + 16
        val c0 = enc.copyOfRange(headerLen, headerLen + chunkLen)
        val c1 = enc.copyOfRange(headerLen + chunkLen, headerLen + 2 * chunkLen)
        val rest = enc.copyOfRange(headerLen + 2 * chunkLen, enc.size)
        val reordered = enc.copyOfRange(0, headerLen) + c1 + c0 + rest
        expectFailure { ChunkedCipher.decryptBytes(key, reordered) }
    }

    @Test
    fun chunkedTruncationAndAppendDetected() {
        val key = Crypto.randomBytes(32)
        val chunk = 4096
        val data = Crypto.randomBytes(chunk * 2 + 10)
        val enc = ChunkedCipher.encryptBytes(key, data, chunk)
        // Truncate inside the final chunk.
        expectFailure { ChunkedCipher.decryptBytes(key, enc.copyOf(enc.size - 5)) }
        // Drop the final chunk entirely.
        expectFailure {
            ChunkedCipher.decryptBytes(key, enc.copyOf(19 + 2 * (chunk + 16)))
        }
        // Append garbage.
        expectFailure { ChunkedCipher.decryptBytes(key, enc + byteArrayOf(1, 2, 3)) }
    }

    // ---- KDF / HKDF --------------------------------------------------------------

    @Test
    fun kdfDeterministicAndPinSensitive() {
        val salt = Crypto.randomBytes(16)
        val a = Kdf.deriveKey("123456".toCharArray(), salt, 10_000)
        val b = Kdf.deriveKey("123456".toCharArray(), salt, 10_000)
        val c = Kdf.deriveKey("123457".toCharArray(), salt, 10_000)
        assertArrayEquals(a, b)
        assertFalse(a.contentEquals(c))
        assertEquals(32, a.size)
    }

    @Test
    fun hkdfPurposeSeparation() {
        val ikm = Crypto.randomBytes(32)
        val a = Hkdf.derive(ikm, "aaral-index-v1")
        val b = Hkdf.derive(ikm, "aaral-thumb-v1")
        assertFalse(a.contentEquals(b))
        assertArrayEquals(a, Hkdf.derive(ikm, "aaral-index-v1"))
    }

    // ---- VaultCore end-to-end ------------------------------------------------------

    private fun newVault(dir: File, cipher: DeviceCipher = SoftwareDeviceCipher()) =
        VaultCore(dir, cipher, kdfIterations = 10_000)

    @Test
    fun vaultCreateImportLockUnlockRoundtrip() {
        val dir = tmp.newFolder("vault")
        val cipher = SoftwareDeviceCipher()
        val vault = newVault(dir, cipher)
        assertFalse(vault.exists())
        vault.createVault("246810".toCharArray())
        assertTrue(vault.exists())
        assertTrue(vault.isUnlocked)

        val photo = Crypto.randomBytes(50_000)
        val thumb = Crypto.randomBytes(2_000)
        val entry = vault.importFile("NID-front.jpg", "image/jpeg",
            ByteArrayInputStream(photo), thumb)
        assertEquals(1, vault.list().size)
        assertArrayEquals(photo, vault.readFileBytes(entry.id))
        assertArrayEquals(thumb, vault.readThumbnail(entry.id))

        // Original name and plaintext must not appear anywhere on disk.
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            val bytes = f.readBytes()
            assertFalse(
                "plaintext name leaked in ${f.name}",
                String(bytes, Charsets.ISO_8859_1).contains("NID-front")
            )
            assertFalse("plaintext leaked in ${f.name}", containsSubarray(bytes, photo.copyOf(64)))
        }

        vault.lock()
        assertFalse(vault.isUnlocked)

        // Fresh instance, same device cipher: correct PIN opens the vault.
        val reopened = newVault(dir, cipher)
        assertEquals(UnlockResult.Success, reopened.unlock("246810".toCharArray()))
        assertEquals(1, reopened.list().size)
        assertArrayEquals(photo, reopened.readFileBytes(entry.id))

        // Delete removes entry and files.
        reopened.delete(entry.id)
        assertEquals(0, reopened.list().size)
        assertFalse(File(dir, "files/${entry.id}.bin").exists())
    }

    @Test
    fun vaultWrongPinFails() {
        val dir = tmp.newFolder("vault2")
        val cipher = SoftwareDeviceCipher()
        newVault(dir, cipher).createVault("111111".toCharArray())
        val vault = newVault(dir, cipher)
        assertEquals(UnlockResult.WrongPin, vault.unlock("222222".toCharArray()))
        assertFalse(vault.isUnlocked)
        // Correct PIN still works after one failure.
        assertEquals(UnlockResult.Success, vault.unlock("111111".toCharArray()))
    }

    @Test
    fun vaultCopiedToAnotherDeviceCannotUnlock() {
        // A different device cipher simulates vault files copied off the
        // phone: even the correct PIN must not open the vault.
        val dir = tmp.newFolder("vault3")
        newVault(dir, SoftwareDeviceCipher()).createVault("135790".toCharArray())
        val attacker = newVault(dir, SoftwareDeviceCipher())
        val result = attacker.unlock("135790".toCharArray())
        assertTrue(result is UnlockResult.WrongPin || result is UnlockResult.LockedOut)
        assertFalse(attacker.isUnlocked)
    }

    @Test
    fun vaultTamperedFileDetected() {
        val dir = tmp.newFolder("vault4")
        val cipher = SoftwareDeviceCipher()
        val vault = newVault(dir, cipher)
        vault.createVault("999888".toCharArray())
        val entry = vault.importFile("a.jpg", "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(10_000)), null)
        val f = File(dir, "files/${entry.id}.bin")
        val bytes = f.readBytes()
        bytes[100] = (bytes[100].toInt() xor 0xFF).toByte()
        f.writeBytes(bytes)
        expectFailure { vault.readFileBytes(entry.id) }
    }

    private fun containsSubarray(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }
}
