package app.aaral.vault.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Aaral crypto core (pure JVM, no Android dependencies so it is unit-testable).
 *
 * Primitives used, all standard:
 *  - AES-256-GCM for data encryption (per-file random DEK, chunked for files).
 *  - Argon2id (memory-hard, t=3, m=32 MiB, p=1) to derive a KEK from
 *    the PIN; vaults created before v0.4 used PBKDF2-HMAC-SHA256
 *    (600k iterations) and are migrated to Argon2id on first unlock.
 *    Note the PIN-wrapped key is additionally wrapped by a
 *    non-exportable Android Keystore key (see DeviceCipher), so copied
 *    vault files cannot be brute-forced offline against the PIN at all.
 *  - HKDF-SHA256 to derive purpose-separated subkeys from the VMK.
 */
object Crypto {
    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    fun zeroize(b: ByteArray?) {
        b?.fill(0)
    }
}

/** Single-shot AES-256-GCM. Output format: nonce(12) || ciphertext||tag. */
object AesGcm {
    private const val NONCE_LEN = 12
    private const val TAG_BITS = 128

    fun encrypt(key: ByteArray, plaintext: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        val nonce = Crypto.randomBytes(NONCE_LEN)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        if (aad != null) cipher.updateAAD(aad)
        return nonce + cipher.doFinal(plaintext)
    }

    /** Throws AEADBadTagException if key/AAD/data do not match. */
    fun decrypt(key: ByteArray, blob: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        require(blob.size >= NONCE_LEN + TAG_BITS / 8) { "ciphertext too short" }
        val nonce = blob.copyOfRange(0, NONCE_LEN)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        if (aad != null) cipher.updateAAD(aad)
        return cipher.doFinal(blob, NONCE_LEN, blob.size - NONCE_LEN)
    }
}

/**
 * Chunked AES-256-GCM file encryption.
 *
 * Format: header(19) || chunk0 || chunk1 || ...
 *   header = magic "AARAL1"(6) || version(1) || chunkSize(4, BE) || noncePrefix(8)
 *   chunk i nonce = noncePrefix(8) || i(4, BE)
 *   chunk i AAD   = header || i(4, BE) || isLast(1)
 *   each chunk on disk is ciphertext||tag(16); plaintext chunk is up to
 *   chunkSize bytes (only the final chunk may be shorter, possibly empty).
 *
 * The AAD binding makes reordering, splicing chunks from another file,
 * truncation (missing final chunk) and appending garbage all fail
 * authentication instead of silently producing wrong plaintext.
 */
object ChunkedCipher {
    const val CHUNK_SIZE = 1 shl 20 // 1 MiB
    private const val TAG_LEN = 16
    private const val HEADER_LEN = 19
    private val MAGIC = "AARAL1".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1

    private fun header(chunkSize: Int, noncePrefix: ByteArray): ByteArray {
        val h = ByteArray(HEADER_LEN)
        MAGIC.copyInto(h, 0)
        h[6] = VERSION
        putIntBE(h, 7, chunkSize)
        noncePrefix.copyInto(h, 11)
        return h
    }

    private fun putIntBE(b: ByteArray, off: Int, v: Int) {
        b[off] = (v ushr 24).toByte()
        b[off + 1] = (v ushr 16).toByte()
        b[off + 2] = (v ushr 8).toByte()
        b[off + 3] = v.toByte()
    }

    private fun getIntBE(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

    private fun aad(header: ByteArray, index: Int, isLast: Boolean): ByteArray {
        val a = ByteArray(header.size + 5)
        header.copyInto(a, 0)
        putIntBE(a, header.size, index)
        a[header.size + 4] = if (isLast) 1 else 0
        return a
    }

    private fun nonce(noncePrefix: ByteArray, index: Int): ByteArray {
        val n = ByteArray(12)
        noncePrefix.copyInto(n, 0)
        putIntBE(n, 8, index)
        return n
    }

    private fun cipher(mode: Int, key: ByteArray, noncePrefix: ByteArray, header: ByteArray,
                       index: Int, isLast: Boolean): Cipher {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce(noncePrefix, index)))
        c.updateAAD(aad(header, index, isLast))
        return c
    }

    /** Encrypts [input] into [output]. Returns plaintext byte count. */
    fun encrypt(key: ByteArray, input: InputStream, output: OutputStream,
                chunkSize: Int = CHUNK_SIZE): Long {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        require(chunkSize in 1024..(16 shl 20)) { "bad chunk size" }
        val noncePrefix = Crypto.randomBytes(8)
        val header = header(chunkSize, noncePrefix)
        output.write(header)
        val push = PushbackInputStream(input, 1)
        var index = 0
        var total = 0L
        val buf = ByteArray(chunkSize)
        while (true) {
            val n = readFully(push, buf)
            val peek = push.read()
            val isLast = peek == -1
            if (!isLast) push.unread(peek)
            val ct = cipher(Cipher.ENCRYPT_MODE, key, noncePrefix, header, index, isLast)
                .doFinal(buf, 0, n)
            output.write(ct)
            total += n
            index++
            check(index >= 0) { "too many chunks" }
            if (isLast) break
        }
        output.flush()
        return total
    }

    /**
     * Decrypts [input] into [output]. Returns plaintext byte count.
     * Throws on any tampering, reordering, truncation or trailing data.
     * Note: plaintext of earlier chunks may already be written when a later
     * chunk fails authentication; callers writing to disk should use a
     * temporary file and rename only on success.
     */
    fun decrypt(key: ByteArray, input: InputStream, output: OutputStream): Long {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        val header = ByteArray(HEADER_LEN)
        if (readFully(input, header) < HEADER_LEN) throw EOFException("truncated header")
        require(header.copyOfRange(0, 6).contentEquals(MAGIC)) { "bad magic" }
        require(header[6] == VERSION) { "unsupported version" }
        val chunkSize = getIntBE(header, 7)
        require(chunkSize in 1024..(16 shl 20)) { "bad chunk size" }
        val noncePrefix = header.copyOfRange(11, 19)
        val push = PushbackInputStream(input, 1)
        var index = 0
        var total = 0L
        val buf = ByteArray(chunkSize + TAG_LEN)
        while (true) {
            val n = readFully(push, buf)
            if (n < TAG_LEN) throw EOFException("truncated chunk")
            val peek = push.read()
            val isLast = peek == -1
            if (!isLast) {
                push.unread(peek)
                // A non-final chunk must be completely full.
                require(n == buf.size) { "short non-final chunk" }
            }
            val pt = cipher(Cipher.DECRYPT_MODE, key, noncePrefix, header, index, isLast)
                .doFinal(buf, 0, n)
            output.write(pt)
            total += pt.size
            index++
            check(index >= 0) { "too many chunks" }
            if (isLast) break
        }
        output.flush()
        return total
    }

    fun encryptBytes(key: ByteArray, data: ByteArray, chunkSize: Int = CHUNK_SIZE): ByteArray {
        val out = ByteArrayOutputStream()
        encrypt(key, ByteArrayInputStream(data), out, chunkSize)
        return out.toByteArray()
    }

    fun decryptBytes(key: ByteArray, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        decrypt(key, ByteArrayInputStream(data), out)
        return out.toByteArray()
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var off = 0
        while (off < buf.size) {
            val r = input.read(buf, off, buf.size - off)
            if (r == -1) break
            off += r
        }
        return off
    }
}

/** KDF parameters stored in meta.bin so old vaults keep opening. */
sealed class KdfParams {
    data class Pbkdf2(val iterations: Int) : KdfParams()
    data class Argon2(val timeCost: Int, val memoryKiB: Int,
                      val parallelism: Int) : KdfParams()
}

/**
 * PIN key derivation. New PIN slots use Argon2id (memory-hard, so a
 * stolen device image is far more expensive to attack than with
 * PBKDF2 alone); PBKDF2 remains only to open pre-v0.4 vaults, which
 * are migrated on first successful unlock.
 */
object Kdf {
    const val DEFAULT_ITERATIONS = 600_000
    const val SALT_LEN = 16

    /** OWASP-aligned Argon2id parameters for a phone unlock. */
    val DEFAULT_PARAMS: KdfParams =
        KdfParams.Argon2(timeCost = 3, memoryKiB = 32 * 1024, parallelism = 1)

    fun deriveKey(pin: CharArray, salt: ByteArray, params: KdfParams): ByteArray =
        when (params) {
            is KdfParams.Pbkdf2 -> deriveKey(pin, salt, params.iterations)
            is KdfParams.Argon2 -> {
                val password = String(pin).toByteArray(Charsets.UTF_8)
                try {
                    Argon2id.hash(password, salt, params.timeCost,
                        params.memoryKiB, params.parallelism, 32)
                } finally {
                    Crypto.zeroize(password)
                }
            }
        }

    fun deriveKey(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin, salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/** HKDF-SHA256 (RFC 5869) for purpose-separated subkeys. */
object Hkdf {
    fun derive(ikm: ByteArray, info: String, length: Int = 32, salt: ByteArray? = null): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val actualSalt = salt ?: ByteArray(32)
        mac.init(SecretKeySpec(actualSalt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        val out = ByteArrayOutputStream()
        var t = ByteArray(0)
        var counter = 1
        while (out.size() < length) {
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info.toByteArray(Charsets.UTF_8))
            mac.update(counter.toByte())
            t = mac.doFinal()
            out.write(t)
            counter++
        }
        Crypto.zeroize(prk)
        return out.toByteArray().copyOf(length)
    }
}

/**
 * A device-bound encryption layer. On Android this is backed by a
 * non-exportable Android Keystore key: blobs it produces can only be
 * decrypted on the same device, so vault files copied off the phone cannot
 * be attacked offline (e.g. by brute-forcing the PIN).
 */
interface DeviceCipher {
    fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray
    fun decrypt(blob: ByteArray, aad: ByteArray): ByteArray
}
