package app.aaral.vault.security

import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import java.io.File
import java.io.FileOutputStream

/**
 * Intruder selfie (phase 5): pure decision logic + encrypted store.
 * The camera capture itself lives in IntruderCamera (Android Camera2);
 * everything here is plain JVM so it is unit-testable.
 *
 * Why a separate key: a wrong PIN means the vault is locked and the
 * VMK is not in memory, so intruder photos cannot be encrypted with
 * the vault key. Instead they are encrypted with a separate,
 * device-bound Android Keystore key (see MainActivity: alias
 * "aaral_intruder_key_v1", distinct from the vault device key) and
 * kept in app-private storage. Plaintext JPEG bytes are never written
 * to disk; the timestamp is inside the ciphertext too. Photos can
 * only be decrypted on this device, and the UI only shows them inside
 * the real vault (never in the decoy session).
 */
object IntruderPolicy {

    /** Capture starts at this many consecutive wrong PINs. */
    const val THRESHOLD = 3

    /**
     * True when a just-failed PIN attempt should trigger a photo:
     * the feature is on, the camera permission is granted, and this
     * failure is at least the [THRESHOLD]-th in a row. The first two
     * wrong PINs (a typo, a family member) never photograph anyone.
     */
    fun shouldCapture(
        enabled: Boolean,
        cameraPermissionGranted: Boolean,
        consecutiveFailures: Int
    ): Boolean =
        enabled && cameraPermissionGranted &&
            consecutiveFailures >= THRESHOLD
}

/**
 * Encrypted intruder-photo store in an app-private directory.
 *
 * Each entry is one file "<random-hex-id>.bin" containing
 * DeviceCipher.encrypt(timestampMs(8, BE) || jpeg, aad) where the AAD
 * binds the entry id, so files cannot be swapped or renamed into a
 * different entry. Writes go through a temp file + rename, like the
 * vault's own metadata. At most [MAX_ENTRIES] photos are kept; adding
 * beyond that deletes the oldest, so repeated wrong PINs cannot fill
 * the disk.
 */
class IntruderStore(
    private val dir: File,
    private val cipher: DeviceCipher
) {

    data class Entry(
        val id: String,
        val timestampMs: Long,
        /** Decrypted JPEG bytes, in memory only. */
        val jpeg: ByteArray
    ) {
        // ByteArray in a data class: compare by content, not identity.
        override fun equals(other: Any?): Boolean =
            other is Entry && id == other.id &&
                timestampMs == other.timestampMs &&
                jpeg.contentEquals(other.jpeg)

        override fun hashCode(): Int =
            31 * (31 * id.hashCode() + timestampMs.hashCode()) +
                jpeg.contentHashCode()
    }

    private fun aad(id: String): ByteArray =
        "aaral-intruder-v1:$id".toByteArray(Charsets.UTF_8)

    private fun entryFiles(): List<File> =
        dir.listFiles { f -> f.isFile && ID_REGEX.matches(f.nameWithoutExtension) &&
            f.extension == "bin" }
            ?.sortedBy { it.lastModified() } ?: emptyList()

    private fun fileFor(id: String): File? =
        if (ID_REGEX.matches(id)) File(dir, "$id.bin") else null

    /**
     * Encrypts and stores one photo. Returns the entry id.
     * Throws on empty/oversized input or IO failure; callers on the
     * wrong-PIN path catch everything and stay silent.
     */
    @Synchronized
    fun add(jpeg: ByteArray, timestampMs: Long): String {
        require(jpeg.isNotEmpty()) { "empty photo" }
        require(jpeg.size <= MAX_JPEG_BYTES) { "photo too large" }
        dir.mkdirs()
        val id = Crypto.randomBytes(16)
            .joinToString("") { "%02x".format(it) }
        val payload = ByteArray(8 + jpeg.size)
        for (i in 0 until 8) {
            payload[i] = (timestampMs ushr (56 - 8 * i)).toByte()
        }
        jpeg.copyInto(payload, 8)
        val blob = try {
            cipher.encrypt(payload, aad(id))
        } finally {
            Crypto.zeroize(payload)
        }
        val tmp = File(dir, "$id.bin.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(blob)
            out.flush()
            out.fd.sync()
        }
        check(tmp.renameTo(File(dir, "$id.bin"))) { "rename failed" }
        prune()
        return id
    }

    /** Keeps only the newest [MAX_ENTRIES] entries. */
    @Synchronized
    fun prune() {
        val files = entryFiles()
        if (files.size > MAX_ENTRIES) {
            files.take(files.size - MAX_ENTRIES).forEach { it.delete() }
        }
    }

    fun count(): Int = entryFiles().size

    /**
     * How many stored photos arrived after [sinceMs] (by file time).
     * Used for the "new intruder attempts" notice after unlock,
     * without decrypting anything.
     */
    fun newCountSince(sinceMs: Long): Int =
        entryFiles().count { it.lastModified() > sinceMs }

    private fun readEntry(file: File): Entry? {
        val id = file.nameWithoutExtension
        return try {
            val payload = cipher.decrypt(file.readBytes(), aad(id))
            if (payload.size <= 8) return null
            var ts = 0L
            for (i in 0 until 8) {
                ts = (ts shl 8) or (payload[i].toLong() and 0xFF)
            }
            Entry(id, ts, payload.copyOfRange(8, payload.size))
        } catch (e: Exception) {
            // Corrupt / foreign-device entry: skip it in listings.
            // deleteAll() still removes it.
            null
        }
    }

    /** All readable entries, newest first. Corrupt files are skipped. */
    @Synchronized
    fun list(): List<Entry> =
        entryFiles().mapNotNull { readEntry(it) }
            .sortedByDescending { it.timestampMs }

    /** One entry by id, or null (unknown/corrupt/traversal id). */
    @Synchronized
    fun get(id: String): Entry? {
        val file = fileFor(id) ?: return null
        if (!file.isFile) return null
        return readEntry(file)
    }

    /** Deletes one entry. False for unknown or invalid ids. */
    @Synchronized
    fun delete(id: String): Boolean {
        val file = fileFor(id) ?: return false
        return file.isFile && file.delete()
    }

    /** Deletes every entry (including corrupt ones). Returns count. */
    @Synchronized
    fun deleteAll(): Int {
        var deleted = 0
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.delete()) deleted++
        }
        return deleted
    }

    companion object {
        const val MAX_ENTRIES = 50
        const val MAX_JPEG_BYTES = 2 * 1024 * 1024
        private val ID_REGEX = Regex("[0-9a-f]{32}")
    }
}
