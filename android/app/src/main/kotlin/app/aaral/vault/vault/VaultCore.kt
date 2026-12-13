package app.aaral.vault.vault

import app.aaral.vault.crypto.AesGcm
import app.aaral.vault.crypto.ChunkedCipher
import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import app.aaral.vault.crypto.Hkdf
import app.aaral.vault.crypto.Kdf
import app.aaral.vault.crypto.KdfParams
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.crypto.RecoverySlot
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import javax.crypto.AEADBadTagException

data class VaultEntry(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val addedAt: Long,
    val hasThumb: Boolean,
    val albumId: String?,
    /** Video/audio length; 0 when unknown or not applicable. */
    val durationMs: Long = 0,
    /** PDF page count; 0 when unknown or not applicable. */
    val pageCount: Int = 0,
    /** Original folder (MediaStore RELATIVE_PATH) for unlock return. */
    val originPath: String? = null,
    /** Original SAF document ("authority|documentId"), if any. */
    val originDoc: String? = null
)

data class VaultAlbum(
    val id: String,
    val name: String,
    val createdAt: Long,
    val count: Int
)

sealed class UnlockResult {
    object Success : UnlockResult()
    object WrongPin : UnlockResult()
    data class LockedOut(val untilEpochMs: Long) : UnlockResult()
}

/**
 * Aaral vault storage and key management (pure JVM; Android specifics are
 * injected via [DeviceCipher]).
 *
 * On-disk layout under [dir]:
 *   meta.bin        KDF params/salt + wrapped VMK + failed-attempt state.
 *                   Contains no secrets in plaintext: the VMK is wrapped by a
 *                   PIN-derived KEK, and that blob is wrapped again by the
 *                   device-bound Keystore key.
 *   index.bin       Albums + entry metadata (names, wrapped per-file DEKs,
 *                   ...), AES-256-GCM encrypted with a VMK-derived subkey.
 *                   Original file names never appear in plaintext on disk.
 *                   v0.1 wrote index format v1 (entries only); v0.2 added
 *                   v2 (albums + per-entry albumId); v0.2.1 adds v3
 *                   (per-entry durationMs + pageCount for grid badges);
 *                   v0.3.1 adds v4 (per-entry origin folder/document so
 *                   unlock returns the file to where it was locked from).
 *                   Older formats are read and migrated on the next save.
 *                   Existing vaults keep working unchanged.
 *   recovery.bin    Optional recovery slot: the VMK wrapped by a key
 *                   derived from the 24-word recovery phrase. NOT
 *                   device-bound, so a backup + phrase restores the
 *                   vault on a new phone. The phrase itself is never
 *                   stored. Real vault only; the decoy has none.
 *   bio.bin         Optional biometric slot: the VMK wrapped by a
 *                   biometric-bound Keystore key (Android layer), that blob
 *                   wrapped again by the device key. Absent when biometric
 *                   unlock is off. The PIN slot in meta.bin always remains
 *                   as fallback.
 *   files/<id>.bin  Chunked AES-256-GCM ciphertext, random id as file name.
 *   thumbs/<id>.bin Encrypted JPEG thumbnail (VMK-derived subkey).
 *
 * The VMK exists in plaintext only in memory while unlocked and is zeroized
 * on [lock].
 */
class VaultCore(
    private val dir: File,
    private val deviceCipher: DeviceCipher,
    private val kdfIterations: Int = Kdf.DEFAULT_ITERATIONS,
    /**
     * KDF for NEW pin slots. Null means: Argon2id defaults, except in
     * tests that pass a small [kdfIterations], which keep fast PBKDF2.
     */
    private val newSlotKdf: KdfParams? = null
) {
    private val slotKdf: KdfParams get() = newSlotKdf
        ?: if (kdfIterations == Kdf.DEFAULT_ITERATIONS) Kdf.DEFAULT_PARAMS
           else KdfParams.Pbkdf2(kdfIterations)
    private val metaFile get() = File(dir, "meta.bin")
    private val indexFile get() = File(dir, "index.bin")
    private val bioFile get() = File(dir, "bio.bin")
    private val recoveryFile get() = File(dir, "recovery.bin")

    /** Vault directory (backup export reads the encrypted files from it). */
    val vaultDir: File get() = dir
    private val filesDir get() = File(dir, "files")
    private val thumbsDir get() = File(dir, "thumbs")

    private var vmk: ByteArray? = null
    private var indexKey: ByteArray? = null
    private var thumbKey: ByteArray? = null
    private var dekWrapKey: ByteArray? = null
    private var entries: MutableList<Entry> = mutableListOf()
    private var albums: MutableList<Album> = mutableListOf()

    private class Entry(
        val id: String,
        var name: String,
        val mime: String,
        val size: Long,
        val addedAt: Long,
        val wrappedDek: ByteArray,
        val hasThumb: Boolean,
        var albumId: String?,
        val durationMs: Long = 0,
        val pageCount: Int = 0,
        val originPath: String? = null,
        val originDoc: String? = null
    ) {
        fun toPublic() = VaultEntry(
            id, name, mime, size, addedAt, hasThumb, albumId,
            durationMs, pageCount, originPath, originDoc)
    }

    private class Album(
        val id: String,
        var name: String,
        val createdAt: Long
    )

    private class Meta(
        val kdf: KdfParams,
        val salt: ByteArray,
        val wrappedVmk: ByteArray,
        var failCount: Int,
        var lockUntilMs: Long
    )

    val isUnlocked: Boolean get() = vmk != null

    fun exists(): Boolean = metaFile.isFile

    // ---- vault creation / unlock / lock ------------------------------------

    @Synchronized
    fun createVault(pin: CharArray) {
        requireValidPin(pin)
        check(!exists()) { "vault already exists" }
        dir.mkdirs(); filesDir.mkdirs(); thumbsDir.mkdirs()
        val newVmk = Crypto.randomBytes(32)
        writePinSlot(pin, newVmk, failCount = 0, lockUntilMs = 0L)
        adoptVmk(newVmk)
        entries = mutableListOf()
        albums = mutableListOf()
        saveIndex()
    }

    @Synchronized
    fun unlock(pin: CharArray): UnlockResult {
        requireValidPin(pin)
        check(exists()) { "no vault" }
        if (isUnlocked) return UnlockResult.Success
        val meta = readMeta()
        val now = System.currentTimeMillis()
        if (meta.lockUntilMs > now) return UnlockResult.LockedOut(meta.lockUntilMs)
        val kek = Kdf.deriveKey(pin, meta.salt, meta.kdf)
        try {
            val pinWrapped = deviceCipher.decrypt(meta.wrappedVmk, AAD_VMK_DEVICE)
            val candidate = AesGcm.decrypt(kek, pinWrapped, AAD_VMK_PIN)
            // Correct PIN. Migrate a pre-v0.4 PBKDF2 slot to Argon2id
            // (same PIN, same VMK); otherwise just clear lockout state.
            if (meta.kdf is KdfParams.Pbkdf2 && slotKdf is KdfParams.Argon2) {
                writePinSlot(pin, candidate, failCount = 0, lockUntilMs = 0L)
            } else {
                meta.failCount = 0
                meta.lockUntilMs = 0L
                writeMeta(meta)
            }
            adoptVmk(candidate)
            try {
                loadIndexIntoMemory()
            } catch (e: Exception) {
                // Corrupt index: never leave a half-unlocked vault.
                lock()
                throw IllegalStateException(
                    "vault index is damaged; restore from backup", e)
            }
            return UnlockResult.Success
        } catch (e: AEADBadTagException) {
            meta.failCount += 1
            if (meta.failCount >= MAX_FREE_ATTEMPTS) {
                val over = meta.failCount - MAX_FREE_ATTEMPTS
                val delaySec = minOf(30L shl minOf(over, 5), 900L)
                meta.lockUntilMs = now + delaySec * 1000
            }
            writeMeta(meta)
            return if (meta.lockUntilMs > now) UnlockResult.LockedOut(meta.lockUntilMs)
            else UnlockResult.WrongPin
        } finally {
            Crypto.zeroize(kek)
        }
    }

    /**
     * Unlocks with a VMK obtained from the biometric slot. The candidate is
     * validated by decrypting the index; a wrong/corrupt candidate leaves
     * the vault locked and returns false (PIN remains available).
     */
    @Synchronized
    fun unlockWithVmk(candidate: ByteArray): Boolean {
        check(exists()) { "no vault" }
        if (isUnlocked) return true
        if (candidate.size != 32) return false
        adoptVmk(candidate.copyOf())
        return try {
            loadIndexIntoMemory()
            true
        } catch (e: Exception) {
            lock()
            false
        }
    }

    @Synchronized
    fun lock() {
        Crypto.zeroize(vmk); vmk = null
        Crypto.zeroize(indexKey); indexKey = null
        Crypto.zeroize(thumbKey); thumbKey = null
        Crypto.zeroize(dekWrapKey); dekWrapKey = null
        entries = mutableListOf()
        albums = mutableListOf()
    }

    private fun adoptVmk(newVmk: ByteArray) {
        vmk = newVmk
        indexKey = Hkdf.derive(newVmk, "aaral-index-v1")
        thumbKey = Hkdf.derive(newVmk, "aaral-thumb-v1")
        dekWrapKey = Hkdf.derive(newVmk, "aaral-dek-wrap-v1")
    }

    private fun requireUnlocked() {
        check(isUnlocked) { "vault is locked" }
    }

    private fun requireValidPin(pin: CharArray) {
        require(pin.size == 6 && pin.all { it.isDigit() }) { "PIN must be 6 digits" }
    }

    /** Writes meta.bin with [vmkBytes] wrapped under [pin] (fresh salt). */
    private fun writePinSlot(pin: CharArray, vmkBytes: ByteArray,
                             failCount: Int, lockUntilMs: Long) {
        val salt = Crypto.randomBytes(Kdf.SALT_LEN)
        val kek = Kdf.deriveKey(pin, salt, slotKdf)
        try {
            val pinWrapped = AesGcm.encrypt(kek, vmkBytes, AAD_VMK_PIN)
            val deviceWrapped = deviceCipher.encrypt(pinWrapped, AAD_VMK_DEVICE)
            dir.mkdirs()
            writeMeta(Meta(slotKdf, salt, deviceWrapped, failCount, lockUntilMs))
        } finally {
            Crypto.zeroize(kek)
        }
    }

    /**
     * Changes the PIN. Verifies [oldPin] against the stored slot first;
     * returns false (and changes nothing) if it is wrong. The VMK itself
     * does not change, so files and the biometric slot keep working.
     * Must be called while unlocked.
     */
    @Synchronized
    fun changePin(oldPin: CharArray, newPin: CharArray): Boolean {
        requireUnlocked()
        requireValidPin(oldPin)
        requireValidPin(newPin)
        val meta = readMeta()
        val kek = Kdf.deriveKey(oldPin, meta.salt, meta.kdf)
        try {
            val pinWrapped = deviceCipher.decrypt(meta.wrappedVmk, AAD_VMK_DEVICE)
            val candidate = AesGcm.decrypt(kek, pinWrapped, AAD_VMK_PIN)
            val matches = candidate.contentEquals(vmk)
            Crypto.zeroize(candidate)
            if (!matches) return false
        } catch (e: AEADBadTagException) {
            return false
        } finally {
            Crypto.zeroize(kek)
        }
        writePinSlot(newPin, vmk!!, failCount = 0, lockUntilMs = 0L)
        return true
    }

    // ---- biometric slot ------------------------------------------------------
    // The Android layer wraps the VMK with a biometric-bound Keystore key
    // and hands us the opaque blob; we wrap it once more with the device
    // key so a copied bio.bin is useless off-device even before the
    // biometric check.

    @Synchronized
    fun hasBiometricSlot(): Boolean = bioFile.isFile

    /** Copy of the VMK for wrapping into a biometric slot. Unlocked only. */
    @Synchronized
    fun exportVmkForBiometric(): ByteArray {
        requireUnlocked()
        return vmk!!.copyOf()
    }

    @Synchronized
    fun storeBiometricSlot(innerBlob: ByteArray) {
        requireUnlocked()
        dir.mkdirs()
        writeAtomic(bioFile, deviceCipher.encrypt(innerBlob, AAD_VMK_BIO_DEVICE))
    }

    /** Inner (biometric-wrapped) blob, or null if no slot / unreadable. */
    @Synchronized
    fun readBiometricSlot(): ByteArray? {
        if (!bioFile.isFile) return null
        return try {
            deviceCipher.decrypt(bioFile.readBytes(), AAD_VMK_BIO_DEVICE)
        } catch (e: Exception) {
            null
        }
    }

    @Synchronized
    fun clearBiometricSlot() {
        bioFile.delete()
    }


    /**
     * Pure PIN check with no side effects: does not touch the
     * failed-attempt counter and does not unlock. The vault manager uses
     * this to tell the real PIN from the decoy PIN without a correct
     * decoy entry counting as a failed real attempt (or vice versa);
     * lockout accounting lives in the manager.
     */
    @Synchronized
    fun checkPin(pin: CharArray): Boolean {
        if (!exists()) return false
        return try {
            requireValidPin(pin)
            val meta = readMeta()
            val kek = Kdf.deriveKey(pin, meta.salt, meta.kdf)
            try {
                val pinWrapped = deviceCipher.decrypt(meta.wrappedVmk, AAD_VMK_DEVICE)
                val candidate = AesGcm.decrypt(kek, pinWrapped, AAD_VMK_PIN)
                val ok = candidate.size == 32 && indexDecryptsWith(candidate)
                Crypto.zeroize(candidate)
                ok
            } finally {
                Crypto.zeroize(kek)
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun indexDecryptsWith(candidateVmk: ByteArray): Boolean {
        if (!indexFile.isFile) return true
        val key = Hkdf.derive(candidateVmk, "aaral-index-v1")
        return try {
            AesGcm.decrypt(key, indexFile.readBytes(), AAD_INDEX)
            true
        } catch (e: Exception) {
            false
        } finally {
            Crypto.zeroize(key)
        }
    }

    /**
     * Clears this vault's own failed-attempt state. Since v0.3 the
     * manager owns lockout accounting (shared across real/decoy), so a
     * stale per-vault lockout from an older version must not block a
     * PIN the manager has already verified.
     */
    @Synchronized
    fun clearMetaLockout() {
        if (!exists()) return
        val meta = readMeta()
        if (meta.failCount != 0 || meta.lockUntilMs != 0L) {
            meta.failCount = 0
            meta.lockUntilMs = 0L
            writeMeta(meta)
        }
    }

    /**
     * Replaces the PIN slot without knowing the old PIN. Only callable
     * while unlocked — used after recovery-phrase unlock, where forcing
     * a fresh PIN is the whole point. The VMK does not change.
     */
    @Synchronized
    fun resetPin(newPin: CharArray) {
        requireUnlocked()
        requireValidPin(newPin)
        writePinSlot(newPin, vmk!!, failCount = 0, lockUntilMs = 0L)
    }

    // ---- recovery slot -------------------------------------------------------

    @Synchronized
    fun hasRecoverySlot(): Boolean = recoveryFile.isFile

    /** Stores (or replaces) the recovery slot for [words]. Unlocked only. */
    @Synchronized
    fun storeRecoverySlot(words: List<String>) {
        requireUnlocked()
        dir.mkdirs()
        writeAtomic(recoveryFile, RecoverySlot.wrap(vmk!!, words))
    }

    /** Raw recovery slot bytes (for the backup header), or null. */
    @Synchronized
    fun readRecoverySlotBytes(): ByteArray? =
        if (recoveryFile.isFile) recoveryFile.readBytes() else null

    /** VMK from the recovery phrase, or null if the phrase is wrong. */
    @Synchronized
    fun recoverVmk(words: List<String>): ByteArray? {
        val slot = readRecoverySlotBytes() ?: return null
        val candidate = RecoverySlot.unwrap(slot, words) ?: return null
        if (candidate.size != 32 || !indexDecryptsWith(candidate)) {
            Crypto.zeroize(candidate)
            return null
        }
        return candidate
    }

    /** Backup payload key, derived from the VMK. Unlocked only. */
    @Synchronized
    fun backupKey(): ByteArray {
        requireUnlocked()
        return Hkdf.derive(vmk!!, "aaral-backup-v1")
    }

    /**
     * Turns this (staging) directory into a restored vault: writes the
     * PIN slot for [newPin] and the recovery slot, then loads and
     * validates the index and that every referenced file is present.
     * Throws on any inconsistency, leaving the caller to discard the
     * staging directory; the live vault is never touched here.
     */
    @Synchronized
    fun adoptRestored(restoredVmk: ByteArray, newPin: CharArray,
                      recoverySlot: ByteArray) {
        require(restoredVmk.size == 32) { "bad VMK" }
        requireValidPin(newPin)
        check(indexFile.isFile) { "backup has no index" }
        dir.mkdirs(); filesDir.mkdirs(); thumbsDir.mkdirs()
        writePinSlot(newPin, restoredVmk, failCount = 0, lockUntilMs = 0L)
        writeAtomic(recoveryFile, recoverySlot)
        adoptVmk(restoredVmk.copyOf())
        try {
            loadIndexIntoMemory()
            for (e in entries) {
                check(File(filesDir, "${e.id}.bin").isFile) {
                    "backup is missing a file"
                }
                if (e.hasThumb) {
                    check(File(thumbsDir, "${e.id}.bin").isFile) {
                        "backup is missing a thumbnail"
                    }
                }
            }
        } catch (e: Exception) {
            lock()
            throw e
        }
    }

    // ---- entries -------------------------------------------------------------

    @Synchronized
    fun list(): List<VaultEntry> {
        requireUnlocked()
        return entries.sortedByDescending { it.addedAt }.map { it.toPublic() }
    }

    /** Case-insensitive name search over the decrypted in-memory index. */
    @Synchronized
    fun search(query: String): List<VaultEntry> {
        requireUnlocked()
        val q = query.trim()
        if (q.isEmpty()) return list()
        return entries
            .filter { it.name.contains(q, ignoreCase = true) }
            .sortedByDescending { it.addedAt }
            .map { it.toPublic() }
    }

    /**
     * Encrypts [input] into the vault. [thumbJpeg] is an optional plaintext
     * JPEG thumbnail produced by the caller; it is stored encrypted.
     */
    @Synchronized
    fun importFile(name: String, mime: String, input: InputStream,
                   thumbJpeg: ByteArray?, albumId: String? = null,
                   durationMs: Long = 0, pageCount: Int = 0,
                   originPath: String? = null,
                   originDoc: String? = null): VaultEntry {
        requireUnlocked()
        if (albumId != null) require(albums.any { it.id == albumId }) { "no such album" }
        filesDir.mkdirs(); thumbsDir.mkdirs()
        val id = Crypto.randomBytes(16).toHex()
        val dek = Crypto.randomBytes(32)
        try {
            val tmp = File(filesDir, "$id.bin.tmp")
            val size: Long
            FileOutputStream(tmp).use { out ->
                size = ChunkedCipher.encrypt(dek, input, out)
                out.fd.sync()
            }
            check(tmp.renameTo(File(filesDir, "$id.bin"))) { "rename failed" }
            var hasThumb = false
            if (thumbJpeg != null) {
                val enc = AesGcm.encrypt(thumbKey!!, thumbJpeg, thumbAad(id))
                writeAtomic(File(thumbsDir, "$id.bin"), enc)
                hasThumb = true
            }
            val wrappedDek = AesGcm.encrypt(dekWrapKey!!, dek, dekAad(id))
            val entry = Entry(id, name, mime, size, System.currentTimeMillis(),
                wrappedDek, hasThumb, albumId, durationMs, pageCount,
                originPath?.takeIf { it.isNotBlank() },
                originDoc?.takeIf { it.isNotBlank() })
            entries.add(entry)
            try {
                saveIndex()
            } catch (e: Exception) {
                entries.remove(entry)
                throw e
            }
            return entry.toPublic()
        } catch (e: Exception) {
            // Interrupted/failed import (stream died, storage full,
            // index save failed): remove every partial artefact so
            // the vault is exactly as before. The original file
            // outside the vault is never touched by a failed import.
            File(filesDir, "$id.bin.tmp").delete()
            File(filesDir, "$id.bin").delete()
            File(thumbsDir, "$id.bin").delete()
            File(thumbsDir, "$id.bin.tmp").delete()
            throw e
        } finally {
            Crypto.zeroize(dek)
        }
    }

    @Synchronized
    fun readThumbnail(id: String): ByteArray? {
        requireUnlocked()
        val entry = entries.firstOrNull { it.id == id } ?: return null
        if (!entry.hasThumb) return null
        val f = File(thumbsDir, "$id.bin")
        if (!f.isFile) return null
        return AesGcm.decrypt(thumbKey!!, f.readBytes(), thumbAad(id))
    }

    /** Decrypts a whole file into memory (viewer use). Capped for safety. */
    @Synchronized
    fun readFileBytes(id: String, maxBytes: Long = 128L * 1024 * 1024): ByteArray {
        requireUnlocked()
        val entry = entries.firstOrNull { it.id == id }
            ?: throw NoSuchElementException("no such entry")
        require(entry.size <= maxBytes) { "file too large to open in memory" }
        val out = ByteArrayOutputStream()
        writeDecrypted(id, out)
        return out.toByteArray()
    }

    /** Streams the decrypted file to [out] (export/share/PDF temp file). */
    @Synchronized
    fun writeDecrypted(id: String, out: OutputStream) {
        requireUnlocked()
        val entry = entries.firstOrNull { it.id == id }
            ?: throw NoSuchElementException("no such entry")
        val dek = AesGcm.decrypt(dekWrapKey!!, entry.wrappedDek, dekAad(id))
        try {
            FileInputStream(File(filesDir, "$id.bin")).use { input ->
                ChunkedCipher.decrypt(dek, input, out)
            }
        } finally {
            Crypto.zeroize(dek)
        }
    }

    /**
     * Decrypts entry [id] into a SHA-256 digest and compares it with
     * [expectedSha256] (the hash of the original file, taken while it was
     * being imported). The lock flow only offers to delete the gallery
     * original after this returns true, so a corrupt or partial encrypted
     * copy can never cause the original to be deleted.
     */
    @Synchronized
    fun verifyEntry(id: String, expectedSha256: ByteArray): Boolean {
        requireUnlocked()
        if (entries.none { it.id == id }) return false
        val digest = MessageDigest.getInstance("SHA-256")
        val sink = object : OutputStream() {
            override fun write(b: Int) = digest.update(b.toByte())
            override fun write(b: ByteArray, off: Int, len: Int) =
                digest.update(b, off, len)
        }
        return try {
            writeDecrypted(id, sink)
            MessageDigest.isEqual(digest.digest(), expectedSha256)
        } catch (e: Exception) {
            false
        }
    }

    @Synchronized
    fun rename(id: String, newName: String): Boolean {
        requireUnlocked()
        val trimmed = newName.trim()
        require(trimmed.isNotEmpty()) { "name must not be empty" }
        val entry = entries.firstOrNull { it.id == id } ?: return false
        val old = entry.name
        entry.name = trimmed
        try {
            saveIndex()
        } catch (e: Exception) {
            entry.name = old
            throw e
        }
        return true
    }

    @Synchronized
    fun moveToAlbum(id: String, albumId: String?): Boolean {
        requireUnlocked()
        if (albumId != null && albums.none { it.id == albumId }) return false
        val entry = entries.firstOrNull { it.id == id } ?: return false
        val old = entry.albumId
        entry.albumId = albumId
        try {
            saveIndex()
        } catch (e: Exception) {
            entry.albumId = old
            throw e
        }
        return true
    }

    @Synchronized
    fun delete(id: String) {
        requireUnlocked()
        val entry = entries.firstOrNull { it.id == id } ?: return
        entries.remove(entry)
        saveIndex()
        File(filesDir, "$id.bin").delete()
        File(thumbsDir, "$id.bin").delete()
    }

    // ---- albums --------------------------------------------------------------

    @Synchronized
    fun listAlbums(): List<VaultAlbum> {
        requireUnlocked()
        return albums
            .sortedBy { it.createdAt }
            .map { a ->
                VaultAlbum(a.id, a.name, a.createdAt,
                    entries.count { it.albumId == a.id })
            }
    }

    @Synchronized
    fun createAlbum(name: String): VaultAlbum {
        requireUnlocked()
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "album name must not be empty" }
        val album = Album(Crypto.randomBytes(16).toHex(), trimmed,
            System.currentTimeMillis())
        albums.add(album)
        try {
            saveIndex()
        } catch (e: Exception) {
            albums.remove(album)
            throw e
        }
        return VaultAlbum(album.id, album.name, album.createdAt, 0)
    }

    @Synchronized
    fun renameAlbum(id: String, newName: String): Boolean {
        requireUnlocked()
        val trimmed = newName.trim()
        require(trimmed.isNotEmpty()) { "album name must not be empty" }
        val album = albums.firstOrNull { it.id == id } ?: return false
        val old = album.name
        album.name = trimmed
        try {
            saveIndex()
        } catch (e: Exception) {
            album.name = old
            throw e
        }
        return true
    }

    /**
     * Deletes an album. With [deleteFiles] false (the safe default) its
     * files stay in the vault with no album; with true they are deleted too.
     */
    @Synchronized
    fun deleteAlbum(id: String, deleteFiles: Boolean): Boolean {
        requireUnlocked()
        val album = albums.firstOrNull { it.id == id } ?: return false
        val affected = entries.filter { it.albumId == id }
        albums.remove(album)
        if (deleteFiles) {
            entries.removeAll(affected)
        } else {
            affected.forEach { it.albumId = null }
        }
        try {
            saveIndex()
        } catch (e: Exception) {
            // Best-effort rollback of the in-memory state.
            albums.add(album)
            if (deleteFiles) entries.addAll(affected)
            else affected.forEach { it.albumId = id }
            throw e
        }
        if (deleteFiles) {
            affected.forEach { e ->
                File(filesDir, "${e.id}.bin").delete()
                File(thumbsDir, "${e.id}.bin").delete()
            }
        }
        return true
    }

    // ---- persistence ---------------------------------------------------------

    private fun dekAad(id: String) = "aaral-dek:$id".toByteArray(Charsets.UTF_8)
    private fun thumbAad(id: String) = "aaral-thumb:$id".toByteArray(Charsets.UTF_8)

    private fun writeAtomic(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        check(tmp.renameTo(target)) { "rename failed for ${target.name}" }
    }

    private fun writeMeta(meta: Meta) {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.write(META_MAGIC)
            out.writeByte(2)
            when (val k = meta.kdf) {
                is KdfParams.Pbkdf2 -> {
                    out.writeByte(KDF_PBKDF2)
                    out.writeInt(k.iterations)
                }
                is KdfParams.Argon2 -> {
                    out.writeByte(KDF_ARGON2ID)
                    out.writeInt(k.timeCost)
                    out.writeInt(k.memoryKiB)
                    out.writeInt(k.parallelism)
                }
            }
            out.writeInt(meta.salt.size); out.write(meta.salt)
            out.writeInt(meta.wrappedVmk.size); out.write(meta.wrappedVmk)
            out.writeInt(meta.failCount)
            out.writeLong(meta.lockUntilMs)
        }
        dir.mkdirs()
        writeAtomic(metaFile, baos.toByteArray())
    }

    private fun readMeta(): Meta {
        DataInputStream(ByteArrayInputStream(metaFile.readBytes())).use { input ->
            val magic = ByteArray(META_MAGIC.size)
            input.readFully(magic)
            require(magic.contentEquals(META_MAGIC)) { "bad meta magic" }
            val version = input.readByte().toInt()
            require(version == 1 || version == 2) { "unsupported meta version" }
            val kdf: KdfParams = if (version == 1) {
                // Pre-v0.4: PBKDF2 iterations only.
                KdfParams.Pbkdf2(input.readInt())
            } else when (input.readByte().toInt()) {
                KDF_PBKDF2 -> KdfParams.Pbkdf2(input.readInt())
                KDF_ARGON2ID -> KdfParams.Argon2(
                    input.readInt(), input.readInt(), input.readInt())
                else -> throw IllegalArgumentException("unknown KDF")
            }
            // Sanity bounds: a corrupt/hostile meta must not make the
            // app allocate gigabytes or spin forever on unlock.
            when (kdf) {
                is KdfParams.Pbkdf2 ->
                    require(kdf.iterations in 1..5_000_000) { "bad KDF params" }
                is KdfParams.Argon2 -> require(
                    kdf.timeCost in 1..10 &&
                    kdf.memoryKiB in 8..256 * 1024 &&
                    kdf.parallelism in 1..8) { "bad KDF params" }
            }
            val salt = ByteArray(input.readInt()).also { input.readFully(it) }
            val wrapped = ByteArray(input.readInt()).also { input.readFully(it) }
            val failCount = input.readInt()
            val lockUntil = input.readLong()
            return Meta(kdf, salt, wrapped, failCount, lockUntil)
        }
    }

    private fun saveIndex() {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.write(INDEX_MAGIC)
            out.writeByte(4)
            out.writeInt(albums.size)
            for (a in albums) {
                out.writeString(a.id)
                out.writeString(a.name)
                out.writeLong(a.createdAt)
            }
            out.writeInt(entries.size)
            for (e in entries) {
                out.writeString(e.id)
                out.writeString(e.name)
                out.writeString(e.mime)
                out.writeLong(e.size)
                out.writeLong(e.addedAt)
                out.writeInt(e.wrappedDek.size); out.write(e.wrappedDek)
                out.writeBoolean(e.hasThumb)
                out.writeString(e.albumId ?: "")
                out.writeLong(e.durationMs)
                out.writeInt(e.pageCount)
                out.writeString(e.originPath ?: "")
                out.writeString(e.originDoc ?: "")
            }
        }
        val enc = AesGcm.encrypt(indexKey!!, baos.toByteArray(), AAD_INDEX)
        writeAtomic(indexFile, enc)
    }

    private fun loadIndexIntoMemory() {
        if (!indexFile.isFile) {
            entries = mutableListOf()
            albums = mutableListOf()
            return
        }
        val plain = AesGcm.decrypt(indexKey!!, indexFile.readBytes(), AAD_INDEX)
        DataInputStream(ByteArrayInputStream(plain)).use { input ->
            val magic = ByteArray(INDEX_MAGIC.size)
            input.readFully(magic)
            require(magic.contentEquals(INDEX_MAGIC)) { "bad index magic" }
            val version = input.readByte().toInt()
            require(version in 1..4) { "unsupported index version" }
            val loadedAlbums = mutableListOf<Album>()
            if (version >= 2) {
                val albumCount = input.readInt()
                require(albumCount in 0..100_000) { "bad album count" }
                repeat(albumCount) {
                    loadedAlbums.add(Album(
                        input.readString(), input.readString(), input.readLong()))
                }
            }
            val count = input.readInt()
            require(count in 0..1_000_000) { "bad entry count" }
            val loadedEntries = MutableList(count) {
                val id = input.readString()
                val name = input.readString()
                val mime = input.readString()
                val size = input.readLong()
                val addedAt = input.readLong()
                val wrappedDek = ByteArray(input.readInt()).also { b -> input.readFully(b) }
                val hasThumb = input.readBoolean()
                // v1 entries have no album; they migrate to "no album".
                val albumId = if (version >= 2) {
                    input.readString().ifEmpty { null }
                } else null
                // v3 adds grid-badge metadata; older entries get 0.
                val durationMs = if (version >= 3) input.readLong() else 0L
                val pageCount = if (version >= 3) input.readInt() else 0
                // v4 adds the original location for unlock return.
                val originPath = if (version >= 4) {
                    input.readString().ifEmpty { null }
                } else null
                val originDoc = if (version >= 4) {
                    input.readString().ifEmpty { null }
                } else null
                Entry(id, name, mime, size, addedAt, wrappedDek, hasThumb,
                    albumId, durationMs, pageCount, originPath, originDoc)
            }
            albums = loadedAlbums
            entries = loadedEntries
        }
    }

    private fun DataOutputStream.writeString(s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        writeInt(b.size)
        write(b)
    }

    private fun DataInputStream.readString(): String {
        val len = readInt()
        require(len in 0..65536) { "bad string length" }
        val b = ByteArray(len)
        readFully(b)
        return String(b, Charsets.UTF_8)
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    companion object {
        private val META_MAGIC = "AARALMETA".toByteArray(Charsets.US_ASCII)
        private val INDEX_MAGIC = "AARALIDX".toByteArray(Charsets.US_ASCII)
        private val AAD_VMK_PIN = "aaral-vmk-pin-v1".toByteArray(Charsets.UTF_8)
        private val AAD_VMK_DEVICE = "aaral-vmk-device-v1".toByteArray(Charsets.UTF_8)
        private val AAD_VMK_BIO_DEVICE = "aaral-vmk-bio-device-v1".toByteArray(Charsets.UTF_8)
        private val AAD_INDEX = "aaral-index-v1".toByteArray(Charsets.UTF_8)
        private const val MAX_FREE_ATTEMPTS = 5
        private const val KDF_PBKDF2 = 1
        private const val KDF_ARGON2ID = 2
    }
}
