package app.aaral.vault.telegram

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import app.aaral.vault.crypto.AndroidKeystoreDeviceCipher
import java.io.File
import java.io.RandomAccessFile
import java.security.SecureRandom
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

/**
 * Optional Telegram backup: the same encrypted .aaralbak file that
 * Drive sync uploads, sent instead (or as well) to a private
 * "Aaral Backup" channel in the user's own Telegram account, via
 * TDLib — the same approach TeleVault uses.
 *
 * Honest limits, also stated in the UI/guide: the backup is
 * encrypted, so Telegram cannot read it and it opens only with the
 * 24-word recovery key; but if the Telegram account is lost or
 * banned, this copy of the backup is gone with it.
 *
 * Credentials: each user enters their own api_id/api_hash from
 * my.telegram.org (nothing is embedded in the app). They are stored
 * encrypted with an Android Keystore key, like the TDLib database
 * encryption key; the TDLib session itself lives in app-private
 * storage with its database encrypted.
 *
 * All blocking calls run on the caller's background thread.
 */
class TelegramBackup(
    private val context: Context,
    private val prefs: SharedPreferences
) {

    /** Auth stage reported to the UI. */
    @Volatile var stage: String = STAGE_CLOSED
        private set
    @Volatile var lastError: String? = null
        private set

    /**
     * Which Telegram account is connected (v0.6.1): display name,
     * username (no "@"), phone ("+880...") and the app-private
     * cache file holding the profile photo, when the account has
     * one. Persisted encrypted (like the credentials) so Settings
     * can show it instantly and offline; refreshed from TDLib
     * GetMe whenever the session is ready; wiped on disconnect
     * and when TDLib reports the session needs login again.
     */
    data class AccountProfile(
        val name: String?,
        val username: String?,
        val phone: String?,
        val photoPath: String?
    )

    @Volatile var profile: AccountProfile? = null
        private set

    /** Back-compat accessor for the connected account's name. */
    val accountName: String? get() = profile?.name

    /**
     * Where the current login code was actually sent (v0.6.4),
     * from TDLib's AuthorizationStateWaitCode.codeInfo — previously
     * discarded, so the UI could only say "the code Telegram sent
     * you" and the user had no idea whether to look in the Telegram
     * app, SMS or a call, and no Resend button existed at all.
     * [type]/[nextType] are stable ids the UI turns into English:
     * telegramMessage | sms | call | flashCall | missedCall |
     * fragment | firebase | smsWord | smsPhrase | unknown.
     * [timeoutSec] is TDLib's wait before a resend is allowed,
     * counted from [receivedAtMs].
     */
    data class CodeInfo(
        val phone: String?,
        val type: String,
        val nextType: String?,
        val timeoutSec: Int,
        val receivedAtMs: Long,
        val length: Int,
        val extra: String?
    ) {
        fun remainingSec(nowMs: Long = System.currentTimeMillis()): Int =
            TelegramBackupLogic.resendRemainingSec(
                timeoutSec, nowMs - receivedAtMs)
    }

    @Volatile var codeInfo: CodeInfo? = null
        private set

    /** 2FA step details (v0.6.4): hint + recovery-email pattern. */
    @Volatile var passwordHint: String? = null
        private set
    @Volatile var passwordRecoveryPattern: String? = null
        private set

    private val profileLock = Any()

    private var client: Client? = null
    private var apiId: Int = 0
    private var apiHash: String = ""

    // Pending message sends, keyed by the temporary message id.
    private val pendingSends =
        ConcurrentHashMap<Long, CompletableFuture<TdApi.Message>>()
    // Sends that succeeded before SendMessage returned its temp id.
    private val earlySent = ConcurrentHashMap<Long, TdApi.Message>()
    private val earlyFailed = ConcurrentHashMap<Long, TdApi.Error>()

    private val cipher = AndroidKeystoreDeviceCipher("aaral_telegram_key_v1")

    init {
        profile = loadPersistedProfile()
    }

    // ---- connected-account profile ------------------------------------------

    /** App-private cache file for the profile photo (never shared). */
    private fun profilePhotoFile(): File =
        File(context.cacheDir, "telegram-profile/profile.jpg")

    private fun loadPersistedProfile(): AccountProfile? {
        val enc = prefs.getString(PREF_PROFILE_ENC, null) ?: return null
        return try {
            val lines = decrypt(enc).split("\n")
            fun part(i: Int) = lines.getOrNull(i)?.ifEmpty { null }
            val photo = profilePhotoFile()
            AccountProfile(
                name = part(0),
                username = part(1),
                phone = part(2),
                photoPath = if (photo.isFile && photo.length() > 0)
                    photo.absolutePath else null)
        } catch (e: Exception) {
            null
        }
    }

    private fun saveProfile(p: AccountProfile) {
        profile = p
        val blob = listOf(p.name, p.username, p.phone)
            .joinToString("\n") {
                (it ?: "").replace("\n", " ").trim()
            }
        prefs.edit().putString(PREF_PROFILE_ENC, encrypt(blob)).apply()
    }

    /** Forgets the connected account, including the cached photo. */
    private fun clearProfile() {
        synchronized(profileLock) {
            profile = null
            prefs.edit().remove(PREF_PROFILE_ENC).apply()
            File(context.cacheDir, "telegram-profile")
                .deleteRecursively()
        }
    }

    /**
     * Refreshes [profile] from TDLib GetMe and downloads the small
     * profile photo into the app-private cache. Blocking; call on a
     * background thread. Returns the current profile (unchanged
     * when the session is not ready or GetMe fails — identity is
     * display-only and must never break backup).
     */
    fun refreshProfile(): AccountProfile? {
        if (stage != STAGE_READY) return profile
        synchronized(profileLock) {
            return try {
                val me = send(TdApi.GetMe())
                val photoPath = downloadProfilePhoto(me)
                val fresh = AccountProfile(
                    name = TelegramBackupLogic.displayName(
                        me.firstName, me.lastName),
                    username = TelegramBackupLogic.normalizeUsername(
                        me.usernames?.activeUsernames),
                    phone = TelegramBackupLogic.formatPhone(
                        me.phoneNumber),
                    photoPath = photoPath)
                // Disconnected while GetMe was in flight: do not
                // resurrect the identity disconnect just wiped.
                if (stage != STAGE_READY) return profile
                saveProfile(fresh)
                fresh
            } catch (e: Exception) {
                profile
            }
        }
    }

    /**
     * Downloads the account's small profile photo (big as fallback)
     * into the app-private cache and returns its path. Null when
     * the account has no photo (any stale cache is removed then);
     * a failed download keeps a previously cached photo.
     */
    private fun downloadProfilePhoto(me: TdApi.User): String? {
        val photo = me.profilePhoto?.small ?: me.profilePhoto?.big
        val dest = profilePhotoFile()
        if (photo == null) {
            dest.parentFile?.deleteRecursively()
            return null
        }
        return try {
            val file = if (photo.local?.isDownloadingCompleted == true &&
                !photo.local?.path.isNullOrEmpty()) photo
            else send(TdApi.DownloadFile(photo.id, 1, 0, 0, true),
                timeoutMs = 60_000)
            val srcPath = file.local?.path
            if (srcPath.isNullOrEmpty() ||
                file.local?.isDownloadingCompleted != true) {
                return if (dest.isFile) dest.absolutePath else null
            }
            val src = File(srcPath)
            if (!src.isFile || src.length() !in 1..2_000_000L) {
                return if (dest.isFile) dest.absolutePath else null
            }
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parentFile, "profile.tmp")
            src.inputStream().use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest.absolutePath
        } catch (e: Exception) {
            if (dest.isFile && dest.length() > 0) dest.absolutePath
            else null
        }
    }

    // ---- credentials / session storage ------------------------------------

    fun hasCredentials(): Boolean =
        prefs.getString(PREF_API_ID_ENC, null) != null

    fun saveCredentials(apiIdText: String, apiHashText: String): Boolean {
        if (!TelegramBackupLogic.validCredentials(apiIdText, apiHashText)) {
            return false
        }
        prefs.edit()
            .putString(PREF_API_ID_ENC, encrypt(apiIdText.trim()))
            .putString(PREF_API_HASH_ENC, encrypt(apiHashText.trim()))
            .apply()
        return true
    }

    private fun loadCredentials(): Boolean {
        val idEnc = prefs.getString(PREF_API_ID_ENC, null) ?: return false
        val hashEnc = prefs.getString(PREF_API_HASH_ENC, null) ?: return false
        return try {
            apiId = decrypt(idEnc).toInt()
            apiHash = decrypt(hashEnc)
            apiId > 0 && apiHash.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    private fun encrypt(text: String): String = Base64.encodeToString(
        cipher.encrypt(text.toByteArray(Charsets.UTF_8), AAD),
        Base64.NO_WRAP)

    private fun decrypt(blob: String): String = String(
        cipher.decrypt(Base64.decode(blob, Base64.NO_WRAP), AAD),
        Charsets.UTF_8)

    /** Random TDLib database key, Keystore-wrapped at rest. */
    private fun databaseKey(): ByteArray {
        prefs.getString(PREF_DB_KEY_ENC, null)?.let { enc ->
            try {
                return Base64.decode(decrypt(enc), Base64.NO_WRAP)
            } catch (e: Exception) {
                // fall through and mint a fresh key (old session lost)
            }
        }
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(
            PREF_DB_KEY_ENC,
            encrypt(Base64.encodeToString(key, Base64.NO_WRAP))).apply()
        return key
    }

    val isConnected: Boolean
        get() = prefs.getBoolean(PREF_CONNECTED, false)

    fun lastBackupMs(): Long = prefs.getLong(PREF_LAST_BACKUP, 0L)

    // ---- client lifecycle ---------------------------------------------------

    /**
     * Starts TDLib if needed and waits until the auth stage settles
     * (ready, or waiting for phone/code/password). Returns the stage.
     * Safe to call repeatedly; an existing session is reused.
     */
    /**
     * Non-blocking start for status checks (v0.6.3): creates the
     * TDLib client if needed and returns the current stage at once
     * (often "starting"). The UI polls; it must never queue behind
     * a long wait, or tapping Continue login appears to do nothing.
     */
    @Synchronized
    fun startAsync(): String {
        if (!hasCredentials()) return STAGE_NOT_CONFIGURED
        if (client == null && stage != STAGE_ERROR) createClient()
        return stage
    }

    private fun createClient() {
        if (!loadCredentials()) {
            stage = STAGE_NOT_CONFIGURED
            return
        }
        lastError = null
        stage = STAGE_STARTING
        try {
            Client.setLogMessageHandler(2) { _, _ -> }
            client = Client.create(
                { obj -> if (obj is TdApi.Update) onUpdate(obj) },
                { e -> lastError = e.message },
                null)
            sendAsync(TdApi.SetLogVerbosityLevel(2))
        } catch (e: UnsatisfiedLinkError) {
            lastError = "Telegram library is missing in this build."
            stage = STAGE_ERROR
        } catch (e: Throwable) {
            lastError = e.message
            stage = STAGE_ERROR
        }
    }

    @Synchronized
    fun ensureStarted(timeoutMs: Long = 30_000): String {
        if (!hasCredentials()) return STAGE_NOT_CONFIGURED
        if (client != null && stage == STAGE_ERROR) {
            // A previous start failed (e.g. rejected api_id/api_hash).
            // Close that client so fixing the credentials and tapping
            // Connect again really retries instead of reporting the
            // same stale error forever.
            try { sendAsync(TdApi.Close()) } catch (e: Exception) { }
            val deadline = System.currentTimeMillis() + 5_000
            while (stage != STAGE_CLOSED &&
                System.currentTimeMillis() < deadline) {
                Thread.sleep(100)
            }
            if (stage != STAGE_CLOSED) return stage
            client = null
        }
        if (client == null) {
            createClient()
            if (stage == STAGE_ERROR || stage == STAGE_NOT_CONFIGURED) {
                return stage
            }
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            when (stage) {
                STAGE_READY, STAGE_WAIT_PHONE, STAGE_WAIT_CODE,
                STAGE_WAIT_PASSWORD, STAGE_ERROR, STAGE_CLOSED ->
                    return stage
            }
            Thread.sleep(100)
        }
        // Still starting after the wait: report a clear error so
        // the UI stops saying "Checking..." forever. The stage
        // itself stays "starting", so a later retry can still
        // succeed once TDLib settles.
        if (stage == STAGE_STARTING) {
            lastError = "Telegram did not respond in time. " +
                "Check your internet connection and try again."
            return STAGE_ERROR
        }
        return stage
    }

    private fun onUpdate(update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> {
                when (update.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters ->
                        sendParameters()
                    is TdApi.AuthorizationStateWaitPhoneNumber -> {
                        stage = STAGE_WAIT_PHONE
                        codeInfo = null
                        passwordHint = null
                        passwordRecoveryPattern = null
                        // Not logged in (never finished, or the
                        // session was revoked): Settings must not
                        // keep claiming "connected", and a stale
                        // account identity must not linger.
                        prefs.edit()
                            .putBoolean(PREF_CONNECTED, false).apply()
                        clearProfile()
                    }
                    is TdApi.AuthorizationStateWaitCode -> {
                        // Keep codeInfo (v0.6.4): it says where the
                        // code went, what the next delivery method
                        // is, and how long before a resend is
                        // allowed. A resend arrives as a fresh
                        // WaitCode update with new codeInfo.
                        val state = update.authorizationState as
                            TdApi.AuthorizationStateWaitCode
                        codeInfo = state.codeInfo?.let { info ->
                            CodeInfo(
                                phone = TelegramBackupLogic
                                    .formatPhone(info.phoneNumber),
                                type = codeTypeId(info.type),
                                nextType = info.nextType
                                    ?.let { codeTypeId(it) },
                                timeoutSec = info.timeout
                                    .coerceAtLeast(0),
                                receivedAtMs =
                                    System.currentTimeMillis(),
                                length = codeLength(info.type),
                                extra = codeExtra(info.type))
                        }
                        passwordHint = null
                        passwordRecoveryPattern = null
                        stage = STAGE_WAIT_CODE
                        prefs.edit()
                            .putBoolean(PREF_CONNECTED, false).apply()
                    }
                    is TdApi.AuthorizationStateWaitPassword -> {
                        val state = update.authorizationState as
                            TdApi.AuthorizationStateWaitPassword
                        passwordHint = state.passwordHint
                            ?.trim()?.ifEmpty { null }
                        passwordRecoveryPattern =
                            if (state.hasRecoveryEmailAddress)
                                state.recoveryEmailAddressPattern
                                    ?.trim()?.ifEmpty { null }
                            else null
                        codeInfo = null
                        stage = STAGE_WAIT_PASSWORD
                        prefs.edit()
                            .putBoolean(PREF_CONNECTED, false).apply()
                    }
                    is TdApi.AuthorizationStateReady -> {
                        codeInfo = null
                        passwordHint = null
                        passwordRecoveryPattern = null
                        stage = STAGE_READY
                        prefs.edit().putBoolean(PREF_CONNECTED, true).apply()
                        Thread {
                            // Identity is display-only; failure here
                            // never affects backup.
                            refreshProfile()
                        }.start()
                    }
                    is TdApi.AuthorizationStateLoggingOut,
                    is TdApi.AuthorizationStateClosing ->
                        stage = STAGE_STARTING
                    is TdApi.AuthorizationStateClosed -> {
                        stage = STAGE_CLOSED
                        client = null
                    }
                    else -> stage = STAGE_STARTING
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                val future = pendingSends.remove(update.oldMessageId)
                if (future != null) future.complete(update.message)
                else earlySent[update.oldMessageId] = update.message
            }
            is TdApi.UpdateMessageSendFailed -> {
                val future = pendingSends.remove(update.oldMessageId)
                if (future != null) {
                    future.completeExceptionally(
                        TdException(update.error.code,
                            update.error.message ?: "send failed"))
                } else {
                    earlyFailed[update.oldMessageId] = update.error
                }
            }
            else -> Unit
        }
    }

    private fun sendParameters() {
        val dbDir = File(context.filesDir, "telegram/tdlib")
            .apply { mkdirs() }
        val filesDir = File(context.filesDir, "telegram/tdlib-files")
            .apply { mkdirs() }
        // NEVER block here (v0.6.3 root-cause fix): this runs on
        // TDLib's update thread, and TDLib delivers the result of
        // SetTdlibParameters on that same thread. The old blocking
        // send() therefore deadlocked until its 120 s timeout, the
        // auth stage stayed "starting", Settings said "Checking
        // Telegram connection..." forever, and Continue login
        // queued behind it doing nothing visible.
        try {
            val c = client ?: return
            c.send(TdApi.SetTdlibParameters(
                false,
                dbDir.absolutePath,
                filesDir.absolutePath,
                databaseKey(),
                true,  // useFileDatabase
                true,  // useChatInfoDatabase
                true,  // useMessageDatabase
                false, // useSecretChats
                apiId,
                apiHash,
                "en",
                Build.MODEL ?: "Android",
                "Android ${Build.VERSION.RELEASE}",
                APP_VERSION)) { result ->
                if (result is TdApi.Error) {
                    lastError = TelegramBackupLogic.friendlyAuthError(
                        result.message)
                    stage = STAGE_ERROR
                }
            }
        } catch (e: Exception) {
            lastError = TelegramBackupLogic.friendlyAuthError(e.message)
            stage = STAGE_ERROR
        }
    }

    // ---- login steps (each returns the new stage) ---------------------------

    fun submitPhone(phone: String): String {
        if (stage != STAGE_WAIT_PHONE) {
            val settled = ensureStarted()
            if (settled != STAGE_WAIT_PHONE) return settled
        }
        lastError = null
        return try {
            send(TdApi.SetAuthenticationPhoneNumber(
                phone.trim(),
                TdApi.PhoneNumberAuthenticationSettings(
                    false, false, false, false, false, null,
                    emptyArray())))
            awaitStageChange(STAGE_WAIT_PHONE)
        } catch (e: TdException) {
            lastError = TelegramBackupLogic.friendlyAuthError(e.message)
            stage
        }
    }

    fun submitCode(code: String): String {
        if (code.isBlank()) {
            lastError = "Enter the login code first."
            return stage
        }
        if (stage != STAGE_WAIT_CODE) {
            val settled = ensureStarted()
            if (settled != STAGE_WAIT_CODE) return settled
        }
        lastError = null
        return try {
            send(TdApi.CheckAuthenticationCode(code.trim()))
            awaitStageChange(STAGE_WAIT_CODE)
        } catch (e: TdException) {
            lastError = TelegramBackupLogic.friendlyAuthError(e.message)
            stage
        }
    }

    /**
     * Resends the login code (v0.6.4). TDLib's
     * ResendAuthenticationCode only works when codeInfo has a
     * next delivery method (e.g. Telegram message -> SMS) and its
     * timeout has passed; the new code then arrives as a fresh
     * WaitCode update, which we wait for so the UI can say where
     * the new code went. When Telegram offers no next method, the
     * only real resend is starting the login again with the same
     * number, so that is what happens (api_id/api_hash kept).
     */
    fun resendCode(): String {
        if (stage != STAGE_WAIT_CODE) {
            val settled = ensureStarted()
            if (settled != STAGE_WAIT_CODE) return settled
        }
        val info = codeInfo ?: run {
            lastError = "Telegram has not said where it sent the " +
                "code. Tap \"Wrong number? Start over\" and enter " +
                "your number again to get a fresh code."
            return stage
        }
        val remaining = info.remainingSec()
        if (remaining > 0) {
            lastError = "Telegram allows a new code in " +
                "${TelegramBackupLogic.humanWait(remaining.toLong())}. " +
                "Wait for the countdown, then tap Resend code."
            return stage
        }
        lastError = null
        return try {
            if (info.nextType != null) {
                val before = info.receivedAtMs
                send(TdApi.ResendAuthenticationCode(
                    TdApi.ResendCodeReasonUserRequest()))
                // The replacement codeInfo comes via update; wait
                // briefly so the reply describes the NEW delivery.
                val deadline = System.currentTimeMillis() + 10_000
                while (stage == STAGE_WAIT_CODE &&
                    (codeInfo?.receivedAtMs ?: 0L) <= before &&
                    System.currentTimeMillis() < deadline) {
                    Thread.sleep(100)
                }
                if (stage == STAGE_WAIT_CODE &&
                    (codeInfo?.receivedAtMs ?: 0L) <= before) {
                    lastError = "Telegram accepted the resend but " +
                        "has not confirmed the new code yet. Wait a " +
                        "few seconds and check again before tapping " +
                        "Resend once more."
                }
                stage
            } else {
                val phone = info.phone
                if (phone.isNullOrBlank()) {
                    lastError = "Telegram offers no other way to " +
                        "send the code. Tap \"Wrong number? Start " +
                        "over\" and enter your number again."
                    stage
                } else {
                    val restarted = restartLogin()
                    if (restarted != STAGE_WAIT_PHONE) restarted
                    else submitPhone(phone)
                }
            }
        } catch (e: TdException) {
            lastError = TelegramBackupLogic.friendlyAuthError(e.message)
            stage
        }
    }

    /**
     * Cancels an unfinished login so a wrong phone number can be
     * corrected (v0.6.4): closes TDLib, wipes only the unfinished
     * session, keeps the saved api_id/api_hash, and restarts at
     * the phone-number step. Refuses when already connected —
     * that is what Disconnect is for.
     */
    @Synchronized
    fun restartLogin(): String {
        if (!hasCredentials()) return STAGE_NOT_CONFIGURED
        if (client == null) {
            // A session may exist on disk; learn its real stage
            // before wiping anything.
            val settled = ensureStarted()
            if (settled == STAGE_READY) {
                lastError = "Telegram is already connected. " +
                    "Use Disconnect if you want to log out."
                return settled
            }
        }
        if (stage == STAGE_READY) {
            lastError = "Telegram is already connected. " +
                "Use Disconnect if you want to log out."
            return stage
        }
        lastError = null
        val c = client
        if (c != null) {
            try {
                send(TdApi.Close(), timeoutMs = 15_000)
            } catch (e: Exception) {
                // Close may race the Closed update; the wait below
                // is what actually decides.
            }
            val deadline = System.currentTimeMillis() + 10_000
            while (stage != STAGE_CLOSED &&
                System.currentTimeMillis() < deadline) {
                Thread.sleep(100)
            }
            if (stage != STAGE_CLOSED) {
                lastError = "Telegram did not close the unfinished " +
                    "login. Close Aaral, open it again, and tap " +
                    "Continue login."
                return stage
            }
            client = null
        }
        codeInfo = null
        passwordHint = null
        passwordRecoveryPattern = null
        prefs.edit()
            .putBoolean(PREF_CONNECTED, false)
            .remove(PREF_CHAT_ID)
            .remove(PREF_DB_KEY_ENC)
            .apply()
        clearProfile()
        File(context.filesDir, "telegram").deleteRecursively()
        stage = STAGE_CLOSED
        return ensureStarted()
    }

    fun submitPassword(password: String): String {
        if (stage != STAGE_WAIT_PASSWORD) {
            val settled = ensureStarted()
            if (settled != STAGE_WAIT_PASSWORD) return settled
        }
        lastError = null
        return try {
            send(TdApi.CheckAuthenticationPassword(password))
            awaitStageChange(STAGE_WAIT_PASSWORD)
        } catch (e: TdException) {
            lastError = TelegramBackupLogic.friendlyAuthError(e.message)
            stage
        }
    }

    private fun awaitStageChange(from: String): String {
        val deadline = System.currentTimeMillis() + 30_000
        while (stage == from && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
        }
        if (stage == from && lastError == null) {
            // Accepted by TDLib but the next step never arrived:
            // say so instead of silently showing the same screen.
            lastError = "Telegram did not respond in time. Check " +
                "your internet connection and try again."
        }
        return stage
    }

    /** Stable id for a TDLib code delivery type (UI wording). */
    private fun codeTypeId(type: TdApi.AuthenticationCodeType?): String =
        when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage ->
                "telegramMessage"
            is TdApi.AuthenticationCodeTypeSms -> "sms"
            is TdApi.AuthenticationCodeTypeCall -> "call"
            is TdApi.AuthenticationCodeTypeFlashCall -> "flashCall"
            is TdApi.AuthenticationCodeTypeMissedCall -> "missedCall"
            is TdApi.AuthenticationCodeTypeFragment -> "fragment"
            is TdApi.AuthenticationCodeTypeFirebaseAndroid,
            is TdApi.AuthenticationCodeTypeFirebaseIos -> "firebase"
            is TdApi.AuthenticationCodeTypeSmsWord -> "smsWord"
            is TdApi.AuthenticationCodeTypeSmsPhrase -> "smsPhrase"
            else -> "unknown"
        }

    private fun codeLength(type: TdApi.AuthenticationCodeType?): Int =
        when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length
            is TdApi.AuthenticationCodeTypeSms -> type.length
            is TdApi.AuthenticationCodeTypeCall -> type.length
            is TdApi.AuthenticationCodeTypeMissedCall -> type.length
            is TdApi.AuthenticationCodeTypeFragment -> type.length
            is TdApi.AuthenticationCodeTypeFirebaseAndroid -> type.length
            is TdApi.AuthenticationCodeTypeFirebaseIos -> type.length
            else -> 0
        }

    /** Pattern/prefix/first-letter detail some code types carry. */
    private fun codeExtra(
        type: TdApi.AuthenticationCodeType?
    ): String? = when (type) {
        is TdApi.AuthenticationCodeTypeFlashCall ->
            type.pattern?.trim()?.ifEmpty { null }
        is TdApi.AuthenticationCodeTypeMissedCall ->
            type.phoneNumberPrefix?.trim()?.ifEmpty { null }
        is TdApi.AuthenticationCodeTypeFragment ->
            type.url?.trim()?.ifEmpty { null }
        is TdApi.AuthenticationCodeTypeSmsWord ->
            type.firstLetter?.trim()?.ifEmpty { null }
        is TdApi.AuthenticationCodeTypeSmsPhrase ->
            type.firstWord?.trim()?.ifEmpty { null }
        else -> null
    }

    /** Disconnect: log out, wipe session and stored credentials. */
    @Synchronized
    fun disconnect() {
        prefs.edit()
            .putBoolean(PREF_CONNECTED, false)
            .remove(PREF_CHAT_ID)
            .remove(PREF_LAST_BACKUP)
            .remove(PREF_API_ID_ENC)
            .remove(PREF_API_HASH_ENC)
            .remove(PREF_DB_KEY_ENC)
            .apply()
        val c = client
        if (c != null) {
            try {
                send(TdApi.LogOut(), timeoutMs = 15_000)
            } catch (e: Exception) {
                try { send(TdApi.Close(), timeoutMs = 5_000) }
                catch (e2: Exception) { /* already gone */ }
            }
            val deadline = System.currentTimeMillis() + 10_000
            while (stage != STAGE_CLOSED &&
                System.currentTimeMillis() < deadline) {
                Thread.sleep(100)
            }
            client = null
        }
        stage = STAGE_CLOSED
        codeInfo = null
        passwordHint = null
        passwordRecoveryPattern = null
        // Identity + cached profile photo go with the session.
        clearProfile()
        File(context.filesDir, "telegram").deleteRecursively()
    }

    // ---- backup channel -------------------------------------------------------

    private fun backupChatId(create: Boolean): Long? {
        val stored = prefs.getLong(PREF_CHAT_ID, 0L)
        if (stored != 0L) {
            try {
                val chat = send(TdApi.GetChat(stored))
                if (chat.title == TelegramBackupLogic.CHANNEL_TITLE) {
                    return stored
                }
            } catch (e: Exception) {
                // stale id (channel deleted / other account): re-find
            }
            prefs.edit().remove(PREF_CHAT_ID).apply()
        }
        // Load the chat list, then search by title.
        try {
            send(TdApi.LoadChats(TdApi.ChatListMain(), 100))
        } catch (e: TdException) {
            if (e.code != 404) throw e // 404 = all chats already loaded
        }
        val found = send(TdApi.SearchChats(
            TelegramBackupLogic.CHANNEL_TITLE, null, 20))
        for (id in found.chatIds) {
            try {
                val chat = send(TdApi.GetChat(id))
                if (chat.title == TelegramBackupLogic.CHANNEL_TITLE &&
                    chat.type is TdApi.ChatTypeSupergroup &&
                    (chat.type as TdApi.ChatTypeSupergroup).isChannel) {
                    prefs.edit().putLong(PREF_CHAT_ID, id).apply()
                    return id
                }
            } catch (e: Exception) {
                // keep looking
            }
        }
        if (!create) return null
        val chat = send(TdApi.CreateNewSupergroupChat(
            TelegramBackupLogic.CHANNEL_TITLE,
            false, // isForum
            true,  // isChannel
            TelegramBackupLogic.CHANNEL_DESCRIPTION,
            null, 0, false))
        prefs.edit().putLong(PREF_CHAT_ID, chat.id).apply()
        return chat.id
    }

    // ---- backup / restore / purge --------------------------------------------

    /**
     * Uploads [backupFile] (already encrypted) to the backup channel,
     * splitting past Telegram's per-file limit. Returns a status:
     * ok | notConnected | error.
     */
    fun uploadBackup(backupFile: File): String {
        if (ensureStarted() != STAGE_READY) return "notConnected"
        return try {
            val chatId = backupChatId(create = true) ?: return "error"
            val total = backupFile.length()
            val parts = TelegramBackupLogic.planParts(total)
            val backupId = System.currentTimeMillis().toString(36)
            val tmpDir = File(context.cacheDir, "telegram-backup")
                .apply { mkdirs() }
            try {
                for (part in parts) {
                    val partFile = if (parts.size == 1) backupFile
                    else File(tmpDir, TelegramBackupLogic.partFileName(
                        backupId, part, parts.size)).also { dest ->
                        RandomAccessFile(backupFile, "r").use { raf ->
                            raf.seek(part.offset)
                            dest.outputStream().use { out ->
                                val buf = ByteArray(256 * 1024)
                                var remaining = part.length
                                while (remaining > 0) {
                                    val n = raf.read(buf, 0,
                                        minOf(buf.size.toLong(), remaining)
                                            .toInt())
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    remaining -= n
                                }
                            }
                        }
                    }
                    sendDocument(chatId, partFile,
                        TelegramBackupLogic.caption(
                            backupId, part.index, parts.size, total))
                    if (partFile != backupFile) partFile.delete()
                }
            } finally {
                tmpDir.deleteRecursively()
            }
            prefs.edit()
                .putBoolean(PREF_CONNECTED, true)
                .putLong(PREF_LAST_BACKUP, System.currentTimeMillis())
                .apply()
            "ok"
        } catch (e: Exception) {
            lastError = e.message
            "error"
        }
    }

    private fun sendDocument(chatId: Long, file: File, caption: String) {
        var attempt = 0
        while (true) {
            attempt++
            try {
                val message = send(TdApi.SendMessage(
                    chatId, null, null, null, null,
                    TdApi.InputMessageDocument(
                        TdApi.InputDocument(
                            TdApi.InputFileLocal(file.absolutePath),
                            null, true),
                        TdApi.FormattedText(caption, emptyArray()))))
                val future = CompletableFuture<TdApi.Message>()
                earlySent.remove(message.id)?.let { return }
                earlyFailed.remove(message.id)?.let {
                    throw TdException(it.code, it.message ?: "send failed")
                }
                pendingSends[message.id] = future
                // The update may have raced in between the checks above.
                earlySent.remove(message.id)?.let {
                    pendingSends.remove(message.id)
                    return
                }
                future.get(30, TimeUnit.MINUTES)
                return
            } catch (e: Exception) {
                val cause = generateSequence(e as Throwable) { it.cause }
                    .filterIsInstance<TdException>().firstOrNull()
                val flood = cause?.message?.let {
                    Regex("""FLOOD_WAIT_(\d+)""").find(it)
                        ?.groupValues?.get(1)?.toLongOrNull()
                }
                if (flood != null && attempt <= 3) {
                    Thread.sleep((flood + 1) * 1000)
                    continue
                }
                throw e
            }
        }
    }

    /**
     * Downloads the newest complete backup into [dest].
     * Returns: ok | notConnected | noBackup | error.
     */
    fun downloadLatestBackup(dest: File): String {
        if (ensureStarted() != STAGE_READY) return "notConnected"
        return try {
            val chatId = backupChatId(create = false) ?: return "noBackup"
            val found = scanBackupMessages(chatId)
            val set = TelegramBackupLogic.newestCompleteSet(found)
                ?: return "noBackup"
            dest.parentFile?.mkdirs()
            dest.outputStream().use { out ->
                for (part in set) {
                    val file = send(TdApi.DownloadFile(
                        part.fileId, 1, 0, 0, true),
                        timeoutMs = 30 * 60_000)
                    val path = file.local?.path
                    if (path.isNullOrEmpty() ||
                        file.local?.isDownloadingCompleted != true) {
                        return "error"
                    }
                    File(path).inputStream().use { it.copyTo(out) }
                }
            }
            if (dest.length() != set.first().caption.totalBytes) {
                dest.delete()
                return "error"
            }
            "ok"
        } catch (e: Exception) {
            lastError = e.message
            "error"
        }
    }

    /** Deletes every backup message in the channel (purge). */
    fun deleteBackups(): String {
        if (ensureStarted() != STAGE_READY) return "notConnected"
        return try {
            val chatId = backupChatId(create = false) ?: return "ok"
            val ids = scanBackupMessages(chatId).map { it.messageId }
            for (chunk in ids.chunked(100)) {
                send(TdApi.DeleteMessages(
                    chatId, chunk.toLongArray(), true))
            }
            prefs.edit().remove(PREF_LAST_BACKUP).apply()
            "ok"
        } catch (e: Exception) {
            lastError = e.message
            "error"
        }
    }

    fun hasBackup(): Boolean {
        if (ensureStarted() != STAGE_READY) return false
        return try {
            val chatId = backupChatId(create = false) ?: return false
            TelegramBackupLogic.newestCompleteSet(
                scanBackupMessages(chatId)) != null
        } catch (e: Exception) {
            false
        }
    }

    private fun scanBackupMessages(
        chatId: Long
    ): List<TelegramBackupLogic.FoundPart> {
        val found = mutableListOf<TelegramBackupLogic.FoundPart>()
        var fromMessageId = 0L
        // Bounded scan: newest 500 messages is plenty for backups.
        repeat(10) {
            val batch = send(TdApi.GetChatHistory(
                chatId, fromMessageId, 0, 50, false))
            if (batch.messages.isNullOrEmpty()) return found
            for (message in batch.messages) {
                val content = message.content as? TdApi.MessageDocument
                    ?: continue
                val caption = TelegramBackupLogic.parseCaption(
                    content.caption?.text) ?: continue
                val doc = content.document?.document ?: continue
                found.add(TelegramBackupLogic.FoundPart(
                    messageId = message.id,
                    fileId = doc.id,
                    fileSize = if (doc.size > 0) doc.size
                               else doc.expectedSize,
                    dateSec = message.date.toLong(),
                    caption = caption))
            }
            fromMessageId = batch.messages.last().id
        }
        return found
    }

    // ---- TDLib plumbing ---------------------------------------------------------

    class TdException(val code: Int, message: String) :
        Exception("[$code] $message")

    private fun <T : TdApi.Object> send(
        function: TdApi.Function<T>, timeoutMs: Long = 120_000
    ): T {
        val c = client ?: throw TdException(0, "Telegram not started")
        val future = CompletableFuture<T>()
        c.send(function) { result ->
            when (result) {
                is TdApi.Error -> future.completeExceptionally(
                    TdException(result.code,
                        result.message ?: "TDLib error"))
                else -> {
                    @Suppress("UNCHECKED_CAST")
                    future.complete(result as T)
                }
            }
        }
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: java.util.concurrent.ExecutionException) {
            throw (e.cause as? TdException) ?: e
        }
    }

    private fun sendAsync(function: TdApi.Function<*>) {
        client?.send(function) { /* errors surface via auth state */ }
    }

    companion object {
        const val STAGE_NOT_CONFIGURED = "notConfigured"
        const val STAGE_STARTING = "starting"
        const val STAGE_WAIT_PHONE = "waitPhone"
        const val STAGE_WAIT_CODE = "waitCode"
        const val STAGE_WAIT_PASSWORD = "waitPassword"
        const val STAGE_READY = "ready"
        const val STAGE_CLOSED = "closed"
        const val STAGE_ERROR = "error"

        private const val APP_VERSION = "0.6.4"
        private val AAD = "aaral-telegram".toByteArray(Charsets.UTF_8)

        private const val PREF_API_ID_ENC = "telegram_api_id_enc"
        private const val PREF_API_HASH_ENC = "telegram_api_hash_enc"
        private const val PREF_DB_KEY_ENC = "telegram_db_key_enc"
        private const val PREF_CONNECTED = "telegram_connected"
        private const val PREF_PROFILE_ENC = "telegram_profile_enc"
        private const val PREF_CHAT_ID = "telegram_backup_chat_id"
        private const val PREF_LAST_BACKUP = "telegram_last_backup_ms"
        const val PREF_PENDING = "telegram_backup_pending"
    }
}
