package app.aaral.vault.vault

import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import app.aaral.vault.crypto.Kdf
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

sealed class ManagerUnlock {
    data class Success(val decoy: Boolean) : ManagerUnlock()

    /**
     * The attempt was checked and failed. [failCount] is the number
     * of consecutive failures including this one (drives the
     * intruder-selfie threshold).
     */
    data class WrongPin(val failCount: Int = 0) : ManagerUnlock()

    /**
     * Refused until [untilEpochMs]. [failCount] is the consecutive
     * failure count when this attempt was checked and triggered the
     * lockout, or 0 when the attempt was refused by a pre-existing
     * lockout without the PIN being checked at all.
     */
    data class LockedOut(val untilEpochMs: Long,
                         val failCount: Int = 0) : ManagerUnlock()
}

/**
 * Owns the real vault and the optional decoy vault (separate directory,
 * separate VMK/index/files) and decides which one a PIN opens.
 *
 * PIN routing uses VaultCore.checkPin (side-effect free), so entering
 * the decoy PIN never counts as a failed real attempt and vice versa.
 * Failed attempts are counted once, here, in a shared counter that
 * covers wrong PINs and wrong recovery phrases alike — an attacker
 * cannot tell from lockout behaviour whether a decoy exists.
 *
 * The decoy directory name is deliberately unremarkable. Nothing in the
 * decoy session may reveal the real vault: the UI hides recovery,
 * decoy setup, backup and fingerprint settings there, and fingerprint
 * unlock only ever opens the real vault.
 */
class VaultManager(
    private val rootDir: File,
    private val deviceCipher: DeviceCipher,
    private val kdfIterations: Int = Kdf.DEFAULT_ITERATIONS
) {
    val real = VaultCore(File(rootDir, "vault"), deviceCipher, kdfIterations)
    val decoy = VaultCore(File(rootDir, "vault_b"), deviceCipher, kdfIterations)

    var active: VaultCore? = null
        private set
    var activeIsDecoy: Boolean = false
        private set

    /** The vault UI operations should act on (real when locked). */
    val current: VaultCore get() = active ?: real

    private val attemptsFile get() = File(rootDir, "attempts.bin")

    // ---- shared lockout ------------------------------------------------------

    private class Attempts(var failCount: Int, var lockUntilMs: Long)

    private fun readAttempts(): Attempts {
        if (!attemptsFile.isFile) return Attempts(0, 0)
        return try {
            DataInputStream(FileInputStream(attemptsFile)).use {
                Attempts(it.readInt(), it.readLong())
            }
        } catch (e: Exception) {
            Attempts(0, 0)
        }
    }

    private fun writeAttempts(a: Attempts) {
        rootDir.mkdirs()
        val tmp = File(rootDir, "attempts.bin.tmp")
        FileOutputStream(tmp).use { out ->
            val data = DataOutputStream(out)
            data.writeInt(a.failCount)
            data.writeLong(a.lockUntilMs)
            data.flush()
            out.fd.sync()
        }
        tmp.renameTo(attemptsFile)
    }

    /** Epoch ms until which unlock attempts are refused, or 0. */
    @Synchronized
    fun lockedUntil(): Long {
        val until = readAttempts().lockUntilMs
        return if (until > System.currentTimeMillis()) until else 0L
    }

    /**
     * Records a failed PIN/phrase attempt; returns
     * (lockout end epoch ms or 0, consecutive failure count).
     */
    @Synchronized
    fun registerFailure(): Pair<Long, Int> {
        val a = readAttempts()
        val now = System.currentTimeMillis()
        a.failCount += 1
        if (a.failCount >= MAX_FREE_ATTEMPTS) {
            val over = a.failCount - MAX_FREE_ATTEMPTS
            val delaySec = minOf(30L shl minOf(over, 5), 900L)
            a.lockUntilMs = now + delaySec * 1000
        }
        writeAttempts(a)
        return (if (a.lockUntilMs > now) a.lockUntilMs else 0L) to a.failCount
    }

    /** Consecutive failed unlock attempts since the last success. */
    @Synchronized
    fun consecutiveFailures(): Int = readAttempts().failCount

    @Synchronized
    fun resetAttempts() = writeAttempts(Attempts(0, 0))

    // ---- unlock / lock ---------------------------------------------------------

    @Synchronized
    fun unlock(pin: CharArray): ManagerUnlock {
        val until = lockedUntil()
        if (until > 0) return ManagerUnlock.LockedOut(until)
        if (real.exists() && real.checkPin(pin)) {
            real.clearMetaLockout()
            check(real.unlock(pin) is UnlockResult.Success) { "unlock failed" }
            active = real
            activeIsDecoy = false
            resetAttempts()
            return ManagerUnlock.Success(decoy = false)
        }
        if (decoy.exists() && decoy.checkPin(pin)) {
            decoy.clearMetaLockout()
            check(decoy.unlock(pin) is UnlockResult.Success) { "unlock failed" }
            active = decoy
            activeIsDecoy = true
            resetAttempts()
            return ManagerUnlock.Success(decoy = true)
        }
        val (lockUntil, failCount) = registerFailure()
        return if (lockUntil > 0) ManagerUnlock.LockedOut(lockUntil, failCount)
        else ManagerUnlock.WrongPin(failCount)
    }

    /** Fingerprint unlock: real vault only, never the decoy. */
    @Synchronized
    fun unlockRealWithVmk(vmk: ByteArray): Boolean {
        if (!real.unlockWithVmk(vmk)) return false
        active = real
        activeIsDecoy = false
        resetAttempts()
        return true
    }

    /**
     * Forgot-PIN recovery: opens the real vault with the recovery
     * phrase. The caller must immediately force a new PIN
     * (resetPinAfterRecovery). Wrong phrases count toward lockout.
     */
    @Synchronized
    fun recoverWithPhrase(words: List<String>): ManagerUnlock {
        val until = lockedUntil()
        if (until > 0) return ManagerUnlock.LockedOut(until)
        val vmk = if (real.exists()) real.recoverVmk(words) else null
        if (vmk != null) {
            val ok = real.unlockWithVmk(vmk)
            Crypto.zeroize(vmk)
            if (ok) {
                active = real
                activeIsDecoy = false
                resetAttempts()
                return ManagerUnlock.Success(decoy = false)
            }
        }
        val (lockUntil, failCount) = registerFailure()
        return if (lockUntil > 0) ManagerUnlock.LockedOut(lockUntil, failCount)
        else ManagerUnlock.WrongPin(failCount)
    }

    /** Sets the new PIN after recovery. False if it equals the decoy PIN. */
    @Synchronized
    fun resetPinAfterRecovery(newPin: CharArray): Boolean {
        check(active === real && real.isUnlocked) { "real vault not unlocked" }
        if (decoy.exists() && decoy.checkPin(newPin)) return false
        real.resetPin(newPin)
        return true
    }

    @Synchronized
    fun lock() {
        real.lock()
        decoy.lock()
        active = null
        activeIsDecoy = false
    }

    // ---- decoy setup -----------------------------------------------------------

    val decoyConfigured: Boolean get() = decoy.exists()

    /**
     * Creates the decoy vault. Must be called from the unlocked real
     * vault; [realPin] is re-verified and [decoyPin] must differ from
     * the real PIN. Returns a status string for the UI.
     */
    @Synchronized
    fun setupDecoy(realPin: CharArray, decoyPin: CharArray): String {
        check(active === real && real.isUnlocked) { "real vault not unlocked" }
        if (!real.checkPin(realPin)) return "wrong"
        if (decoy.exists()) return "exists"
        if (realPin.contentEquals(decoyPin) || real.checkPin(decoyPin)) {
            return "same"
        }
        decoy.createVault(decoyPin)
        decoy.lock()
        return "ok"
    }

    /** Deletes the decoy vault entirely. Real PIN re-verified. */
    @Synchronized
    fun removeDecoy(realPin: CharArray): String {
        check(active === real && real.isUnlocked) { "real vault not unlocked" }
        if (!real.checkPin(realPin)) return "wrong"
        decoy.lock()
        File(rootDir, "vault_b").deleteRecursively()
        return "ok"
    }

    /**
     * Changes the active vault's PIN, refusing a new PIN that would
     * open the other vault (which would make routing ambiguous).
     * Returns ok | wrong | same.
     */
    @Synchronized
    fun changeActivePin(oldPin: CharArray, newPin: CharArray): String {
        val vault = active ?: return "wrong"
        val other = if (activeIsDecoy) real else decoy
        if (other.exists() && other.checkPin(newPin)) return "same"
        return if (vault.changePin(oldPin, newPin)) "ok" else "wrong"
    }

    // ---- backup ------------------------------------------------------------------

    /** Exports the real vault. Must be unlocked as real, recovery set up. */
    @Synchronized
    fun exportBackup(out: OutputStream) {
        check(active === real && real.isUnlocked) { "real vault not unlocked" }
        VaultBackup.export(real, out)
    }

    /**
     * Restores a backup as the real vault, atomically: extraction and
     * validation happen in a staging directory, and the live vault is
     * swapped only after everything checks out. Any failure (wrong
     * phrase, corrupt/truncated backup, missing files) leaves the
     * existing vault — and the decoy — untouched.
     *
     * On success the restored vault is unlocked as the active (real)
     * vault with [newPin] as its PIN. Returns a status string:
     * ok | wrongPhrase | corrupt | samePin (new PIN equals decoy PIN).
     */
    @Synchronized
    fun restoreBackup(input: InputStream, words: List<String>,
                      newPin: CharArray): String {
        if (decoy.exists() && decoy.checkPin(newPin)) return "samePin"
        val stagingDir = File(rootDir, "restore_staging")
        val (vmk, slot) = try {
            VaultBackup.extractToStaging(input, words, stagingDir)
        } catch (e: BackupException) {
            stagingDir.deleteRecursively()
            return if (e.message == "wrong phrase") "wrongPhrase" else "corrupt"
        }
        try {
            val staging = VaultCore(stagingDir, deviceCipher, kdfIterations)
            staging.adoptRestored(vmk, newPin, slot)
            staging.lock()
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            return "corrupt"
        } finally {
            Crypto.zeroize(vmk)
        }
        // Swap staging into place; roll back if the rename fails.
        lock()
        val realDir = File(rootDir, "vault")
        val oldDir = File(rootDir, "vault_old")
        oldDir.deleteRecursively()
        val hadReal = realDir.exists()
        if (hadReal && !realDir.renameTo(oldDir)) {
            stagingDir.deleteRecursively()
            return "corrupt"
        }
        if (!stagingDir.renameTo(realDir)) {
            if (hadReal) oldDir.renameTo(realDir)
            stagingDir.deleteRecursively()
            return "corrupt"
        }
        oldDir.deleteRecursively()
        check(real.unlock(newPin) is UnlockResult.Success) { "restore unlock failed" }
        active = real
        activeIsDecoy = false
        resetAttempts()
        return "ok"
    }

    companion object {
        private const val MAX_FREE_ATTEMPTS = 5
    }
}
