package app.aaral.vault.vault

import app.aaral.vault.crypto.ChunkedCipher
import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.Hkdf
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.crypto.RecoverySlot
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.SequenceInputStream
import java.util.Collections

class BackupException(message: String) : Exception(message)

/**
 * Encrypted backup file (.aaralbak) for the real vault.
 *
 * Format:
 *   header   magic "AARALBAK"(8) || version(1) || slotLen(4) || recovery slot
 *   payload  ChunkedCipher AES-256-GCM under HKDF(VMK, "aaral-backup-v1")
 *            of a simple container:
 *              ( nameLen(2) || name || size(8) || bytes )* || nameLen 0
 *            with names index.bin, files/<id>.bin, thumbs/<id>.bin —
 *            i.e. the vault's already-encrypted files, encrypted again.
 *
 * Opening a backup requires the 24-word recovery phrase: it unwraps the
 * VMK from the header's recovery slot, and the VMK derives the payload
 * key. Export needs no phrase entry because the unlocked vault already
 * holds the VMK. The decoy vault is never included.
 *
 * Both directions stream, so large vaults never sit in memory. Restore
 * extracts into a staging directory and validates there (see
 * VaultManager.restoreBackup) before anything live is replaced.
 */
object VaultBackup {
    private val MAGIC = "AARALBAK".toByteArray(Charsets.US_ASCII)
    private const val VERSION = 1
    private val NAME_PATTERN =
        Regex("^(index\\.bin|files/[0-9a-f]{32}\\.bin|thumbs/[0-9a-f]{32}\\.bin)$")
    private const val MAX_ENTRIES = 1_000_000
    private const val MAX_ENTRY_BYTES = 512L * 1024 * 1024 * 1024

    fun export(vault: VaultCore, out: OutputStream) {
        check(vault.isUnlocked) { "vault is locked" }
        val slot = vault.readRecoverySlotBytes()
            ?: throw BackupException("recovery key is not set up")
        val dir = vault.vaultDir
        val names = mutableListOf<String>()
        if (File(dir, "index.bin").isFile) names.add("index.bin")
        for (sub in listOf("files", "thumbs")) {
            File(dir, sub).listFiles()
                ?.filter { it.isFile && it.name.endsWith(".bin") }
                ?.sortedBy { it.name }
                ?.forEach { names.add("$sub/${it.name}") }
        }
        val header = DataOutputStream(out)
        header.write(MAGIC)
        header.writeByte(VERSION)
        header.writeInt(slot.size)
        header.write(slot)
        header.flush()

        val streams = mutableListOf<InputStream>()
        for (name in names) {
            val file = File(dir, name)
            val nameBytes = name.toByteArray(Charsets.UTF_8)
            val meta = java.io.ByteArrayOutputStream()
            DataOutputStream(meta).use { m ->
                m.writeShort(nameBytes.size)
                m.write(nameBytes)
                m.writeLong(file.length())
            }
            streams.add(meta.toByteArray().inputStream())
            streams.add(FileInputStream(file))
        }
        val end = java.io.ByteArrayOutputStream()
        DataOutputStream(end).use { it.writeShort(0) }
        streams.add(end.toByteArray().inputStream())

        val key = vault.backupKey()
        try {
            SequenceInputStream(Collections.enumeration(streams)).use { input ->
                ChunkedCipher.encrypt(key, input, out)
            }
        } finally {
            Crypto.zeroize(key)
            streams.forEach { try { it.close() } catch (e: Exception) {} }
        }
        out.flush()
    }

    /**
     * Parses [input], unwraps the VMK with [words] and extracts the
     * container into [stagingDir]. Returns (vmk, recoverySlotBytes).
     * Throws BackupException("wrong phrase") if the phrase does not open
     * the slot, and BackupException on any corruption. Nothing outside
     * [stagingDir] is touched.
     */
    fun extractToStaging(input: InputStream, words: List<String>,
                         stagingDir: File): Pair<ByteArray, ByteArray> {
        if (!RecoveryPhrase.isValid(words)) {
            throw BackupException("wrong phrase")
        }
        val data = DataInputStream(input.buffered())
        val magic = ByteArray(MAGIC.size)
        try {
            data.readFully(magic)
        } catch (e: Exception) {
            throw BackupException("not an Aaral backup")
        }
        if (!magic.contentEquals(MAGIC)) {
            throw BackupException("not an Aaral backup")
        }
        val version = try { data.readByte().toInt() } catch (e: Exception) {
            throw BackupException("not an Aaral backup")
        }
        if (version != VERSION) throw BackupException("unsupported backup version")
        val slotLen = try { data.readInt() } catch (e: Exception) {
            throw BackupException("corrupt backup")
        }
        if (slotLen !in 1..4096) throw BackupException("corrupt backup")
        val slot = ByteArray(slotLen)
        try {
            data.readFully(slot)
        } catch (e: Exception) {
            throw BackupException("corrupt backup")
        }
        val vmk = RecoverySlot.unwrap(slot, words)
            ?: throw BackupException("wrong phrase")
        val key = Hkdf.derive(vmk, "aaral-backup-v1")
        try {
            stagingDir.deleteRecursively()
            stagingDir.mkdirs()
            val parser = ContainerParser(stagingDir)
            ChunkedCipher.decrypt(key, data, parser)
            parser.finish()
        } catch (e: BackupException) {
            Crypto.zeroize(vmk)
            throw e
        } catch (e: Exception) {
            Crypto.zeroize(vmk)
            throw BackupException("corrupt backup")
        } finally {
            Crypto.zeroize(key)
        }
        return vmk to slot
    }

    /**
     * Streaming container parser: an OutputStream fed by the decryptor
     * that writes each entry to disk as its bytes arrive.
     */
    private class ContainerParser(private val root: File) : OutputStream() {
        private var headerBuf = ByteArray(0)
        private var headerNeeded = 2
        private var entryName: String? = null
        private var entryRemaining = -1L
        private var entryOut: FileOutputStream? = null
        private var entries = 0
        private var done = false

        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

        override fun write(b: ByteArray, off: Int, len: Int) {
            var pos = off
            val end = off + len
            while (pos < end) {
                if (done) throw BackupException("trailing data in backup")
                val current = entryOut
                if (current != null) {
                    val take = minOf(entryRemaining, (end - pos).toLong()).toInt()
                    current.write(b, pos, take)
                    pos += take
                    entryRemaining -= take
                    if (entryRemaining == 0L) {
                        current.fd.sync()
                        current.close()
                        entryOut = null
                        entryName = null
                        headerBuf = ByteArray(0)
                        headerNeeded = 2
                    }
                } else {
                    val take = minOf(headerNeeded - headerBuf.size, end - pos)
                    headerBuf += b.copyOfRange(pos, pos + take)
                    pos += take
                    if (headerBuf.size == headerNeeded) onHeaderComplete()
                }
            }
        }

        private fun onHeaderComplete() {
            if (headerNeeded == 2) {
                val nameLen = ((headerBuf[0].toInt() and 0xFF) shl 8) or
                    (headerBuf[1].toInt() and 0xFF)
                if (nameLen == 0) {
                    done = true
                    return
                }
                if (nameLen > 128) throw BackupException("corrupt backup")
                headerNeeded = 2 + nameLen + 8
                return
            }
            val nameLen = ((headerBuf[0].toInt() and 0xFF) shl 8) or
                (headerBuf[1].toInt() and 0xFF)
            val name = String(headerBuf, 2, nameLen, Charsets.UTF_8)
            if (!NAME_PATTERN.matches(name)) {
                throw BackupException("corrupt backup")
            }
            var size = 0L
            for (i in 0 until 8) {
                size = (size shl 8) or (headerBuf[2 + nameLen + i].toLong() and 0xFF)
            }
            if (size < 0 || size > MAX_ENTRY_BYTES) {
                throw BackupException("corrupt backup")
            }
            if (++entries > MAX_ENTRIES) throw BackupException("corrupt backup")
            val target = File(root, name)
            target.parentFile?.mkdirs()
            entryName = name
            entryRemaining = size
            entryOut = FileOutputStream(target)
            if (size == 0L) {
                entryOut?.close()
                entryOut = null
                entryName = null
                headerBuf = ByteArray(0)
                headerNeeded = 2
            }
        }

        fun finish() {
            entryOut?.close()
            entryOut = null
            if (!done) throw BackupException("truncated backup")
            if (!File(root, "index.bin").isFile) {
                throw BackupException("backup has no index")
            }
        }
    }
}
