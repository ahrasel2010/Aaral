package app.aaral.vault.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.text.Normalizer
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 24-word recovery phrase (BIP39, English wordlist, 256-bit entropy +
 * 8-bit checksum).
 *
 * The phrase is never stored. From it we derive (BIP39 seed stretching,
 * then HKDF) a key-encryption key that wraps a copy of the VMK into a
 * "recovery slot". Unlike the PIN slot, the recovery slot is deliberately
 * NOT device-bound: together with an encrypted backup it lets the owner
 * restore the vault on a new phone. The 256-bit entropy makes guessing
 * the phrase infeasible; whoever holds the phrase holds the vault, so it
 * must be written down and kept somewhere safe and offline.
 */
object RecoveryPhrase {
    const val WORD_COUNT = 24

    fun generate(): List<String> = fromEntropy(Crypto.randomBytes(32))

    fun fromEntropy(entropy: ByteArray): List<String> {
        require(entropy.size == 32) { "entropy must be 32 bytes" }
        val checksum = MessageDigest.getInstance("SHA-256").digest(entropy)[0]
        val bits = BooleanArray(264)
        for (i in 0 until 256) {
            bits[i] = (entropy[i / 8].toInt() shr (7 - i % 8)) and 1 == 1
        }
        for (i in 0 until 8) {
            bits[256 + i] = (checksum.toInt() shr (7 - i)) and 1 == 1
        }
        return (0 until WORD_COUNT).map { w ->
            var idx = 0
            for (b in 0 until 11) {
                idx = (idx shl 1) or if (bits[w * 11 + b]) 1 else 0
            }
            Bip39Words.WORDS[idx]
        }
    }

    /** Splits free-form user input into lowercase words. */
    fun normalize(input: String): List<String> =
        input.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }

    /** True iff 24 known words with a correct BIP39 checksum. */
    fun isValid(words: List<String>): Boolean {
        if (words.size != WORD_COUNT) return false
        val bits = BooleanArray(264)
        for ((w, word) in words.withIndex()) {
            val idx = Bip39Words.WORDS.indexOf(word)
            if (idx < 0) return false
            for (b in 0 until 11) {
                bits[w * 11 + b] = (idx shr (10 - b)) and 1 == 1
            }
        }
        val entropy = ByteArray(32)
        for (i in 0 until 256) {
            if (bits[i]) entropy[i / 8] =
                (entropy[i / 8].toInt() or (1 shl (7 - i % 8))).toByte()
        }
        val checksum = MessageDigest.getInstance("SHA-256").digest(entropy)[0]
        for (i in 0 until 8) {
            val expected = (checksum.toInt() shr (7 - i)) and 1 == 1
            if (bits[256 + i] != expected) return false
        }
        return true
    }

    /** BIP39 seed: PBKDF2-HMAC-SHA512, 2048 iterations, salt "mnemonic". */
    fun seed(words: List<String>): ByteArray {
        val phrase = Normalizer.normalize(
            words.joinToString(" "), Normalizer.Form.NFKD)
        val salt = Normalizer.normalize("mnemonic", Normalizer.Form.NFKD)
            .toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(phrase.toCharArray(), salt, 2048, 512)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Key that wraps the VMK in the recovery slot. */
    fun kek(words: List<String>): ByteArray {
        val seed = seed(words)
        try {
            return Hkdf.derive(seed, "aaral-recovery-kek-v1")
        } finally {
            Crypto.zeroize(seed)
        }
    }
}

/**
 * Recovery slot file format: magic "AARALREC"(8) || version(1) ||
 * AES-256-GCM(recovery KEK, VMK). Safe to copy off-device (it also rides
 * in the backup header): without the 24 words it reveals nothing.
 */
object RecoverySlot {
    private val MAGIC = "AARALREC".toByteArray(Charsets.US_ASCII)
    private val AAD = "aaral-vmk-recovery-v1".toByteArray(Charsets.UTF_8)

    fun wrap(vmk: ByteArray, words: List<String>): ByteArray {
        require(RecoveryPhrase.isValid(words)) { "invalid recovery phrase" }
        val kek = RecoveryPhrase.kek(words)
        try {
            val blob = AesGcm.encrypt(kek, vmk, AAD)
            val baos = ByteArrayOutputStream()
            DataOutputStream(baos).use { out ->
                out.write(MAGIC)
                out.writeByte(1)
                out.writeInt(blob.size)
                out.write(blob)
            }
            return baos.toByteArray()
        } finally {
            Crypto.zeroize(kek)
        }
    }

    /** Returns the VMK, or null if the phrase is wrong / slot is corrupt. */
    fun unwrap(slot: ByteArray, words: List<String>): ByteArray? {
        if (!RecoveryPhrase.isValid(words)) return null
        return try {
            DataInputStream(ByteArrayInputStream(slot)).use { input ->
                val magic = ByteArray(MAGIC.size)
                input.readFully(magic)
                require(magic.contentEquals(MAGIC)) { "bad recovery magic" }
                require(input.readByte().toInt() == 1) { "bad recovery version" }
                val blob = ByteArray(input.readInt()).also { input.readFully(it) }
                val kek = RecoveryPhrase.kek(words)
                try {
                    AesGcm.decrypt(kek, blob, AAD)
                } finally {
                    Crypto.zeroize(kek)
                }
            }
        } catch (e: Exception) {
            null
        }
    }
}
