package app.aaral.vault

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Size
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.aaral.vault.crypto.AndroidKeystoreDeviceCipher
import app.aaral.vault.crypto.Crypto
import app.aaral.vault.drive.DriveClient
import app.aaral.vault.drive.DriveConfig
import app.aaral.vault.media.AutoDelete
import app.aaral.vault.media.DocumentDelete
import app.aaral.vault.media.FolderAccess
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import app.aaral.vault.media.MediaNames
import app.aaral.vault.telegram.TelegramBackup
import app.aaral.vault.security.Disguise
import app.aaral.vault.security.IntruderCamera
import app.aaral.vault.security.IntruderPolicy
import app.aaral.vault.security.BooleanStore
import app.aaral.vault.security.IntruderStore
import app.aaral.vault.security.ScreenshotPreference
import app.aaral.vault.crypto.RecoveryPhrase
import app.aaral.vault.vault.ManagerUnlock
import app.aaral.vault.vault.VaultCore
import app.aaral.vault.vault.VaultManager
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/**
 * Aaral main activity. Vault operations run on a single background thread;
 * results are delivered back on the main thread. Plaintext crosses the
 * channel only for display (thumbnail / viewer / PDF page) and is never
 * written to shared storage. The two exceptions, both app-private and
 * cleaned up, are documented in the README: the PDF viewer's temp file
 * (PdfRenderer needs a file descriptor) and the share sheet's temp copy.
 */
class MainActivity : FlutterFragmentActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    // Telegram work gets its own thread (v0.6.3): a slow TDLib
    // start must never queue behind — or block — vault operations,
    // and a status check must never sit in front of Continue login.
    private val telegramExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var vaultManager: VaultManager

    /** Active vault (real or decoy); the real vault while locked. */
    private val vault: VaultCore get() = vaultManager.current

    private var pendingPick: PendingPick? = null
    private var pendingExport: PendingExport? = null
    private var pendingDelete: PendingDelete? = null
    private var pendingPermission: MethodChannel.Result? = null
    private var pendingBackupExport: MethodChannel.Result? = null
    private var pendingAllFilesAccess: MethodChannel.Result? = null
    private var channel: MethodChannel? = null
    private var pendingBackupImport: PendingBackupImport? = null
    private var pendingFolderPick: MethodChannel.Result? = null
    private var pendingDriveAuth: PendingDriveAuth? = null
    private var pendingIntruderPermission: MethodChannel.Result? = null
    private var pendingVideoPlayer: MethodChannel.Result? = null
    private var pendingShare: MethodChannel.Result? = null

    /**
     * True while a PIN-entry or recovery-key screen is visible (the UI
     * layer reports it via "setSensitiveScreen"). Those screens always
     * block screenshots, whatever the Settings switch says (v0.6.2).
     */
    @Volatile private var sensitiveScreen = false

    /**
     * Intruder-selfie store: encrypted with its OWN device-bound
     * Keystore key (not the vault device key, never the VMK — at
     * wrong-PIN time the vault is locked). App-private directory;
     * plaintext photos never touch disk.
     */
    private val intruderStore: IntruderStore by lazy {
        IntruderStore(File(filesDir, "intruder"),
            AndroidKeystoreDeviceCipher(INTRUDER_KEY_ALIAS))
    }
    private val driveHandler = Handler(Looper.getMainLooper())
    private var driveBackupRunnable: Runnable? = null

    /** Optional Telegram backup (real vault only), beside Drive. */
    private val telegram: TelegramBackup by lazy {
        TelegramBackup(this, prefs())
    }
    private var telegramBackupRunnable: Runnable? = null

    /** A Drive action waiting for Google authorization to finish. */
    private class PendingDriveAuth(
        val result: MethodChannel.Result?,
        val action: String, // connect | backup | restore | delete
        val phrase: String? = null,
        val newPin: String? = null
    )

    private class PendingBackupImport(
        val result: MethodChannel.Result,
        val phrase: String,
        val newPin: String
    )
    private var openPdf: OpenPdf? = null

    private class PendingPick(
        val result: MethodChannel.Result,
        val albumId: String?,
        val kind: String
    )

    private class PendingExport(val result: MethodChannel.Result, val id: String)

    private class PendingDelete(
        val result: MethodChannel.Result,
        val imported: Int,
        val failed: Int,
        /** Originals we could not even ask Android to delete. */
        val unresolved: Int = 0,
        /** Originals already deleted via folder access. */
        val alreadyDeleted: Int = 0
    )

    private class OpenPdf(
        val id: String,
        val file: File,
        val fd: ParcelFileDescriptor,
        val renderer: PdfRenderer
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Block screenshots, screen recording and Recents thumbnails
        // from the first frame: the app starts locked, and the locked
        // state always blocks (see ScreenshotPolicy). The Settings
        // "Block screenshots" switch can only relax this inside the
        // unlocked real vault, never on PIN/recovery screens or in
        // the decoy vault.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        vaultManager = VaultManager(filesDir, AndroidKeystoreDeviceCipher())
        applyScreenshotPolicy()
        // Clean up any plaintext temp files a previous process left behind.
        File(filesDir, "tmp").deleteRecursively()
        File(cacheDir, "share").deleteRecursively()
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        channel?.setMethodCallHandler { call, result -> handle(call, result) }
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "vaultExists" -> runAsync(result) { vaultManager.real.exists() }
            "createVault" -> {
                val pin = call.argument<String>("pin") ?: return badArgs(result)
                runAsync(result) {
                    vaultManager.real.createVault(pin.toCharArray())
                    vaultManager.real.lock()
                    vaultManager.unlock(pin.toCharArray())
                    applyScreenshotPolicy()
                    true
                }
            }
            "unlock" -> {
                val pin = call.argument<String>("pin") ?: return badArgs(result)
                runAsync(result) {
                    val r = vaultManager.unlock(pin.toCharArray())
                    if (r is ManagerUnlock.Success && !r.decoy &&
                        (prefs().getBoolean(PREF_DRIVE_PENDING, false) ||
                            prefs().getBoolean(
                                TelegramBackup.PREF_PENDING, false))) {
                        scheduleCloudBackups()
                    }
                    // Intruder selfie: from the 3rd consecutive wrong
                    // PIN, photograph whoever is holding the phone.
                    // Fire-and-forget — the PIN answer never waits for
                    // the camera, and camera failure is silent.
                    val failCount = when (r) {
                        is ManagerUnlock.WrongPin -> r.failCount
                        is ManagerUnlock.LockedOut -> r.failCount
                        is ManagerUnlock.Success -> 0
                    }
                    maybeCaptureIntruder(failCount)
                    applyScreenshotPolicy()
                    unlockResultMap(r)
                }
            }
            "lock" -> runAsync(result) {
                closePdfInternal()
                File(cacheDir, "share").deleteRecursively()
                // PDF-viewer and media-playback plaintext temp files.
                File(filesDir, "tmp").deleteRecursively()
                vaultManager.lock()
                applyScreenshotPolicy()
                true
            }
            "listItems" -> runAsync(result) {
                vault.list().map { e ->
                    mapOf(
                        "id" to e.id, "name" to e.name, "mime" to e.mime,
                        "size" to e.size, "addedAt" to e.addedAt,
                        "hasThumb" to e.hasThumb, "albumId" to e.albumId,
                        "durationMs" to e.durationMs, "pageCount" to e.pageCount,
                        "originPath" to e.originPath
                    )
                }
            }
            "listAlbums" -> runAsync(result) {
                vault.listAlbums().map { a ->
                    mapOf(
                        "id" to a.id, "name" to a.name,
                        "createdAt" to a.createdAt, "count" to a.count
                    )
                }
            }
            "createAlbum" -> {
                val name = call.argument<String>("name") ?: return badArgs(result)
                runAsync(result) {
                    val a = vault.createAlbum(name)
                    mapOf("id" to a.id, "name" to a.name,
                        "createdAt" to a.createdAt, "count" to a.count)
                }
            }
            "renameAlbum" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                val name = call.argument<String>("name") ?: return badArgs(result)
                runAsync(result) { vault.renameAlbum(id, name) }
            }
            "deleteAlbum" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                val deleteFiles = call.argument<Boolean>("deleteFiles") ?: false
                runAsync(result) { vault.deleteAlbum(id, deleteFiles) }
            }
            "moveItem" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                val albumId = call.argument<String>("albumId")
                runAsync(result) { vault.moveToAlbum(id, albumId) }
            }
            "renameItem" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                val name = call.argument<String>("name") ?: return badArgs(result)
                runAsync(result) { vault.rename(id, name) }
            }
            "getThumbnail" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) { vault.readThumbnail(id) }
            }
            "getFileBytes", "getImageBytes" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) { vault.readFileBytes(id) }
            }
            "deleteItem" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) {
                    vault.delete(id)
                    scheduleCloudBackups()
                    true
                }
            }
            "pickAndImport" -> {
                val kind = call.argument<String>("kind") ?: "photo"
                val albumId = call.argument<String>("albumId")
                pickAndImport(kind, albumId, result)
            }
            "galleryPermissionStatus" -> result.success(galleryPermissionStatus())
            "requestGalleryPermission" -> requestGalleryPermission(result)
            "listGalleryMedia" -> {
                val limit = call.argument<Int>("limit") ?: 300
                val offset = call.argument<Int>("offset") ?: 0
                runAsync(result) { listGalleryMedia(limit, offset) }
            }
            "galleryThumbnail" -> {
                val uri = call.argument<String>("uri") ?: return badArgs(result)
                runAsync(result) { galleryThumbnail(Uri.parse(uri)) }
            }
            "lockMedia" -> {
                val uris = call.argument<List<String>>("uris")
                    ?: return badArgs(result)
                val albumId = call.argument<String>("albumId")
                lockMedia(uris.map { Uri.parse(it) }, albumId, result)
            }
            "unlockItems" -> {
                val ids = call.argument<List<String>>("ids")
                    ?: return badArgs(result)
                runAsync(result) {
                    val r = unlockItems(ids)
                    if ((r["unlocked"] as? Int ?: 0) > 0) scheduleCloudBackups()
                    r
                }
            }
            "requestLegacyWritePermission" ->
                requestLegacyWritePermission(result)
            "playMedia" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                playMedia(id, result)
            }
            "exportItem" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                exportItem(id, result)
            }
            "shareItem" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                shareItem(id, result)
            }
            "openPdf" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) { mapOf("pages" to openPdf(id)) }
            }
            "renderPdfPage" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                val page = call.argument<Int>("page") ?: return badArgs(result)
                val width = call.argument<Int>("width") ?: 1080
                runAsync(result) { renderPdfPage(id, page, width) }
            }
            "closePdf" -> runAsync(result) { closePdfInternal(); true }
            "changePin" -> {
                val oldPin = call.argument<String>("oldPin") ?: return badArgs(result)
                val newPin = call.argument<String>("newPin") ?: return badArgs(result)
                runAsync(result) {
                    mapOf("status" to vaultManager.changeActivePin(
                        oldPin.toCharArray(), newPin.toCharArray()))
                }
            }
            "biometricStatus" -> runAsync(result) {
                mapOf(
                    "available" to biometricAvailable(),
                    "enabled" to vaultManager.real.hasBiometricSlot(),
                    // Internal only: suppresses the fingerprint auto-prompt
                    // so a decoy setup is not hinted at on the unlock screen.
                    "decoyConfigured" to vaultManager.decoyConfigured
                )
            }
            "enableBiometric" -> enableBiometric(result)
            "disableBiometric" -> runAsync(result) {
                vaultManager.real.clearBiometricSlot()
                deleteBiometricKey()
                true
            }
            "unlockBiometric" -> unlockBiometric(result)
            "getSettings" -> result.success(
                mapOf(
                    "autoLockSec" to prefs().getInt(PREF_AUTO_LOCK_SEC, 0),
                    "version" to APP_VERSION,
                    "decoy" to vaultManager.activeIsDecoy,
                    // Sensitive settings exist only in the real vault; a
                    // decoy session must not reveal them.
                    "hasRecovery" to (!vaultManager.activeIsDecoy &&
                        vaultManager.real.hasRecoverySlot()),
                    "decoyConfigured" to (!vaultManager.activeIsDecoy &&
                        vaultManager.decoyConfigured),
                    // Auto-delete is a device-level locking preference,
                    // not a real-vault secret, so it shows in both vaults.
                    "autoDeleteOriginals" to
                        prefs().getBoolean(PREF_AUTO_DELETE, false),
                    "allFilesAccess" to allFilesAccessGranted(),
                    "autoDeleteSupported" to
                        AutoDelete.isSupported(Build.VERSION.SDK_INT),
                    // Folder access is a device-level locking
                    // preference (like auto-delete), shown in both
                    // vaults. Drive sync is real-vault only: a decoy
                    // session must not reveal it.
                    "folderAccess" to folderAccessList(),
                    "driveConfigured" to driveConfigured(),
                    "driveConnected" to (!vaultManager.activeIsDecoy &&
                        prefs().getBoolean(PREF_DRIVE_CONNECTED, false)),
                    "driveLastBackupMs" to if (vaultManager.activeIsDecoy) 0L
                        else prefs().getLong(PREF_DRIVE_LAST_BACKUP, 0L),
                    // Which Google account is connected (v0.6.1),
                    // learned on connect/backup; null in decoy.
                    "driveEmail" to if (vaultManager.activeIsDecoy) null
                        else prefs().getString(PREF_DRIVE_EMAIL, null),
                    // Telegram backup is real-vault only too: a decoy
                    // session must not reveal it exists.
                    "telegramConfigured" to
                        (!vaultManager.activeIsDecoy &&
                            telegram.hasCredentials()),
                    "telegramConnected" to
                        (!vaultManager.activeIsDecoy &&
                            telegram.isConnected),
                    "telegramLastBackupMs" to
                        if (vaultManager.activeIsDecoy) 0L
                        else telegram.lastBackupMs(),
                    // Which Telegram account is connected (v0.6.1):
                    // name, @username, phone and cached profile
                    // photo, so Settings can say "Connected as ..."
                    // instead of a bare yes/no. All null in decoy.
                    "telegramAccountName" to
                        if (vaultManager.activeIsDecoy) null
                        else telegram.profile?.name,
                    "telegramAccountUsername" to
                        if (vaultManager.activeIsDecoy) null
                        else telegram.profile?.username,
                    "telegramAccountPhone" to
                        if (vaultManager.activeIsDecoy) null
                        else telegram.profile?.phone,
                    "telegramAccountPhotoPath" to
                        if (vaultManager.activeIsDecoy) null
                        else telegramPhotoPath(),
                    // App disguise + intruder selfie are real-vault
                    // only: a decoy session must not reveal that either
                    // feature exists, so report neutral defaults there.
                    "disguise" to if (vaultManager.activeIsDecoy)
                        Disguise.DEFAULT_ID else currentDisguise(),
                    "intruderEnabled" to (!vaultManager.activeIsDecoy &&
                        prefs().getBoolean(PREF_INTRUDER_ENABLED, false)),
                    "cameraPermission" to (!vaultManager.activeIsDecoy &&
                        cameraPermissionGranted()),
                    "intruderCount" to if (vaultManager.activeIsDecoy) 0
                        else intruderStore.count(),
                    "intruderNewCount" to if (vaultManager.activeIsDecoy) 0
                        else intruderStore.newCountSince(
                            prefs().getLong(PREF_INTRUDER_LAST_SEEN, 0L)),
                    // User Guide language (bn | en). The guide itself
                    // is real-vault only (it explains decoy/recovery),
                    // so a decoy session just gets the default.
                    "guideLanguage" to if (vaultManager.activeIsDecoy) "bn"
                        else prefs().getString(PREF_GUIDE_LANGUAGE, "bn"),
                    // "Block screenshots" switch (v0.6.2), real vault
                    // only. A decoy session hears the neutral default
                    // (blocked) so the real choice never leaks there;
                    // the switch itself is hidden in the decoy.
                    "blockScreenshots" to
                        screenshotPreference().reported(
                            vaultManager.activeIsDecoy)
                )
            )
            "verifyRealPin" -> {
                val pin = call.argument<String>("pin") ?: return badArgs(result)
                runAsync(result) {
                    !vaultManager.activeIsDecoy &&
                        vaultManager.real.isUnlocked &&
                        vaultManager.real.checkPin(pin.toCharArray())
                }
            }
            "generateRecoveryPhrase" -> runAsync(result) {
                check(!vaultManager.activeIsDecoy && vaultManager.real.isUnlocked) {
                    "real vault not unlocked"
                }
                RecoveryPhrase.generate()
            }
            "setupRecovery" -> {
                val phrase = call.argument<String>("phrase") ?: return badArgs(result)
                runAsync(result) {
                    check(!vaultManager.activeIsDecoy && vaultManager.real.isUnlocked) {
                        "real vault not unlocked"
                    }
                    val words = RecoveryPhrase.normalize(phrase)
                    if (!RecoveryPhrase.isValid(words)) {
                        mapOf("status" to "invalid")
                    } else {
                        vaultManager.real.storeRecoverySlot(words)
                        // Fresh backup with the NEW recovery slot
                        // (v0.6.6): older cloud backups still open
                        // only with the old 24 words, so connected
                        // Drive/Telegram get a re-backup scheduled
                        // right away instead of waiting for the
                        // next file change.
                        scheduleCloudBackups()
                        mapOf("status" to "ok")
                    }
                }
            }
            "setupDecoy" -> {
                val realPin = call.argument<String>("realPin") ?: return badArgs(result)
                val decoyPin = call.argument<String>("decoyPin") ?: return badArgs(result)
                runAsync(result) {
                    mapOf("status" to vaultManager.setupDecoy(
                        realPin.toCharArray(), decoyPin.toCharArray()))
                }
            }
            "removeDecoy" -> {
                val realPin = call.argument<String>("realPin") ?: return badArgs(result)
                runAsync(result) {
                    mapOf("status" to vaultManager.removeDecoy(realPin.toCharArray()))
                }
            }
            "recoverWithPhrase" -> {
                val phrase = call.argument<String>("phrase") ?: return badArgs(result)
                runAsync(result) {
                    val r = vaultManager.recoverWithPhrase(
                        RecoveryPhrase.normalize(phrase))
                    applyScreenshotPolicy()
                    unlockResultMap(r)
                }
            }
            "resetPinAfterRecovery" -> {
                val pin = call.argument<String>("pin") ?: return badArgs(result)
                runAsync(result) {
                    val ok = vaultManager.resetPinAfterRecovery(pin.toCharArray())
                    mapOf("status" to if (ok) "ok" else "same")
                }
            }
            "exportBackup" -> exportBackup(result)
            "importBackup" -> {
                val phrase = call.argument<String>("phrase") ?: return badArgs(result)
                val newPin = call.argument<String>("newPin") ?: return badArgs(result)
                importBackup(phrase, newPin, result)
            }
            "setAutoLock" -> {
                val sec = call.argument<Int>("sec") ?: return badArgs(result)
                prefs().edit().putInt(PREF_AUTO_LOCK_SEC, sec).apply()
                result.success(true)
            }
            "setBlockScreenshots" -> {
                val block = call.argument<Boolean>("block")
                    ?: return badArgs(result)
                // Only the unlocked real vault may change this; a
                // decoy/locked session changes nothing (and hears the
                // neutral blocked default back).
                screenshotPreference().set(
                    block,
                    sessionUnlocked = vaultManager.current.isUnlocked,
                    decoySession = vaultManager.activeIsDecoy)
                applyScreenshotPolicy()
                result.success(mapOf(
                    "blockScreenshots" to screenshotPreference().reported(
                        vaultManager.activeIsDecoy)))
            }
            "setSensitiveScreen" -> {
                // PIN-entry / recovery-key screen visible or gone.
                // Those screens always block screenshots.
                sensitiveScreen = call.argument<Boolean>("sensitive") ?: false
                applyScreenshotPolicy()
                result.success(true)
            }
            "setAutoDeleteOriginals" -> {
                val enabled = call.argument<Boolean>("enabled")
                    ?: return badArgs(result)
                setAutoDeleteOriginals(enabled, result)
            }
            "pickFolderAccess" -> pickFolderAccess(result)
            "removeFolderAccess" -> {
                val uri = call.argument<String>("uri") ?: return badArgs(result)
                result.success(mapOf("status" to removeFolderAccess(uri)))
            }
            "driveConnect" -> {
                val clientId = call.argument<String>("clientId")
                if (!clientId.isNullOrBlank()) {
                    prefs().edit().putString(PREF_DRIVE_CLIENT_ID,
                        clientId.trim()).apply()
                }
                driveAction("connect", result)
            }
            "driveDisconnect" -> {
                prefs().edit()
                    .putBoolean(PREF_DRIVE_CONNECTED, false)
                    .remove(PREF_DRIVE_FILE_ID)
                    .remove(PREF_DRIVE_EMAIL)
                    .apply()
                result.success(mapOf("status" to "ok"))
            }
            "driveBackupNow" -> driveAction("backup", result)
            "driveDeleteBackup" -> driveAction("delete", result)
            "driveRestore" -> {
                val phrase = call.argument<String>("phrase")
                    ?: return badArgs(result)
                val newPin = call.argument<String>("newPin")
                    ?: return badArgs(result)
                driveAction("restore", result, phrase, newPin)
            }
            // ---- Telegram backup (optional, real vault only) ----
            "telegramStatus" -> telegramStatus(result)
            "telegramConnect" -> {
                val apiId = call.argument<String>("apiId")
                val apiHash = call.argument<String>("apiHash")
                telegramConnect(apiId, apiHash, result)
            }
            "telegramSubmitPhone" -> {
                val phone = call.argument<String>("phone")
                    ?: return badArgs(result)
                telegramSubmit(result) { telegram.submitPhone(phone) }
            }
            "telegramSubmitCode" -> {
                val code = call.argument<String>("code")
                    ?: return badArgs(result)
                telegramSubmit(result) { telegram.submitCode(code) }
            }
            "telegramSubmitPassword" -> {
                val password = call.argument<String>("password")
                    ?: return badArgs(result)
                telegramSubmit(result) { telegram.submitPassword(password) }
            }
            // v0.6.4: resend the login code / cancel an unfinished
            // login to correct a wrong number (credentials kept).
            "telegramResendCode" ->
                telegramSubmit(result) { telegram.resendCode() }
            "telegramRestartLogin" ->
                telegramSubmit(result) { telegram.restartLogin() }
            "telegramDisconnect" -> telegramDisconnect(result)
            "telegramBackupNow" -> telegramBackupNow(result)
            "telegramDeleteBackup" -> telegramDeleteBackup(result)
            "telegramRestore" -> {
                val phrase = call.argument<String>("phrase")
                    ?: return badArgs(result)
                val newPin = call.argument<String>("newPin")
                    ?: return badArgs(result)
                telegramRestore(phrase, newPin, result)
            }
            // ---- app disguise + intruder selfie (real vault only) ----
            "getDisguise" -> {
                if (!realVaultUnlocked()) {
                    result.success(mapOf("status" to "error",
                        "disguise" to Disguise.DEFAULT_ID))
                } else {
                    result.success(mapOf("status" to "ok",
                        "disguise" to currentDisguise()))
                }
            }
            "setDisguise" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                result.success(setDisguise(id))
            }
            "setIntruderSelfie" -> {
                val enabled = call.argument<Boolean>("enabled")
                    ?: return badArgs(result)
                setIntruderSelfie(enabled, result)
            }
            "listIntruderAttempts" -> runAsync(result) {
                check(realVaultUnlocked()) { "real vault not unlocked" }
                // Metadata only; photos are fetched one by one so a
                // long list never ships megabytes over the channel.
                // list() decrypts to read timestamps; zeroize the
                // photo bytes we are not sending.
                intruderStore.list().map { e ->
                    val meta = mapOf("id" to e.id,
                        "timestampMs" to e.timestampMs)
                    Crypto.zeroize(e.jpeg)
                    meta
                }
            }
            "getIntruderPhoto" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) {
                    check(realVaultUnlocked()) { "real vault not unlocked" }
                    intruderStore.get(id)?.jpeg
                }
            }
            "deleteIntruderAttempt" -> {
                val id = call.argument<String>("id") ?: return badArgs(result)
                runAsync(result) {
                    check(realVaultUnlocked()) { "real vault not unlocked" }
                    mapOf("status" to
                        if (intruderStore.delete(id)) "ok" else "error",
                        "count" to intruderStore.count())
                }
            }
            "deleteAllIntruderAttempts" -> runAsync(result) {
                check(realVaultUnlocked()) { "real vault not unlocked" }
                intruderStore.deleteAll()
                mapOf("status" to "ok", "count" to intruderStore.count())
            }
            "setGuideLanguage" -> {
                val language = call.argument<String>("language")
                    ?: return badArgs(result)
                if (realVaultUnlocked() &&
                    (language == "bn" || language == "en")) {
                    prefs().edit()
                        .putString(PREF_GUIDE_LANGUAGE, language).apply()
                    result.success(true)
                } else {
                    result.success(false)
                }
            }
            "markIntruderSeen" -> {
                if (realVaultUnlocked()) {
                    prefs().edit().putLong(PREF_INTRUDER_LAST_SEEN,
                        System.currentTimeMillis()).apply()
                }
                result.success(true)
            }
            else -> result.notImplemented()
        }
    }

    /** True only inside the unlocked real vault (never the decoy). */
    private fun realVaultUnlocked(): Boolean =
        !vaultManager.activeIsDecoy && vaultManager.real.isUnlocked

    // ---- app disguise ------------------------------------------------------
    // Exactly one launcher alias is enabled at a time. Switching
    // enables the new component first, then disables the others
    // (Disguise.planSwitch), with DONT_KILL_APP so the running app —
    // and the unlocked vault session — survives the switch.

    private fun currentDisguise(): String {
        val states = Disguise.OPTIONS.associate { option ->
            option.id to try {
                packageManager.getComponentEnabledSetting(
                    ComponentName(packageName, option.componentClass))
            } catch (e: Exception) {
                Disguise.STATE_DEFAULT
            }
        }
        return Disguise.currentFromStates(states)
    }

    private fun setDisguise(id: String): Map<String, String> {
        if (!realVaultUnlocked() || !Disguise.isValidId(id)) {
            return mapOf("status" to "error",
                "disguise" to currentDisguise())
        }
        return try {
            for ((optionId, enable) in Disguise.planSwitch(id)) {
                val option = Disguise.fromId(optionId) ?: continue
                packageManager.setComponentEnabledSetting(
                    ComponentName(packageName, option.componentClass),
                    if (enable)
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP)
            }
            mapOf("status" to "ok", "disguise" to currentDisguise())
        } catch (e: Exception) {
            // The new component is enabled first, so even a failure
            // halfway leaves a working launcher entry.
            mapOf("status" to "error", "disguise" to currentDisguise())
        }
    }

    // ---- intruder selfie -----------------------------------------------------
    // Off by default. Turning it on needs the CAMERA runtime
    // permission; without the grant the switch stays off. From the
    // 3rd consecutive wrong PIN each further wrong PIN takes one
    // front-camera photo, encrypted with a separate device-bound
    // Keystore key (the vault is locked then, so the VMK cannot be
    // used) into app-private storage. Android may show its camera
    // indicator (green dot) — this is discreet, not invisible.

    private fun cameraPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun setIntruderSelfie(enabled: Boolean,
                                  result: MethodChannel.Result) {
        if (!realVaultUnlocked()) {
            result.success(mapOf("status" to "error",
                "enabled" to false, "cameraPermission" to false))
            return
        }
        if (!enabled) {
            prefs().edit().putBoolean(PREF_INTRUDER_ENABLED, false).apply()
            result.success(mapOf("status" to "ok", "enabled" to false,
                "cameraPermission" to cameraPermissionGranted()))
            return
        }
        if (cameraPermissionGranted()) {
            prefs().edit().putBoolean(PREF_INTRUDER_ENABLED, true).apply()
            result.success(mapOf("status" to "ok", "enabled" to true,
                "cameraPermission" to true))
            return
        }
        if (pendingIntruderPermission != null) {
            result.error("BUSY", "permission request already open", null)
            return
        }
        // Ask Android; the result completes in
        // onRequestPermissionsResult. The preference is only set if
        // the user actually grants the permission.
        pendingIntruderPermission = result
        requestPermissions(arrayOf(Manifest.permission.CAMERA),
            REQUEST_CAMERA_PERMISSION)
    }

    /**
     * Fire-and-forget intruder capture after a failed PIN attempt.
     * Never blocks the PIN flow; every failure is silent.
     */
    private fun maybeCaptureIntruder(failCount: Int) {
        try {
            if (!IntruderPolicy.shouldCapture(
                    prefs().getBoolean(PREF_INTRUDER_ENABLED, false),
                    cameraPermissionGranted(), failCount)) {
                return
            }
            IntruderCamera.captureFrontJpeg(this) { jpeg ->
                if (jpeg != null) {
                    try {
                        intruderStore.add(jpeg, System.currentTimeMillis())
                    } catch (e: Exception) {
                        // Storage full / keystore hiccup: stay silent.
                    } finally {
                        Crypto.zeroize(jpeg)
                    }
                }
            }
        } catch (e: Exception) {
            // Never let the camera break unlocking.
        }
    }

    private fun unlockResultMap(r: ManagerUnlock): Map<String, Any> =
        when (r) {
            is ManagerUnlock.Success ->
                mapOf("status" to "ok", "decoy" to r.decoy)
            is ManagerUnlock.WrongPin -> mapOf("status" to "wrong")
            is ManagerUnlock.LockedOut ->
                mapOf("status" to "locked", "until" to r.untilEpochMs)
        }

    // ---- encrypted backup (real vault only) ----------------------------------

    private fun exportBackup(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy || !vaultManager.real.isUnlocked) {
            result.success(mapOf("status" to "error"))
            return
        }
        if (!vaultManager.real.hasRecoverySlot()) {
            result.success(mapOf("status" to "noRecovery"))
            return
        }
        if (pendingBackupExport != null) {
            result.error("BUSY", "backup already in progress", null)
            return
        }
        pendingBackupExport = result
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "aaral-backup.aaralbak")
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, REQUEST_BACKUP_EXPORT)
    }

    private fun onBackupExportResult(resultCode: Int, data: Intent?) {
        val result = pendingBackupExport ?: return
        pendingBackupExport = null
        val uri = if (resultCode == Activity.RESULT_OK) data?.data else null
        if (uri == null) {
            result.success(mapOf("status" to "cancelled"))
            return
        }
        executor.execute {
            val status = try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    vaultManager.exportBackup(out)
                } ?: throw IllegalStateException("cannot open destination")
                "ok"
            } catch (e: Exception) {
                "error"
            }
            mainHandler.post { result.success(mapOf("status" to status)) }
        }
    }

    private fun importBackup(phrase: String, newPin: String,
                             result: MethodChannel.Result) {
        if (pendingBackupImport != null) {
            result.error("BUSY", "backup already in progress", null)
            return
        }
        pendingBackupImport = PendingBackupImport(result, phrase, newPin)
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, REQUEST_BACKUP_IMPORT)
    }

    private fun onBackupImportResult(resultCode: Int, data: Intent?) {
        val pending = pendingBackupImport ?: return
        pendingBackupImport = null
        val uri = if (resultCode == Activity.RESULT_OK) data?.data else null
        if (uri == null) {
            pending.result.success(mapOf("status" to "cancelled"))
            return
        }
        executor.execute {
            val status = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    vaultManager.restoreBackup(
                        input,
                        RecoveryPhrase.normalize(pending.phrase),
                        pending.newPin.toCharArray())
                } ?: "error"
            } catch (e: Exception) {
                "error"
            }
            mainHandler.post {
                pending.result.success(mapOf("status" to status))
            }
        }
    }

    private fun prefs() = getSharedPreferences("aaral_settings", Context.MODE_PRIVATE)

    /** The persisted "Block screenshots" choice over SharedPreferences. */
    private fun screenshotPreference() = ScreenshotPreference(object : BooleanStore {
        override fun getBoolean(key: String, default: Boolean): Boolean =
            prefs().getBoolean(key, default)
        override fun putBoolean(key: String, value: Boolean) {
            // commit(), not apply(): the choice must survive an
            // immediate restart/kill, in both directions.
            prefs().edit().putBoolean(key, value).commit()
        }
    })

    /**
     * Applies the screenshot policy to the window right now (no
     * restart): FLAG_SECURE on unless the user turned blocking off
     * AND this is the unlocked real vault AND no PIN/recovery screen
     * is showing. Safe to call from the executor thread.
     */
    private fun applyScreenshotPolicy() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { applyScreenshotPolicy() }
            return
        }
        val block = screenshotPreference().shouldBlock(
            sessionUnlocked = vaultManager.current.isUnlocked,
            decoySession = vaultManager.activeIsDecoy,
            sensitiveScreen = sensitiveScreen)
        if (block) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Reports real lock/unlock progress to the UI animation overlay.
     * [op] is "lock" or "unlock"; [phase] is "encrypt" while files are
     * being encrypted/verified, "delete" while originals are being
     * removed (which may be waiting on Android's consent dialog), and
     * "decrypt" while unlocking. Called from the executor thread.
     */
    private fun reportProgress(op: String, phase: String,
                               done: Int, total: Int) {
        mainHandler.post {
            try {
                channel?.invokeMethod("progress", mapOf(
                    "op" to op, "phase" to phase,
                    "done" to done, "total" to total))
            } catch (e: Exception) {
                // UI gone (app closing): progress is best-effort only.
            }
        }
    }

    private fun allFilesAccessGranted(): Boolean =
        Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    /**
     * True when locking may delete originals directly, with no Android
     * consent popup: the user switched auto-delete on in Settings AND
     * granted All files access. Otherwise the consent-dialog path runs.
     */
    private fun autoDeleteDirectly(): Boolean =
        AutoDelete.shouldDeleteDirectly(
            prefs().getBoolean(PREF_AUTO_DELETE, false),
            Build.VERSION.SDK_INT,
            allFilesAccessGranted())

    /**
     * Turns popup-free auto-delete on/off. Turning it on without All
     * files access opens Android's system settings page for this app;
     * the result completes in onResume with whether access was granted,
     * so the UI's auto-lock guard can stay up while the user is there.
     */
    private fun setAutoDeleteOriginals(enabled: Boolean,
                                       result: MethodChannel.Result) {
        prefs().edit().putBoolean(PREF_AUTO_DELETE, enabled).apply()
        if (!enabled || allFilesAccessGranted() ||
            Build.VERSION.SDK_INT < 30
        ) {
            result.success(mapOf(
                "enabled" to enabled,
                "allFilesAccess" to allFilesAccessGranted()))
            return
        }
        if (pendingAllFilesAccess != null) {
            result.error("BUSY", "settings already open", null)
            return
        }
        pendingAllFilesAccess = result
        try {
            startActivity(Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            try {
                startActivity(Intent(
                    Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (e2: Exception) {
                pendingAllFilesAccess = null
                result.success(mapOf(
                    "enabled" to enabled, "allFilesAccess" to false))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-apply in case the session changed while another activity
        // (video player, system settings, picker) was in front.
        if (::vaultManager.isInitialized) applyScreenshotPolicy()
        val pending = pendingAllFilesAccess
        if (pending != null) {
            pendingAllFilesAccess = null
            pending.success(mapOf(
                "enabled" to prefs().getBoolean(PREF_AUTO_DELETE, false),
                "allFilesAccess" to allFilesAccessGranted()))
        }
    }

    private fun badArgs(result: MethodChannel.Result) =
        result.error("BAD_ARGS", "missing argument", null)

    private fun runAsync(result: MethodChannel.Result, block: () -> Any?) {
        executor.execute {
            try {
                val value = block()
                mainHandler.post { result.success(value) }
            } catch (e: Exception) {
                mainHandler.post {
                    result.error("VAULT_ERROR", e.message ?: e.javaClass.simpleName, null)
                }
            }
        }
    }

    // ---- folder access (SAF tree permission) ---------------------------------
    // The user grants lasting access to a folder (DCIM/Pictures/Movies)
    // once in Settings; locking files from there then deletes the
    // verified original with no consent popup and no All files access.
    // Android 11+ cannot grant the Download folder this way, so files
    // from there keep the consent-dialog path.

    private fun folderAccessTrees(): List<String> =
        (prefs().getStringSet(PREF_FOLDER_ACCESS, emptySet()) ?: emptySet())
            .toList()

    private fun folderAccessList(): List<Map<String, String>> =
        folderAccessTrees().map { treeUri ->
            val docId = try {
                DocumentsContract.getTreeDocumentId(Uri.parse(treeUri))
            } catch (e: Exception) {
                treeUri
            }
            mapOf("uri" to treeUri, "label" to FolderAccess.treeLabel(docId))
        }

    private fun pickFolderAccess(result: MethodChannel.Result) {
        if (pendingFolderPick != null) {
            result.error("BUSY", "folder picker already open", null)
            return
        }
        pendingFolderPick = result
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_FOLDER_PICK)
    }

    private fun onFolderPickResult(resultCode: Int, data: Intent?) {
        val result = pendingFolderPick ?: return
        pendingFolderPick = null
        val uri = if (resultCode == Activity.RESULT_OK) data?.data else null
        if (uri == null) {
            result.success(mapOf("status" to "cancelled"))
            return
        }
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            val trees = folderAccessTrees().toMutableSet()
            trees.add(uri.toString())
            prefs().edit().putStringSet(PREF_FOLDER_ACCESS, trees).apply()
            val label = FolderAccess.treeLabel(
                DocumentsContract.getTreeDocumentId(uri))
            result.success(mapOf("status" to "ok", "label" to label))
        } catch (e: Exception) {
            result.success(mapOf("status" to "error"))
        }
    }

    private fun removeFolderAccess(treeUri: String): String {
        return try {
            val uri = Uri.parse(treeUri)
            try {
                contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) {
                // Grant may already be gone; removing locally is enough.
            }
            val trees = folderAccessTrees().toMutableSet()
            trees.remove(treeUri)
            prefs().edit().putStringSet(PREF_FOLDER_ACCESS, trees).apply()
            "ok"
        } catch (e: Exception) {
            "error"
        }
    }

    /**
     * Deletes one verified original through a granted folder, with no
     * popup. Works for MediaStore uris (via RELATIVE_PATH + name) and
     * for SAF document uris whose document id is a primary-storage
     * path inside a granted tree. True only when the file is gone.
     */
    private fun deleteViaFolderAccess(uri: Uri,
                                      expectedSize: Long = -1): Boolean {
        val trees = folderAccessTrees()
        if (trees.isEmpty()) return false
        return try {
            // Resolve relative path + display name.
            var relPath: String? = queryRelativePath(uri)
            var name: String? = null
            contentResolver.query(uri,
                arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(
                            OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = cursor.getString(idx)
                    }
                }
            if (relPath == null && DocumentsContract.isDocumentUri(this, uri)) {
                val docId = DocumentsContract.getDocumentId(uri)
                // Raw path, not the unlock-origin sanitiser: documents
                // also live under Android/media, MIUI and other roots
                // sanitizeRelativePath rejects (v0.6.5).
                val raw = DocumentDelete.rawPathFromDocId(docId)
                relPath = raw?.first
                if (name == null) name = raw?.second
                    ?: docId.substringAfterLast('/', "")
            }
            if (relPath == null || name.isNullOrEmpty()) return false
            for (treeUri in trees) {
                val tree = Uri.parse(treeUri)
                val treeDocId = try {
                    DocumentsContract.getTreeDocumentId(tree)
                } catch (e: Exception) {
                    continue
                }
                val docId = FolderAccess.documentIdFor(treeDocId, relPath, name)
                    ?: continue
                val docUri = DocumentsContract.buildDocumentUriUsingTree(
                    tree, docId)
                // Wrong-file guard: when the provider reports a size
                // and it is not the verified size, this is not the
                // file that was locked — never delete it.
                if (expectedSize >= 0) {
                    val reported = try {
                        contentResolver.query(docUri,
                            arrayOf(OpenableColumns.SIZE), null, null, null)
                            ?.use { cursor ->
                                if (cursor.moveToFirst() &&
                                    !cursor.isNull(0)) {
                                    cursor.getLong(0)
                                } else null
                            }
                    } catch (e: Exception) {
                        null
                    }
                    if (reported != null && reported != expectedSize) {
                        continue
                    }
                }
                val deleted = try {
                    DocumentsContract.deleteDocument(contentResolver, docUri)
                } catch (e: Exception) {
                    false
                }
                if (deleted) {
                    // Clean up the MediaStore row if this was a media uri.
                    if (uri.authority == MediaStore.AUTHORITY) {
                        try { contentResolver.delete(uri, null, null) }
                        catch (e: Exception) { /* scanner will clean up */ }
                        queryDataPath(uri)?.let { path ->
                            MediaScannerConnection.scanFile(
                                this, arrayOf(path), null, null)
                        }
                    }
                    return true
                }
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    // ---- Google Drive sync (optional, real vault only) -----------------------
    // Offline core, optional Drive sync: nothing leaves the phone until
    // the user connects Drive in Settings, and then only the encrypted
    // .aaralbak backup goes to their own Drive appDataFolder (scope
    // drive.appdata — Aaral cannot see any other Drive file). The
    // backup opens only with the 24-word recovery key. Access tokens
    // are obtained per operation via Google Identity and never stored.

    private fun driveConfigured(): Boolean =
        DriveConfig.isConfigured(prefs().getString(PREF_DRIVE_CLIENT_ID, null))

    private fun driveAction(action: String, result: MethodChannel.Result?,
                            phrase: String? = null, newPin: String? = null) {
        if (vaultManager.activeIsDecoy) {
            result?.success(mapOf("status" to "error"))
            return
        }
        if (!driveConfigured()) {
            // No OAuth Client ID yet: setup is still needed (see the
            // setup guide). Never crash, never pretend.
            result?.success(mapOf("status" to "notConfigured"))
            return
        }
        if (pendingDriveAuth != null) {
            result?.success(mapOf("status" to "busy"))
            return
        }
        pendingDriveAuth = PendingDriveAuth(result, action, phrase, newPin)
        authorizeDrive(interactive = true)
    }

    private fun authorizeDrive(interactive: Boolean) {
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(listOf(Scope(DriveConfig.SCOPE)))
            .build()
        try {
            Identity.getAuthorizationClient(this)
                .authorize(request)
                .addOnSuccessListener { authResult ->
                    val pending = pendingDriveAuth
                    if (authResult.hasResolution()) {
                        val sender = authResult.pendingIntent?.intentSender
                        if (interactive && sender != null) {
                            try {
                                startIntentSenderForResult(
                                    sender, REQUEST_DRIVE_AUTH, null, 0, 0, 0)
                            } catch (e: Exception) {
                                finishDriveAuth("error", null)
                            }
                        } else {
                            // Silent (auto) backup must never pop UI.
                            finishDriveAuth("needsSignIn", null)
                        }
                    } else {
                        val token = authResult.accessToken
                        if (token.isNullOrEmpty()) {
                            finishDriveAuth("error", null)
                        } else {
                            runDriveAction(token)
                        }
                    }
                    @Suppress("UNUSED_EXPRESSION") pending
                }
                .addOnFailureListener { e ->
                    val code = (e as? ApiException)?.statusCode
                    // 10 = DEVELOPER_ERROR: OAuth client not set up
                    // correctly in Google Cloud yet.
                    finishDriveAuth(
                        if (code == 10) "notConfigured" else "error", null)
                }
        } catch (e: Exception) {
            finishDriveAuth("error", null)
        }
    }

    private fun onDriveAuthResult(resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            finishDriveAuth("cancelled", null)
            return
        }
        try {
            val authResult = Identity.getAuthorizationClient(this)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (token.isNullOrEmpty()) finishDriveAuth("error", null)
            else runDriveAction(token)
        } catch (e: Exception) {
            val code = (e as? ApiException)?.statusCode
            finishDriveAuth(if (code == 10) "notConfigured" else "error", null)
        }
    }

    private fun finishDriveAuth(status: String,
                                extra: Map<String, Any?>?) {
        val pending = pendingDriveAuth ?: return
        pendingDriveAuth = null
        if (status == "notConfigured") {
            // Forget a stored Client ID that Google rejected, so the
            // next Connect attempt asks for it again (typo recovery).
            prefs().edit().remove(PREF_DRIVE_CLIENT_ID).apply()
        }
        val map = mutableMapOf<String, Any?>("status" to status)
        if (extra != null) map.putAll(extra)
        mainHandler.post { pending.result?.success(map) }
    }

    private fun runDriveAction(token: String) {
        val pending = pendingDriveAuth ?: return
        executor.execute {
            val client = DriveClient(token)
            try {
                // Learn which Google account this is (v0.6.1) so
                // Settings can show it. Best-effort/display-only:
                // a failure here never blocks the backup itself.
                try {
                    client.accountEmail()?.let { email ->
                        prefs().edit()
                            .putString(PREF_DRIVE_EMAIL, email).apply()
                    }
                } catch (e: Exception) { /* keep previous email */ }
                when (pending.action) {
                    "connect" -> {
                        val existing = client.findBackup()
                        prefs().edit()
                            .putBoolean(PREF_DRIVE_CONNECTED, true)
                            .apply()
                        if (existing != null) {
                            prefs().edit()
                                .putString(PREF_DRIVE_FILE_ID, existing.id)
                                .apply()
                        }
                        finishDriveAuth("ok", mapOf(
                            "hasBackup" to (existing != null),
                            "accountEmail" to prefs().getString(
                                PREF_DRIVE_EMAIL, null),
                            "modifiedTime" to existing?.modifiedTime))
                    }
                    "backup" -> {
                        val status = driveUploadBackup(client)
                        finishDriveAuth(status, mapOf(
                            "accountEmail" to prefs().getString(
                                PREF_DRIVE_EMAIL, null),
                            "lastBackupMs" to prefs().getLong(
                                PREF_DRIVE_LAST_BACKUP, 0L)))
                    }
                    "restore" -> {
                        val status = driveRestoreBackup(
                            client, pending.phrase ?: "",
                            pending.newPin ?: "")
                        finishDriveAuth(status, null)
                    }
                    "delete" -> {
                        val existing = client.findBackup()
                        if (existing != null) client.deleteBackup(existing.id)
                        prefs().edit()
                            .remove(PREF_DRIVE_FILE_ID)
                            .remove(PREF_DRIVE_LAST_BACKUP)
                            .apply()
                        finishDriveAuth("ok", null)
                    }
                    else -> finishDriveAuth("error", null)
                }
            } catch (e: DriveClient.DriveException) {
                finishDriveAuth(
                    if (e.httpCode == 401 || e.httpCode == 403)
                        "needsSignIn" else "error", null)
            } catch (e: Exception) {
                finishDriveAuth("error", null)
            }
        }
    }

    /**
     * Exports the encrypted backup to a temp file and uploads it.
     * Runs on the executor. Returns a status string.
     */
    private fun driveUploadBackup(client: DriveClient): String {
        if (vaultManager.activeIsDecoy || !vaultManager.real.isUnlocked) {
            return "locked"
        }
        if (!vaultManager.real.hasRecoverySlot()) return "noRecovery"
        val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
        val tmp = File(tmpDir, "drive-backup.aaralbak")
        return try {
            tmp.outputStream().use { out -> vaultManager.exportBackup(out) }
            val existingId = prefs().getString(PREF_DRIVE_FILE_ID, null)
                ?: client.findBackup()?.id
            val id = try {
                client.uploadBackup(tmp, existingId)
            } catch (e: DriveClient.DriveException) {
                if (e.httpCode == 404 && existingId != null) {
                    // Stale file id (deleted elsewhere): create fresh.
                    client.uploadBackup(tmp, null)
                } else throw e
            }
            prefs().edit()
                .putBoolean(PREF_DRIVE_CONNECTED, true)
                .putString(PREF_DRIVE_FILE_ID, id)
                .putLong(PREF_DRIVE_LAST_BACKUP, System.currentTimeMillis())
                .putBoolean(PREF_DRIVE_PENDING, false)
                .apply()
            "ok"
        } catch (e: DriveClient.DriveException) {
            throw e
        } catch (e: Exception) {
            "error"
        } finally {
            tmp.delete()
        }
    }

    private fun driveRestoreBackup(client: DriveClient, phrase: String,
                                   newPin: String): String {
        val existing = client.findBackup() ?: return "noBackup"
        val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
        val tmp = File(tmpDir, "drive-restore.aaralbak")
        return try {
            client.downloadBackup(existing.id, tmp)
            val status = tmp.inputStream().use { input ->
                vaultManager.restoreBackup(
                    input, RecoveryPhrase.normalize(phrase),
                    newPin.toCharArray())
            }
            if (status == "ok") {
                prefs().edit()
                    .putBoolean(PREF_DRIVE_CONNECTED, true)
                    .putString(PREF_DRIVE_FILE_ID, existing.id)
                    .apply()
            }
            status
        } catch (e: DriveClient.DriveException) {
            throw e
        } catch (e: Exception) {
            "error"
        } finally {
            tmp.delete()
        }
    }

    /**
     * Schedules an automatic Drive backup after the vault changes
     * (lock/unlock/delete), debounced so a batch of changes uploads
     * once. No-op unless Drive is connected. If the vault locks or
     * Google needs interaction, the backup stays pending and is
     * retried after the next unlock — it never pops sign-in UI by
     * itself.
     */
    private fun scheduleCloudBackups() {
        if (vaultManager.activeIsDecoy) return
        if (prefs().getBoolean(PREF_DRIVE_CONNECTED, false)) {
            prefs().edit().putBoolean(PREF_DRIVE_PENDING, true).apply()
            driveBackupRunnable?.let { driveHandler.removeCallbacks(it) }
            val runnable = Runnable { runAutoDriveBackup() }
            driveBackupRunnable = runnable
            driveHandler.postDelayed(runnable, 20_000)
        }
        if (telegram.isConnected) {
            prefs().edit()
                .putBoolean(TelegramBackup.PREF_PENDING, true).apply()
            telegramBackupRunnable?.let {
                driveHandler.removeCallbacks(it)
            }
            val runnable = Runnable { runAutoTelegramBackup() }
            telegramBackupRunnable = runnable
            driveHandler.postDelayed(runnable, 20_000)
        }
    }

    private fun runAutoTelegramBackup() {
        if (!telegram.isConnected) return
        if (!prefs().getBoolean(TelegramBackup.PREF_PENDING, false)) {
            return
        }
        if (vaultManager.activeIsDecoy || !vaultManager.real.isUnlocked) {
            return // stays pending; retried after next unlock
        }
        if (!vaultManager.real.hasRecoverySlot()) return
        telegramExecutor.execute {
            val status = telegramUploadBackup()
            if (status == "ok") {
                prefs().edit()
                    .putBoolean(TelegramBackup.PREF_PENDING, false)
                    .apply()
            }
        }
    }

    // ---- Telegram backup (optional, real vault only) -----------------------
    // Second optional backup medium beside Google Drive; the user may
    // use either or both. The same encrypted .aaralbak goes to a
    // private channel in the user's own Telegram account. Telegram
    // cannot read it (recovery key required), but losing the Telegram
    // account loses this copy — the UI and guide say so plainly.

    /** Cached Telegram profile photo path, only while the file exists. */
    private fun telegramPhotoPath(): String? =
        telegram.profile?.photoPath?.takeIf { File(it).isFile }

    private fun telegramStateMap(status: String,
                                 stage: String = telegram.stage):
        Map<String, Any?> =
        mapOf(
            "status" to status,
            "stage" to stage,
            "configured" to telegram.hasCredentials(),
            "connected" to telegram.isConnected,
            "accountName" to telegram.profile?.name,
            "accountUsername" to telegram.profile?.username,
            "accountPhone" to telegram.profile?.phone,
            "accountPhotoPath" to telegramPhotoPath(),
            "lastBackupMs" to telegram.lastBackupMs(),
            // Login-code delivery details (v0.6.4): where Telegram
            // sent the code, the next method, and the resend
            // countdown. Null in a decoy session, like everything
            // Telegram here.
            "codePhone" to if (vaultManager.activeIsDecoy) null
                else telegram.codeInfo?.phone,
            "codeType" to if (vaultManager.activeIsDecoy) null
                else telegram.codeInfo?.type,
            "codeNextType" to if (vaultManager.activeIsDecoy) null
                else telegram.codeInfo?.nextType,
            "codeTimeoutSec" to if (vaultManager.activeIsDecoy) 0
                else telegram.codeInfo?.remainingSec() ?: 0,
            "codeLength" to if (vaultManager.activeIsDecoy) 0
                else telegram.codeInfo?.length ?: 0,
            "codeExtra" to if (vaultManager.activeIsDecoy) null
                else telegram.codeInfo?.extra,
            "passwordHint" to if (vaultManager.activeIsDecoy) null
                else telegram.passwordHint,
            "passwordRecoveryPattern" to
                if (vaultManager.activeIsDecoy) null
                else telegram.passwordRecoveryPattern,
            "error" to telegram.lastError)

    private fun telegramStatus(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        // Non-blocking (v0.6.3): kick TDLib off and report the
        // current stage at once; the UI polls until it settles or
        // its own timeout shows an error with Retry. Blocking here
        // is what made "Checking..." stick and Continue login
        // queue silently behind it.
        telegramExecutor.execute {
            val stage = telegram.startAsync()
            if (stage == TelegramBackup.STAGE_READY &&
                telegram.profile == null) {
                Thread { telegram.refreshProfile() }.start()
            }
            mainHandler.post {
                result.success(telegramStateMap(
                    if (stage == TelegramBackup.STAGE_READY) "ok"
                    else stage, stage))
            }
        }
    }

    private fun telegramConnect(apiId: String?, apiHash: String?,
                                result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            if (!apiId.isNullOrBlank() || !apiHash.isNullOrBlank()) {
                if (!telegram.saveCredentials(
                        apiId ?: "", apiHash ?: "")) {
                    mainHandler.post {
                        result.success(telegramStateMap("badCredentials"))
                    }
                    return@execute
                }
            }
            val stage = telegram.ensureStarted()
            if (stage == TelegramBackup.STAGE_READY) {
                telegram.refreshProfile()
            }
            mainHandler.post {
                result.success(telegramStateMap(
                    if (stage == TelegramBackup.STAGE_READY) "ok"
                    else stage, stage))
            }
        }
    }

    private fun telegramSubmit(result: MethodChannel.Result,
                               action: () -> String) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            val stage = try {
                action()
            } catch (e: Exception) {
                TelegramBackup.STAGE_ERROR
            }
            if (stage == TelegramBackup.STAGE_READY) {
                telegram.refreshProfile()
            }
            mainHandler.post {
                result.success(telegramStateMap(
                    if (stage == TelegramBackup.STAGE_READY) "ok"
                    else stage, stage))
            }
        }
    }

    private fun telegramDisconnect(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            telegram.disconnect()
            prefs().edit()
                .putBoolean(TelegramBackup.PREF_PENDING, false).apply()
            mainHandler.post {
                result.success(telegramStateMap("ok"))
            }
        }
    }

    /** Exports the encrypted backup to a temp file and uploads it. */
    private fun telegramUploadBackup(): String {
        if (vaultManager.activeIsDecoy || !vaultManager.real.isUnlocked) {
            return "locked"
        }
        if (!vaultManager.real.hasRecoverySlot()) return "noRecovery"
        val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
        val tmp = File(tmpDir, "telegram-backup.aaralbak")
        return try {
            tmp.outputStream().use { out ->
                vaultManager.exportBackup(out)
            }
            telegram.uploadBackup(tmp)
        } catch (e: Exception) {
            "error"
        } finally {
            tmp.delete()
        }
    }

    private fun telegramBackupNow(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            val status = telegramUploadBackup()
            if (status == "ok") {
                prefs().edit()
                    .putBoolean(TelegramBackup.PREF_PENDING, false)
                    .apply()
            }
            mainHandler.post {
                result.success(telegramStateMap(status))
            }
        }
    }

    private fun telegramDeleteBackup(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            val status = telegram.deleteBackups()
            mainHandler.post {
                result.success(telegramStateMap(status))
            }
        }
    }

    private fun telegramRestore(phrase: String, newPin: String,
                                result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            result.success(mapOf("status" to "error"))
            return
        }
        telegramExecutor.execute {
            val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
            val tmp = File(tmpDir, "telegram-restore.aaralbak")
            val status = try {
                val download = telegram.downloadLatestBackup(tmp)
                if (download != "ok") download
                else tmp.inputStream().use { input ->
                    vaultManager.restoreBackup(
                        input, RecoveryPhrase.normalize(phrase),
                        newPin.toCharArray())
                }
            } catch (e: Exception) {
                "error"
            } finally {
                tmp.delete()
            }
            mainHandler.post {
                result.success(telegramStateMap(status))
            }
        }
    }

    private fun runAutoDriveBackup() {
        if (!prefs().getBoolean(PREF_DRIVE_CONNECTED, false)) return
        if (!prefs().getBoolean(PREF_DRIVE_PENDING, false)) return
        if (vaultManager.activeIsDecoy || !vaultManager.real.isUnlocked) {
            return // stays pending; retried after next unlock
        }
        if (!vaultManager.real.hasRecoverySlot()) return
        if (pendingDriveAuth != null) {
            scheduleCloudBackups()
            return
        }
        pendingDriveAuth = PendingDriveAuth(null, "backup")
        authorizeDrive(interactive = false)
    }

    // ---- import --------------------------------------------------------------

    private fun pickAndImport(kind: String, albumId: String?,
                              result: MethodChannel.Result) {
        if (pendingPick != null) {
            result.error("BUSY", "picker already open", null)
            return
        }
        pendingPick = PendingPick(result, albumId, kind)
        val intent = when {
            kind == "file" -> Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addCategory(Intent.CATEGORY_OPENABLE)
                // Write + persistable access lets us delete the original
                // after locking and recreate it in the same folder on
                // unlock. Providers that cannot grant it simply refuse;
                // the user is then told to delete the original manually.
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            Build.VERSION.SDK_INT >= 33 -> {
                // System Photo Picker: no permission needed, user grants
                // access to exactly the photos they select.
                Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                    type = "image/*"
                    putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, MAX_PICK)
                }
            }
            else -> Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addCategory(Intent.CATEGORY_OPENABLE)
            }
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_PICK)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_PICK -> onPickResult(resultCode, data)
            REQUEST_EXPORT -> onExportResult(resultCode, data)
            REQUEST_DELETE_ORIGINALS -> onDeleteOriginalsResult(resultCode)
            REQUEST_BACKUP_EXPORT -> onBackupExportResult(resultCode, data)
            REQUEST_BACKUP_IMPORT -> onBackupImportResult(resultCode, data)
            REQUEST_FOLDER_PICK -> onFolderPickResult(resultCode, data)
            REQUEST_DRIVE_AUTH -> onDriveAuthResult(resultCode, data)
            REQUEST_VIDEO_PLAYER -> {
                // Player closed (close button or system back): only
                // now complete the playMedia call, which drops the
                // Dart auto-lock guard. Returning to the grid must
                // not lock the vault.
                val pending = pendingVideoPlayer
                pendingVideoPlayer = null
                // A decode/playback failure in the player is
                // reported to Dart (v0.6.6) so the UI can say the
                // file could not be played instead of the player
                // closing silently.
                val playbackError = data?.getBooleanExtra(
                    VideoPlayerActivity.EXTRA_PLAYBACK_ERROR, false)
                    ?: false
                pending?.success(mapOf("status" to
                    if (playbackError) "playbackError" else "ok"))
            }
            REQUEST_SHARE -> {
                // Share sheet closed; result code is unreliable for
                // choosers, so always report ok (as before). Completing
                // only now keeps the Dart auto-lock guard up while the
                // sheet is open — same fix as the video player.
                val pending = pendingShare
                pendingShare = null
                pending?.success(mapOf("status" to "ok"))
            }
        }
    }

    private fun onPickResult(resultCode: Int, data: Intent?) {
        val pending = pendingPick ?: return
        pendingPick = null
        val uris = mutableListOf<Uri>()
        if (resultCode == Activity.RESULT_OK && data != null) {
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            }
            if (uris.isEmpty()) data.data?.let { uris.add(it) }
        }
        if (uris.isEmpty()) {
            pending.result.success(
                mapOf("imported" to 0, "failed" to 0, "deleteStatus" to "none"))
            return
        }
        // The picker's grant flags say whether write/persistable
        // access was actually offered; HyperOS often offers read
        // only, which is exactly why document originals survived.
        val grantFlags = data?.flags ?: 0
        executor.execute {
            var imported = 0
            var failed = 0
            val verifiedUris = mutableListOf<Uri>()
            val verifiedDocs = mutableListOf<Pair<Uri, Long>>()
            reportProgress("lock", "encrypt", 0, uris.size)
            for ((index, uri) in uris.withIndex()) {
                // Only originals whose encrypted copy verified byte-for-byte
                // (SHA-256) are ever offered for deletion. A failed
                // verify returns -1 and the original is never touched.
                val verifiedSize =
                    importOneVerified(uri, pending.albumId, grantFlags)
                if (verifiedSize >= 0) {
                    imported++
                    verifiedUris.add(uri)
                    verifiedDocs.add(uri to verifiedSize)
                } else {
                    failed++
                }
                reportProgress("lock", "encrypt", index + 1, uris.size)
            }
            if (pending.kind == "photo" && imported > 0) {
                val mediaUris = verifiedUris.mapNotNull { resolveMediaUri(it) }
                offerDeleteOriginals(
                    mediaUris, pending.result, imported, failed,
                    unresolved = verifiedUris.size - mediaUris.size)
            } else if (pending.kind == "file" && imported > 0) {
                // Async: may show the explanation dialog and/or
                // Android's consent popup, like photos do (v0.6.5).
                deleteDocuments(verifiedDocs, grantFlags,
                    pending.result, imported, failed)
            } else {
                mainHandler.post {
                    pending.result.success(mapOf(
                        "imported" to imported, "failed" to failed,
                        "deleteStatus" to "none"))
                }
            }
        }
    }

    /**
     * Maps a picker/SAF uri to a MediaStore uri that createDeleteRequest
     * accepts, or null if it cannot be resolved (then the user deletes the
     * original manually).
     */
    private fun resolveMediaUri(uri: Uri): Uri? {
        return try {
            when {
                uri.authority == MediaStore.AUTHORITY -> {
                    val segments = uri.pathSegments
                    // Photo Picker: content://media/picker/<user>/.../media/<id>
                    // The trailing id is the MediaStore id of the photo.
                    if (segments.contains("picker")) {
                        val id = segments.lastOrNull()?.toLongOrNull() ?: return null
                        val candidate = ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        // Verify the row exists before asking to delete it.
                        contentResolver.query(candidate,
                            arrayOf(MediaStore.Images.Media._ID), null, null, null)
                            ?.use { if (it.moveToFirst()) candidate else null }
                    } else uri
                }
                uri.authority == "com.android.providers.media.documents" -> {
                    val docId = DocumentsContract.getDocumentId(uri)
                    val id = docId.substringAfter(':', "").toLongOrNull()
                        ?: return null
                    ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Asks Android to delete the gallery originals whose encrypted copies
     * have already been verified. Android always shows its own consent
     * dialog (API 30+ createDeleteRequest; API 29 recoverable-security
     * dialog) — Aaral can never delete silently. Runs on the executor.
     *
     * deleteStatus: deleted | partial | declined | unsupported | none
     */
    private fun offerDeleteOriginals(mediaUris: List<Uri>,
                                     result: MethodChannel.Result,
                                     imported: Int, failed: Int,
                                     unresolved: Int = 0) {
        var alreadyDeleted = 0
        fun finish(status: String) {
            // Files already removed via folder access make any later
            // "kept/declined/unsupported" a partial success, honestly.
            val mapped = if (alreadyDeleted > 0 &&
                status in setOf("kept", "declined", "unsupported")
            ) "partial" else status
            if (imported > 0) scheduleCloudBackups()
            mainHandler.post {
                result.success(mapOf(
                    "imported" to imported, "failed" to failed,
                    "deleteStatus" to mapped))
            }
        }
        if (mediaUris.isEmpty()) {
            finish(if (imported > 0) "unsupported" else "none")
            return
        }
        reportProgress("lock", "delete", imported, imported + failed)
        // Folder access first: originals inside a folder the user
        // granted in Settings are deleted with no popup at all and
        // without All files access. Only verified copies reach here.
        val remaining = mutableListOf<Uri>()
        for (uri in mediaUris) {
            if (deleteViaFolderAccess(uri)) alreadyDeleted++
            else remaining.add(uri)
        }
        if (remaining.isEmpty()) {
            finish(if (unresolved > 0) "partial" else "deleted")
            return
        }
        if (autoDeleteDirectly()) {
            // User enabled auto-delete and granted All files access:
            // delete the verified originals directly, no consent popup.
            var deleted = alreadyDeleted
            for (uri in remaining) {
                if (deleteMediaDirectly(uri)) deleted++
            }
            finish(AutoDelete.statusFor(deleted, mediaUris.size, unresolved))
            return
        }
        // Before Android's own "Allow delete?" popup, the app shows its
        // own English explanation ("Permission needed to lock your
        // files") with Continue / Keep originals. Keeping originals is
        // reported back clearly; it is never a silent copy.
        askConfirmDeleteOriginals(remaining.size, "consent") { yes ->
            if (yes) {
                executor.execute {
                    proceedDeleteConsent(remaining, result, imported,
                        failed, unresolved, alreadyDeleted)
                }
            } else {
                finish("kept")
            }
        }
    }

    /**
     * Aaral's own English explanation before originals are removed,
     * with Continue / Keep originals. [mode] is "consent" (Android's
     * own delete popup follows) or "allFiles" (All files access is
     * granted but the auto-delete switch is off, so this dialog IS
     * the consent for using it — the switch is never bypassed
     * silently). If the UI channel is gone, "consent" may still
     * proceed because Android's popup asks again, but "allFiles"
     * must not: no explanation shown means no delete.
     */
    private fun askConfirmDeleteOriginals(count: Int, mode: String,
                                          onAnswer: (Boolean) -> Unit) {
        mainHandler.post {
            val ch = channel
            if (ch == null) {
                onAnswer(mode == "consent")
                return@post
            }
            ch.invokeMethod(
                "confirmDeleteOriginals",
                mapOf("count" to count, "mode" to mode),
                object : MethodChannel.Result {
                    override fun success(reply: Any?) {
                        onAnswer(reply == true)
                    }
                    override fun error(code: String, message: String?,
                                       details: Any?) {
                        onAnswer(mode == "consent")
                    }
                    override fun notImplemented() {
                        onAnswer(mode == "consent")
                    }
                })
        }
    }

    /** Android consent-dialog delete path (see offerDeleteOriginals). */
    private fun proceedDeleteConsent(mediaUris: List<Uri>,
                                     result: MethodChannel.Result,
                                     imported: Int, failed: Int,
                                     unresolved: Int,
                                     alreadyDeleted: Int = 0) {
        fun finish(status: String) {
            val mapped = if (alreadyDeleted > 0 &&
                status in setOf("kept", "declined", "unsupported")
            ) "partial" else status
            if (imported > 0) scheduleCloudBackups()
            mainHandler.post {
                result.success(mapOf(
                    "imported" to imported, "failed" to failed,
                    "deleteStatus" to mapped))
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            mainHandler.post {
                try {
                    val pendingIntent: PendingIntent =
                        MediaStore.createDeleteRequest(contentResolver, mediaUris)
                    pendingDelete =
                        PendingDelete(result, imported, failed, unresolved,
                            alreadyDeleted)
                    startIntentSenderForResult(
                        pendingIntent.intentSender, REQUEST_DELETE_ORIGINALS,
                        null, 0, 0, 0)
                } catch (e: Exception) {
                    pendingDelete = null
                    finish("unsupported")
                }
            }
            return
        }
        // API 26–29: try a direct delete; on API 29 items owned by other
        // apps raise RecoverableSecurityException carrying a consent dialog.
        var deleted = 0
        var recoverable: RecoverableSecurityException? = null
        for (uri in mediaUris) {
            try {
                if (contentResolver.delete(uri, null, null) > 0) deleted++
            } catch (e: RecoverableSecurityException) {
                if (recoverable == null) recoverable = e
            } catch (e: Exception) {
                // Leave it; reported as unsupported/partial below.
            }
        }
        val rec = recoverable
        if (rec != null && Build.VERSION.SDK_INT >= 29) {
            mainHandler.post {
                try {
                    pendingDelete = PendingDelete(
                        result, imported, failed,
                        unresolved + (mediaUris.size - deleted - 1))
                    startIntentSenderForResult(
                        rec.userAction.actionIntent.intentSender,
                        REQUEST_DELETE_ORIGINALS, null, 0, 0, 0)
                } catch (e: Exception) {
                    pendingDelete = null
                    finish(if (deleted > 0) "partial" else "unsupported")
                }
            }
        } else {
            finish(when {
                deleted == mediaUris.size && unresolved == 0 -> "deleted"
                deleted > 0 -> "partial"
                else -> "unsupported"
            })
        }
    }

    /**
     * Deletes one verified gallery original without any consent popup.
     * Only called when the user enabled auto-delete AND granted All
     * files access. Removes the file itself, then its MediaStore row
     * (or asks the media scanner to clean the row up). Returns true
     * only when the file is actually gone.
     */
    private fun deleteMediaDirectly(uri: Uri): Boolean {
        var fileGone = false
        try {
            val path = queryDataPath(uri)
            if (path != null) {
                val file = File(path)
                fileGone = !file.exists() || file.delete()
                if (fileGone) {
                    MediaScannerConnection.scanFile(
                        this, arrayOf(path), null, null)
                }
            }
        } catch (e: Exception) {
            // Fall through to the MediaStore delete below.
        }
        var rowGone = false
        try {
            rowGone = contentResolver.delete(uri, null, null) > 0
        } catch (e: Exception) {
            // Row may linger until the scanner runs; the file check
            // below is what decides success.
        }
        if (fileGone) return true
        // No DATA path (or file delete failed): trust the row delete
        // only if the row is really gone afterwards.
        return rowGone && !mediaRowExists(uri)
    }

    private fun mediaRowExists(uri: Uri): Boolean = try {
        contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID),
            null, null, null)?.use { it.moveToFirst() } ?: false
    } catch (e: Exception) {
        false
    }

    @Suppress("DEPRECATION")
    private fun queryDataPath(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA),
            null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    /** One verified document original awaiting deletion. */
    private class PendingDocumentDelete(
        val uri: Uri,
        val identity: DocumentDelete.Identity
    )

    /**
     * Takes whatever persistable grant the picker actually offered.
     * Asking for read+write when only read was offered throws and
     * takes NOTHING (the old behaviour), losing even the read grant
     * unlock relies on; on HyperOS the picker often offers read
     * only. Best effort, widest first.
     */
    private fun takePersistableBestEffort(uri: Uri, offeredFlags: Int) {
        if (!DocumentsContract.isDocumentUri(this, uri)) return
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val wanted = offeredFlags and (read or write)
        val attempts = listOf(wanted, write, read, read or write)
            .filter { it != 0 }.distinct()
        for (flags in attempts) {
            try {
                contentResolver.takePersistableUriPermission(uri, flags)
                return
            } catch (e: Exception) {
                // Not offered; try the next narrower grant.
            }
        }
    }

    /**
     * Identity of a verified original, captured BEFORE any delete
     * attempt (afterwards the provider may no longer answer). The
     * size is the verified plaintext size, not whatever the
     * provider claims.
     */
    private fun documentIdentity(uri: Uri, verifiedSize: Long):
        DocumentDelete.Identity {
        var name: String? = null
        var queriedSize = -1L
        try {
            contentResolver.query(uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        queriedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        } catch (e: Exception) {
            // Provider will not say; docId below may still identify it.
        }
        var relPath: String? = null
        if (DocumentsContract.isDocumentUri(this, uri)) {
            try {
                val raw = DocumentDelete.rawPathFromDocId(
                    DocumentsContract.getDocumentId(uri))
                if (raw != null) {
                    relPath = raw.first
                    if (name.isNullOrEmpty()) name = raw.second
                }
            } catch (e: Exception) {
                // Not a document uri after all.
            }
        }
        if (relPath == null) relPath = queryRelativePath(uri)
        return DocumentDelete.Identity(
            relativePath = relPath,
            displayName = name,
            size = if (verifiedSize >= 0) verifiedSize else queriedSize)
    }

    /** True when the identity names a real primary-storage path. */
    private fun hasKnownPath(identity: DocumentDelete.Identity): Boolean {
        DocumentDelete.normalizeRelativePath(identity.relativePath)
            ?: return false
        val name = identity.displayName?.trim().orEmpty()
        return name.isNotEmpty() && !name.contains('/') &&
            !name.contains('\\') && name != "." && name != ".." &&
            identity.size >= 0
    }

    @Suppress("DEPRECATION")
    private fun documentFile(identity: DocumentDelete.Identity): File? {
        if (!hasKnownPath(identity)) return null
        val rel = DocumentDelete.normalizeRelativePath(
            identity.relativePath) ?: return null
        val name = identity.displayName!!.trim()
        val root = Environment.getExternalStorageDirectory()
        return if (rel.isEmpty()) File(root, name) else File(root, "$rel/$name")
    }

    /**
     * Deletes one verified document by path (All files access path).
     * Refuses when the file at that path is not exactly the verified
     * size — a same-named different file must never be removed.
     * True only when the file is actually gone. Callers gate this
     * behind the auto-delete switch or an explicit explanation
     * dialog; it is never called silently with the switch off.
     */
    private fun deleteDocumentByPath(
        identity: DocumentDelete.Identity
    ): Boolean {
        return try {
            val file = documentFile(identity) ?: return false
            if (!file.exists()) {
                // Not proof of deletion: the identity path may not
                // be the file's real path (virtual provider), and
                // claiming "deleted" while the original sits
                // elsewhere is exactly the silent failure v0.6.5
                // fixes. Let the consent/manual paths report it.
                return false
            }
            if (!file.isFile || file.length() != identity.size) {
                return false
            }
            val gone = file.delete() && !file.exists()
            if (gone) {
                MediaScannerConnection.scanFile(
                    this, arrayOf(file.absolutePath), null, null)
            }
            gone
        } catch (e: Exception) {
            false
        }
    }

    /** Asks the media scanner to drop the row of a deleted original. */
    private fun scanKnownPath(identity: DocumentDelete.Identity) {
        try {
            documentFile(identity)?.let { file ->
                MediaScannerConnection.scanFile(
                    this, arrayOf(file.absolutePath), null, null)
            }
        } catch (e: Exception) {
            // Scanner cleanup is best-effort; the file is already gone.
        }
    }

    /**
     * Finds the MediaStore row provably identical to a verified
     * document (RELATIVE_PATH + DISPLAY_NAME + SIZE all matching,
     * unambiguous), across Downloads / Images / Video / Audio /
     * Files, so Android's consent popup can delete it like a photo.
     * Null when no row matches or the match is ambiguous — a wrong
     * file is never offered. Without a media permission Android may
     * only show Aaral its own rows, so this can legitimately find
     * nothing; the caller then reports manual deletion honestly.
     */
    private fun findDocumentMediaUri(
        uri: Uri, identity: DocumentDelete.Identity
    ): Uri? {
        if (!hasKnownPath(identity)) return null
        val collections = mutableListOf<Pair<String, Uri>>()
        if (Build.VERSION.SDK_INT >= 29) {
            collections.add("downloads" to MediaStore.Downloads
                .getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY))
        }
        collections.add("images" to
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        collections.add("video" to
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        collections.add("audio" to
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        collections.add("files" to
            MediaStore.Files.getContentUri("external"))
        val collectionByLabel = collections.toMap()

        val rows = mutableListOf<DocumentDelete.Row>()

        // A media-documents / MediaStore uri already names a row;
        // still verify it against the identity before trusting it.
        val direct = directMediaRowUri(uri, collectionByLabel)
        if (direct != null) {
            queryMediaRow(direct.first, direct.second)?.let { rows.add(it) }
        }

        val projection = if (Build.VERSION.SDK_INT >= 29) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATA)
        }
        for ((label, collection) in collections) {
            try {
                contentResolver.query(
                    collection, projection,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
                        "${MediaStore.MediaColumns.SIZE} = ?",
                    arrayOf(identity.displayName!!.trim(),
                        identity.size.toString()),
                    null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(
                        MediaStore.MediaColumns._ID)
                    val nameIdx = cursor.getColumnIndex(
                        MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(
                        MediaStore.MediaColumns.SIZE)
                    val pathIdx = cursor.getColumnIndex(
                        if (Build.VERSION.SDK_INT >= 29) {
                            MediaStore.MediaColumns.RELATIVE_PATH
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.MediaColumns.DATA
                        })
                    while (cursor.moveToNext()) {
                        rows.add(DocumentDelete.Row(
                            id = cursor.getLong(idIdx),
                            collection = label,
                            relativePath = if (pathIdx >= 0) {
                                relativePathFromRowValue(
                                    cursor.getString(pathIdx))
                            } else null,
                            displayName = if (nameIdx >= 0) {
                                cursor.getString(nameIdx)
                            } else null,
                            size = if (sizeIdx >= 0 &&
                                !cursor.isNull(sizeIdx)) {
                                cursor.getLong(sizeIdx)
                            } else -1L))
                    }
                }
            } catch (e: Exception) {
                // No permission for this collection / provider quirk:
                // other collections may still answer.
            }
        }
        val matched = DocumentDelete.matchRow(identity, rows)
            ?: return null
        val collection = collectionByLabel[matched.collection]
            ?: return null
        return ContentUris.withAppendedId(collection, matched.id)
    }

    /** (collection label, row uri) when [uri] already names a row. */
    private fun directMediaRowUri(
        uri: Uri, collectionByLabel: Map<String, Uri>
    ): Pair<String, Uri>? {
        return try {
            when {
                uri.authority == MediaStore.AUTHORITY -> {
                    val label = when {
                        uri.pathSegments.contains("downloads") ->
                            "downloads"
                        uri.pathSegments.contains("images") -> "images"
                        uri.pathSegments.contains("video") -> "video"
                        uri.pathSegments.contains("audio") -> "audio"
                        else -> "files"
                    }
                    if (collectionByLabel.containsKey(label)) {
                        label to uri
                    } else null
                }
                uri.authority ==
                    "com.android.providers.media.documents" -> {
                    val docId = DocumentsContract.getDocumentId(uri)
                    val id = docId.substringAfter(':', "")
                        .toLongOrNull() ?: return null
                    val label = when (docId.substringBefore(':', "")) {
                        "image" -> "images"
                        "video" -> "video"
                        "audio" -> "audio"
                        "download", "downloads" -> "downloads"
                        "document" -> "files"
                        else -> return null
                    }
                    val collection = collectionByLabel[label]
                        ?: return null
                    label to ContentUris.withAppendedId(collection, id)
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Reads one MediaStore row as a DocumentDelete.Row, or null. */
    private fun queryMediaRow(label: String, rowUri: Uri):
        DocumentDelete.Row? {
        return try {
            val pathColumn = if (Build.VERSION.SDK_INT >= 29) {
                MediaStore.MediaColumns.RELATIVE_PATH
            } else {
                @Suppress("DEPRECATION")
                MediaStore.MediaColumns.DATA
            }
            contentResolver.query(rowUri,
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.SIZE,
                    pathColumn),
                null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val idIdx = cursor.getColumnIndex(
                    MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(
                    MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(
                    MediaStore.MediaColumns.SIZE)
                val pathIdx = cursor.getColumnIndex(pathColumn)
                DocumentDelete.Row(
                    id = if (idIdx >= 0) cursor.getLong(idIdx) else -1L,
                    collection = label,
                    relativePath = if (pathIdx >= 0) {
                        relativePathFromRowValue(cursor.getString(pathIdx))
                    } else null,
                    displayName = if (nameIdx >= 0) {
                        cursor.getString(nameIdx)
                    } else null,
                    size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        cursor.getLong(sizeIdx)
                    } else -1L)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * RELATIVE_PATH from a row value: API 29+ values already are
     * relative ("Download/"); pre-29 DATA values are absolute paths
     * whose folder under primary storage is the relative path.
     */
    @Suppress("DEPRECATION")
    private fun relativePathFromRowValue(value: String?): String? {
        if (value == null) return null
        if (Build.VERSION.SDK_INT >= 29) return value
        val root = Environment.getExternalStorageDirectory().absolutePath
        if (!value.startsWith("$root/")) return null
        val rel = value.removePrefix("$root/")
        return rel.substringBeforeLast('/', "")
    }

    /**
     * Deletes DOCUMENT originals (locked from the file picker) after
     * their encrypted copies verified byte-for-byte, trying every
     * legitimate path in order (see DocumentDelete): granted folder
     * access, SAF deleteDocument with the picker's write grant, All
     * files access path delete (silently only when the auto-delete
     * switch is on; with the switch off, only after Aaral's English
     * explanation dialog), then the MediaStore batch consent popup
     * behind the same explanation photos get. Anything still left
     * is reported honestly (partial / kept / declined / unsupported)
     * so the UI can say the original is still in the file manager
     * and must be deleted manually, Trash included. Runs on the
     * executor; completes [result] exactly once. Same behaviour in
     * the decoy vault: this only ever touches the originals the
     * user just locked.
     */
    private fun deleteDocuments(
        verified: List<Pair<Uri, Long>>,
        grantFlags: Int,
        result: MethodChannel.Result,
        imported: Int,
        failed: Int
    ) {
        reportProgress("lock", "delete", imported, imported + failed)
        val total = verified.size
        var deleted = 0
        val remaining = mutableListOf<PendingDocumentDelete>()
        for ((uri, verifiedSize) in verified) {
            val identity = documentIdentity(uri, verifiedSize)
            // (a) Granted folder access: no popup, user granted the
            // folder in Settings.
            if (deleteViaFolderAccess(uri, identity.size)) {
                deleted++
                scanKnownPath(identity)
                continue
            }
            // (b) SAF deleteDocument with the picker's own grant.
            // HyperOS often grants read only, so this legitimately
            // fails there and the paths below take over.
            takePersistableBestEffort(uri, grantFlags)
            val safDeleted = try {
                DocumentsContract.isDocumentUri(this, uri) &&
                    DocumentsContract.deleteDocument(contentResolver, uri)
            } catch (e: Exception) {
                false
            }
            if (safDeleted) {
                deleted++
                scanKnownPath(identity)
                continue
            }
            remaining.add(PendingDocumentDelete(uri, identity))
        }

        fun finish(status: String) {
            if (imported > 0) scheduleCloudBackups()
            mainHandler.post {
                result.success(mapOf(
                    "imported" to imported, "failed" to failed,
                    "deleteStatus" to status))
            }
        }

        if (remaining.isEmpty()) {
            finish(DocumentDelete.statusFor(deleted, total))
            return
        }

        // (d) MediaStore consent popup for whatever is left. When an
        // explanation dialog was already shown in this batch (the
        // All-files-access one), Android's own popup still asks, so
        // the explanation is not repeated.
        fun mediaConsent(
            items: List<PendingDocumentDelete>,
            alreadyDeleted: Int,
            explanationShown: Boolean
        ) {
            if (items.isEmpty()) {
                finish(DocumentDelete.statusFor(alreadyDeleted, total))
                return
            }
            val mediaUris = items.mapNotNull {
                findDocumentMediaUri(it.uri, it.identity)
            }
            val unresolved = items.size - mediaUris.size
            if (mediaUris.isEmpty()) {
                finish(DocumentDelete.statusFor(alreadyDeleted, total))
                return
            }
            if (explanationShown) {
                proceedDeleteConsent(mediaUris, result, imported,
                    failed, unresolved, alreadyDeleted)
                return
            }
            askConfirmDeleteOriginals(mediaUris.size, "consent") { yes ->
                if (yes) {
                    executor.execute {
                        proceedDeleteConsent(mediaUris, result, imported,
                            failed, unresolved, alreadyDeleted)
                    }
                } else {
                    finish(DocumentDelete.statusFor(
                        alreadyDeleted, total, keptByUser = true))
                }
            }
        }

        // (c) All files access path delete.
        if (autoDeleteDirectly()) {
            // Switch ON is the consent: delete directly, no popup.
            var nowDeleted = deleted
            val still = remaining.filter { item ->
                if (deleteDocumentByPath(item.identity)) {
                    nowDeleted++
                    false
                } else true
            }
            mediaConsent(still, nowDeleted, explanationShown = false)
            return
        }
        if (allFilesAccessGranted() &&
            remaining.any { hasKnownPath(it.identity) }
        ) {
            // Switch OFF but All files access granted: using it
            // needs the user's explicit say-so first — never a
            // silent bypass of the switch.
            askConfirmDeleteOriginals(remaining.size, "allFiles") { yes ->
                if (!yes) {
                    finish(DocumentDelete.statusFor(
                        deleted, total, keptByUser = true))
                } else {
                    executor.execute {
                        var nowDeleted = deleted
                        val still = remaining.filter { item ->
                            if (deleteDocumentByPath(item.identity)) {
                                nowDeleted++
                                false
                            } else true
                        }
                        mediaConsent(still, nowDeleted,
                            explanationShown = true)
                    }
                }
            }
            return
        }
        mediaConsent(remaining, deleted, explanationShown = false)
    }

    private fun onDeleteOriginalsResult(resultCode: Int) {
        val pending = pendingDelete ?: return
        pendingDelete = null
        val status = when {
            resultCode != Activity.RESULT_OK ->
                if (pending.alreadyDeleted > 0) "partial" else "declined"
            pending.unresolved > 0 -> "partial"
            else -> "deleted"
        }
        if (pending.imported > 0) scheduleCloudBackups()
        pending.result.success(mapOf(
            "imported" to pending.imported,
            "failed" to pending.failed,
            "deleteStatus" to status))
    }

    /**
     * Imports one file and verifies the encrypted copy by decrypting it
     * and comparing SHA-256 with the original's hash (taken during the
     * import stream). Returns the verified plaintext size (>= 0) only
     * when the vault copy is proven identical; on any failure the
     * vault copy is removed, -1 is returned and the original is left
     * untouched. Originals are only ever deleted for size >= 0.
     */
    private fun importOneVerified(
        uri: Uri, albumId: String?,
        grantFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    ): Long {
        return try {
            val resolver = contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var name = "file"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME),
                null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.let { name = it }
                }
            }
            val thumb = when {
                mime.startsWith("image/") -> makeImageThumbnail(uri)
                mime == "application/pdf" -> makePdfThumbnail(uri)
                mime.startsWith("video/") -> makeVideoThumbnail(uri)
                else -> null
            }
            val durationMs = if (mime.startsWith("video/") ||
                mime.startsWith("audio/")
            ) mediaDurationMs(uri) else 0L
            val pageCount = if (mime == "application/pdf") {
                pdfPageCount(uri)
            } else 0
            // Remember where the file came from so unlock can return it
            // to exactly the same folder.
            var originDoc: String? = null
            var originPath: String? = queryRelativePath(uri)
            if (DocumentsContract.isDocumentUri(this, uri)) {
                try {
                    val docId = DocumentsContract.getDocumentId(uri)
                    originDoc = "${uri.authority}|$docId"
                    if (originPath == null) {
                        originPath = MediaNames.relativePathFromDocId(docId)
                    }
                    // Keep access after the original is deleted so unlock
                    // can recreate it in the same folder. Take only
                    // what the picker actually offered (v0.6.5):
                    // demanding read+write when HyperOS offered read
                    // only threw and kept nothing at all.
                    takePersistableBestEffort(uri, grantFlags)
                } catch (e: Exception) {
                    // Not a document uri after all; originPath may still
                    // have been captured above.
                }
            }
            if (originPath == null) {
                resolveMediaUri(uri)?.let { originPath = queryRelativePath(it) }
            }
            // Mirror the original folder inside the vault: locking from
            // DCIM/Camera puts the file in a "Camera" album (created on
            // first use, reused after), Pictures/WhatsApp -> "WhatsApp",
            // Download -> "Download", and so on. An explicitly chosen
            // album (locking from inside an album) wins. Photos/Videos/
            // Documents tabs still separate by type within the album.
            val effectiveAlbumId = albumId ?: run {
                val folder = MediaNames.originFolderName(originPath)
                if (folder == null) {
                    null
                } else {
                    vault.listAlbums()
                        .firstOrNull { it.name.equals(folder, ignoreCase = true) }
                        ?.id ?: vault.createAlbum(folder).id
                }
            }
            val input = resolver.openInputStream(uri)
                ?: throw IllegalStateException("cannot open selected file")
            val digest = MessageDigest.getInstance("SHA-256")
            val entry = input.use {
                vault.importFile(
                    name, mime, DigestInputStream(it, digest), thumb,
                    effectiveAlbumId,
                    durationMs, pageCount,
                    MediaNames.sanitizeRelativePath(originPath), originDoc)
            }
            if (vault.verifyEntry(entry.id, digest.digest())) {
                entry.size
            } else {
                vault.delete(entry.id)
                -1L
            }
        } catch (e: Exception) {
            -1L
        }
    }

    /** MediaStore RELATIVE_PATH of a media uri (API 29+), else null. */
    private fun queryRelativePath(uri: Uri): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            contentResolver.query(
                uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.trimEnd('/')
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    // ---- in-app gallery picker (lock flow) ------------------------------------
    // The system Photo Picker does not reliably hand back deletable
    // MediaStore URIs on every device, which is why "lock" left the
    // gallery original behind. Our own picker queries MediaStore directly
    // (READ_MEDIA_IMAGES / READ_MEDIA_VIDEO, requested only when the
    // picker opens, with a Bangla explanation first), so every selected
    // item has a real MediaStore URI that createDeleteRequest accepts.
    // If the user declines the permission, the Photo Picker / SAF path
    // remains as fallback.

    private fun hasPermission(permission: String): Boolean =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun imagesGranted(): Boolean = when {
        Build.VERSION.SDK_INT >= 34 ->
            hasPermission(Manifest.permission.READ_MEDIA_IMAGES) ||
                hasPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 ->
            hasPermission(Manifest.permission.READ_MEDIA_IMAGES)
        else -> hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun videosGranted(): Boolean = when {
        Build.VERSION.SDK_INT >= 34 ->
            hasPermission(Manifest.permission.READ_MEDIA_VIDEO) ||
                hasPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 ->
            hasPermission(Manifest.permission.READ_MEDIA_VIDEO)
        else -> hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun galleryPermissionStatus(): Map<String, Boolean> = mapOf(
        "images" to imagesGranted(),
        "videos" to videosGranted()
    )

    private fun requestGalleryPermission(result: MethodChannel.Result) {
        if (imagesGranted() && videosGranted()) {
            result.success(galleryPermissionStatus())
            return
        }
        if (pendingPermission != null) {
            result.error("BUSY", "permission request already open", null)
            return
        }
        pendingPermission = result
        val permissions = if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        requestPermissions(permissions, REQUEST_GALLERY_PERMISSION)
    }

    /**
     * API 26–28 only: writing an unlocked file back to Pictures/Downloads
     * needs WRITE_EXTERNAL_STORAGE. On API 29+ MediaStore needs no
     * permission for this, so this resolves true immediately.
     */
    private fun requestLegacyWritePermission(result: MethodChannel.Result) {
        if (Build.VERSION.SDK_INT >= 29 ||
            hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        ) {
            result.success(true)
            return
        }
        if (pendingPermission != null) {
            result.error("BUSY", "permission request already open", null)
            return
        }
        pendingPermission = result
        requestPermissions(
            arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
            REQUEST_LEGACY_WRITE_PERMISSION)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            val pending = pendingIntruderPermission ?: return
            pendingIntruderPermission = null
            val granted = cameraPermissionGranted()
            if (granted) {
                prefs().edit().putBoolean(PREF_INTRUDER_ENABLED, true).apply()
            }
            pending.success(mapOf(
                "status" to if (granted) "ok" else "permissionDenied",
                "enabled" to granted,
                "cameraPermission" to granted))
            return
        }
        val pending = pendingPermission ?: return
        when (requestCode) {
            REQUEST_GALLERY_PERMISSION -> {
                pendingPermission = null
                pending.success(galleryPermissionStatus())
            }
            REQUEST_LEGACY_WRITE_PERMISSION -> {
                pendingPermission = null
                pending.success(
                    hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE))
            }
        }
    }

    /** Newest-first gallery media (images + videos the user granted). */
    private fun listGalleryMedia(limit: Int, offset: Int): List<Map<String, Any?>> {
        val items = mutableListOf<Map<String, Any?>>()
        if (imagesGranted()) {
            queryMediaCollection(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, items)
        }
        if (videosGranted()) {
            queryMediaCollection(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, items)
        }
        items.sortByDescending { (it["dateAdded"] as Long) }
        return items.drop(offset).take(limit.coerceIn(1, 1000))
    }

    private fun queryMediaCollection(
        collection: Uri, isVideo: Boolean,
        out: MutableList<Map<String, Any?>>
    ) {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED
        )
        if (isVideo && Build.VERSION.SDK_INT >= 29) {
            projection.add(MediaStore.Video.Media.DURATION)
        }
        try {
            contentResolver.query(
                collection, projection.toTypedArray(), null, null,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val durIdx = if (isVideo && Build.VERSION.SDK_INT >= 29) {
                    cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                } else -1
                while (cursor.moveToNext() && out.size < 20_000) {
                    val id = cursor.getLong(idIdx)
                    out.add(mapOf(
                        "uri" to ContentUris.withAppendedId(collection, id).toString(),
                        "name" to ((if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                            ?: "file"),
                        "mime" to ((if (mimeIdx >= 0) cursor.getString(mimeIdx) else null)
                            ?: if (isVideo) "video/*" else "image/*"),
                        "size" to if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                        "dateAdded" to if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                        "isVideo" to isVideo,
                        "durationMs" to if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    ))
                }
            }
        } catch (e: Exception) {
            // Permission revoked mid-query etc.: return what we have.
        }
    }

    private fun galleryThumbnail(uri: Uri): ByteArray? {
        return try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= 29) {
                contentResolver.loadThumbnail(uri, Size(360, 360), null)
            } else {
                val mime = contentResolver.getType(uri) ?: ""
                if (mime.startsWith("video/")) {
                    videoFrame(uri)
                } else {
                    decodeDownscaled(uri, 360)
                }
            }
            bitmap?.let {
                val out = ByteArrayOutputStream()
                it.compress(Bitmap.CompressFormat.JPEG, 80, out)
                it.recycle()
                out.toByteArray()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeDownscaled(uri: Uri, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx &&
            bounds.outHeight / (sample * 2) >= maxPx
        ) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun videoFrame(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (e: Exception) {
            null
        } finally {
            try { retriever.release() } catch (e: Exception) {}
        }
    }

    private fun makeVideoThumbnail(uri: Uri): ByteArray? {
        return try {
            val bitmap = if (Build.VERSION.SDK_INT >= 29) {
                contentResolver.loadThumbnail(uri, Size(THUMB_MAX_PX, THUMB_MAX_PX), null)
            } else {
                videoFrame(uri)
            } ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    private fun mediaDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            try { retriever.release() } catch (e: Exception) {}
        }
    }

    private fun pdfPageCount(uri: Uri): Int {
        return try {
            val fd = contentResolver.openFileDescriptor(uri, "r") ?: return 0
            fd.use { PdfRenderer(it).use { r -> r.pageCount } }
        } catch (e: Exception) {
            0
        }
    }

    /**
     * "Lock": encrypt each selected gallery item into the vault, verify the
     * encrypted copy (SHA-256), and only then ask Android to delete the
     * gallery originals in one consent dialog.
     */
    private fun lockMedia(uris: List<Uri>, albumId: String?,
                          result: MethodChannel.Result) {
        executor.execute {
            var imported = 0
            var failed = 0
            val verified = mutableListOf<Uri>()
            reportProgress("lock", "encrypt", 0, uris.size)
            for ((index, uri) in uris.withIndex()) {
                if (importOneVerified(uri, albumId) >= 0) {
                    imported++
                    verified.add(uri)
                } else {
                    failed++
                }
                reportProgress("lock", "encrypt", index + 1, uris.size)
            }
            offerDeleteOriginals(verified, result, imported, failed)
        }
    }

    // ---- unlock: back to the gallery -------------------------------------------
    // Decrypt -> write to Pictures/Aaral (media) or Download/Aaral (files)
    // -> verify the written copy (size + SHA-256 re-read) -> only then
    // remove the vault entry. Any failure leaves the vault copy intact and
    // removes the partial gallery copy.

    private fun unlockItems(ids: List<String>): Map<String, Any?> {
        var unlocked = 0
        var failed = 0
        var fallback = 0
        var firstReason: String? = null
        val destinations = mutableListOf<String>()
        reportProgress("unlock", "decrypt", 0, ids.size)
        for ((index, id) in ids.withIndex()) {
            val entry = vault.list().firstOrNull { it.id == id }
            if (entry == null) {
                failed++
                continue
            }
            val outcome = try {
                unlockOne(entry)
            } catch (e: Exception) {
                UnlockOutcome(null, false,
                    "the phone refused to write the file back")
            }
            if (outcome.destination != null) {
                // Restored copy is written and verified; now it is safe
                // to remove the encrypted vault copy.
                vault.delete(id)
                unlocked++
                destinations.add(outcome.destination)
                if (outcome.usedFallback) fallback++
            } else {
                failed++
                if (firstReason == null) firstReason = outcome.reason
            }
            reportProgress("unlock", "decrypt", index + 1, ids.size)
        }
        return mapOf(
            "unlocked" to unlocked,
            "failed" to failed,
            "fallback" to fallback,
            "destination" to destinations.firstOrNull(),
            "reason" to firstReason
        )
    }

    /** Result of one unlock attempt; [reason] is plain English. */
    private data class UnlockOutcome(
        val destination: String?,
        val usedFallback: Boolean,
        val reason: String? = null
    )

    /**
     * Unlocks one entry back to where it was locked from.
     * Media go back to their original RELATIVE_PATH (same gallery
     * album/folder); documents try their original SAF folder first.
     * If writing to the original folder fails for ANY reason (folder
     * no longer writable, MediaStore rejects the path for this file
     * type, OEM provider quirks), the file is retried in the default
     * Pictures/Aaral or Download/Aaral folder and flagged as fallback
     * so the UI can tell the user exactly where it went. A file is
     * only reported failed when every destination failed, with the
     * reason attached - never silently.
     */
    private fun unlockOne(
        entry: app.aaral.vault.vault.VaultEntry
    ): UnlockOutcome {
        val displayName = MediaNames.sanitizeDisplayName(entry.name)
        val mime = MediaNames.effectiveMime(displayName, entry.mime)
        val isMedia = mime.startsWith("image/") ||
            mime.startsWith("video/") || mime.startsWith("audio/")
        if (!isMedia && entry.originDoc != null) {
            unlockViaSafParent(entry, displayName)?.let {
                return UnlockOutcome(it, false)
            }
        }
        val candidates = MediaNames.unlockCandidates(mime, entry.originPath)
        var lastReason: String? = null
        for ((index, rel) in candidates.withIndex()) {
            val attempt = writeUnlocked(entry, displayName, mime, rel)
            if (attempt.first != null) {
                val usedFallback = index > 0 ||
                    (entry.originPath != null &&
                        !MediaNames.returnsToOrigin(mime, entry.originPath)) ||
                    (!isMedia && entry.originDoc != null)
                return UnlockOutcome(attempt.first, usedFallback)
            }
            lastReason = attempt.second
        }
        // Last resort: with All files access we can write the file
        // directly and let the media scanner index it, bypassing a
        // MediaStore provider that keeps refusing the insert.
        if (allFilesAccessGranted()) {
            val direct = unlockViaDirectFile(
                entry, displayName, mime, candidates.last())
            if (direct.first != null) {
                return UnlockOutcome(direct.first, true)
            }
            lastReason = direct.second ?: lastReason
        }
        return UnlockOutcome(null, false,
            lastReason ?: "the phone refused to write the file back")
    }

    /** Returns (destination, failureReason); exactly one is non-null. */
    private fun writeUnlocked(
        entry: app.aaral.vault.vault.VaultEntry,
        displayName: String, mime: String, relativePath: String
    ): Pair<String?, String?> =
        if (Build.VERSION.SDK_INT >= 29) {
            unlockViaMediaStore(entry.id, displayName, mime,
                entry.size, relativePath)
        } else {
            val dest = unlockViaPublicFile(entry.id, displayName, mime,
                entry.size, relativePath)
            dest to if (dest == null)
                "the original folder is not writable" else null
        }

    /**
     * Direct-file unlock for when All files access is granted and the
     * MediaStore provider refused every insert. Writes under the
     * public storage root, verifies size+hash, then asks the media
     * scanner to index it so it shows in the gallery.
     */
    private fun unlockViaDirectFile(
        entry: app.aaral.vault.vault.VaultEntry,
        displayName: String, mime: String, relativePath: String
    ): Pair<String?, String?> {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStorageDirectory(),
            relativePath)
        if (!dir.exists() && !dir.mkdirs()) {
            return null to "the folder $relativePath could not be created"
        }
        val uniqueName = MediaNames.uniqueDisplayName(
            dir.list()?.toSet() ?: emptySet(), displayName)
        val file = File(dir, uniqueName)
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            FileOutputStream(file).use { raw ->
                val counting = object : OutputStream() {
                    override fun write(b: Int) {
                        raw.write(b); digest.update(b.toByte()); written++
                    }
                    override fun write(b: ByteArray, off: Int, len: Int) {
                        raw.write(b, off, len); digest.update(b, off, len)
                        written += len
                    }
                    override fun flush() = raw.flush()
                }
                vault.writeDecrypted(entry.id, counting)
                counting.flush()
                raw.fd.sync()
            }
            val verifyDigest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    verifyDigest.update(buffer, 0, n)
                }
            }
            if (written != entry.size ||
                !MessageDigest.isEqual(digest.digest(), verifyDigest.digest())
            ) {
                file.delete()
                return null to "the restored copy did not verify"
            }
            MediaScannerConnection.scanFile(
                this, arrayOf(file.absolutePath), arrayOf(mime), null)
            "$relativePath/$uniqueName" to null
        } catch (e: Exception) {
            file.delete()
            null to "the phone refused to write the file back"
        }
    }

    /**
     * Recreates a document in its original SAF folder. Needs the
     * persistable grant taken at lock time; returns null (caller falls
     * back) when the folder cannot be written. The written copy is
     * size+hash verified; a failed copy is removed again.
     */
    private fun unlockViaSafParent(
        entry: app.aaral.vault.vault.VaultEntry, displayName: String
    ): String? {
        val originDoc = entry.originDoc ?: return null
        val authority = originDoc.substringBefore('|', "")
        val docId = originDoc.substringAfter('|', "")
        if (authority.isEmpty() || docId.isEmpty()) return null
        val parentDocId = MediaNames.safParentDocId(docId) ?: return null
        val created: Uri = try {
            val treeUri = DocumentsContract.buildTreeDocumentUri(
                authority, parentDocId)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, parentDocId)
            DocumentsContract.createDocument(
                contentResolver, parentUri, entry.mime, displayName)
                ?: return null
        } catch (e: Exception) {
            return null
        }
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            contentResolver.openOutputStream(created)?.use { raw ->
                val counting = object : OutputStream() {
                    override fun write(b: Int) {
                        raw.write(b); digest.update(b.toByte()); written++
                    }
                    override fun write(b: ByteArray, off: Int, len: Int) {
                        raw.write(b, off, len); digest.update(b, off, len)
                        written += len
                    }
                    override fun flush() = raw.flush()
                }
                vault.writeDecrypted(entry.id, counting)
                counting.flush()
            } ?: return failUnlock(created)
            if (written != entry.size) return failUnlock(created)
            val verifyDigest = MessageDigest.getInstance("SHA-256")
            contentResolver.openInputStream(created)?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    verifyDigest.update(buffer, 0, n)
                }
            } ?: return failUnlock(created)
            if (!MessageDigest.isEqual(digest.digest(), verifyDigest.digest())) {
                return failUnlock(created)
            }
            val folder = MediaNames.relativePathFromDocId(docId)
            if (folder != null) "$folder/$displayName" else displayName
        } catch (e: Exception) {
            failUnlock(created)
        }
    }

    private fun unlockViaMediaStore(id: String, displayName: String,
                                    mime: String, expectedSize: Long,
                                    relativePath: String):
            Pair<String?, String?> {
        val collection = when {
            mime.startsWith("image/") ->
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            mime.startsWith("video/") ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            mime.startsWith("audio/") ->
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else ->
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        // MediaStore de-duplicates DISPLAY_NAME itself; still pass a unique
        // name when we can see existing ones in our folder.
        val uniqueName = MediaNames.uniqueDisplayName(
            existingNamesIn(collection, relativePath),
            displayName)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = try {
            contentResolver.insert(collection, values)
        } catch (e: Exception) {
            // e.g. IllegalArgumentException when the folder is not a
            // legal home for this collection on this phone.
            return null to "the folder $relativePath is not writable " +
                "for this file type"
        } ?: return null to
            "the folder $relativePath is not writable for this file type"
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            contentResolver.openOutputStream(uri)?.use { raw ->
                val counting = object : OutputStream() {
                    override fun write(b: Int) {
                        raw.write(b); digest.update(b.toByte()); written++
                    }
                    override fun write(b: ByteArray, off: Int, len: Int) {
                        raw.write(b, off, len); digest.update(b, off, len)
                        written += len
                    }
                    override fun flush() = raw.flush()
                }
                vault.writeDecrypted(id, counting)
                counting.flush()
            } ?: return failUnlock(uri) to "the restored copy did not verify"
            if (written != expectedSize) return failUnlock(uri) to "the restored copy did not verify"
            // Re-read and hash-compare before publishing the file.
            val verifyDigest = MessageDigest.getInstance("SHA-256")
            contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    verifyDigest.update(buffer, 0, n)
                }
            } ?: return failUnlock(uri) to "the restored copy did not verify"
            if (!MessageDigest.isEqual(digest.digest(), verifyDigest.digest())) {
                return failUnlock(uri) to "the restored copy did not verify"
            }
            val publish = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            if (contentResolver.update(uri, publish, null, null) <= 0) {
                return failUnlock(uri) to "the restored copy did not verify"
            }
            return "$relativePath/$uniqueName" to null
        } catch (e: Exception) {
            return failUnlock(uri) to "the restored copy did not verify"
        }
    }

    private fun failUnlock(uri: Uri): String? {
        try { contentResolver.delete(uri, null, null) } catch (e: Exception) {}
        return null
    }

    private fun existingNamesIn(collection: Uri, relativePath: String): Set<String> {
        val names = mutableSetOf<String>()
        try {
            contentResolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(relativePath), null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.let { names.add(it) }
                }
            }
        } catch (e: Exception) {
            // Without READ permission we may see nothing; MediaStore still
            // de-duplicates the name on insert.
        }
        return names
    }

    @Suppress("DEPRECATION")
    private fun unlockViaPublicFile(id: String, displayName: String,
                                    mime: String, expectedSize: Long,
                                    relativePath: String): String? {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStorageDirectory(), relativePath)
        if (!dir.exists() && !dir.mkdirs()) return null
        val existing = dir.list()?.toSet() ?: emptySet()
        val uniqueName = MediaNames.uniqueDisplayName(existing, displayName)
        val file = File(dir, uniqueName)
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            FileOutputStream(file).use { raw ->
                val counting = object : OutputStream() {
                    override fun write(b: Int) {
                        raw.write(b); digest.update(b.toByte()); written++
                    }
                    override fun write(b: ByteArray, off: Int, len: Int) {
                        raw.write(b, off, len); digest.update(b, off, len)
                        written += len
                    }
                    override fun flush() = raw.flush()
                }
                vault.writeDecrypted(id, counting)
                counting.flush()
                raw.fd.sync()
            }
            val verifyDigest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    verifyDigest.update(buffer, 0, n)
                }
            }
            if (written != expectedSize ||
                !MessageDigest.isEqual(digest.digest(), verifyDigest.digest())
            ) {
                file.delete()
                return null
            }
            // Make it appear in the gallery immediately.
            val scan = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE,
                Uri.fromFile(file))
            sendBroadcast(scan)
            "$relativePath/$uniqueName"
        } catch (e: Exception) {
            file.delete()
            null
        }
    }

    // ---- in-vault media playback ------------------------------------------------
    // Video/audio are decrypted (chunked, so big files never sit in memory)
    // to an app-private temp file and played by VideoPlayerActivity. The
    // player gets FLAG_SECURE unless the user turned screenshot blocking
    // off in the real vault (the decoy always blocks). The temp file is
    // deleted when the player closes, when
    // the vault locks, and on app start. It is never in shared storage.
    //
    // The channel result completes only when the player activity
    // closes (startActivityForResult), NOT when it opens. The Dart
    // side wraps playMedia in its system-UI guard, which suppresses
    // auto-lock while MainActivity is paused behind the player;
    // completing early dropped that guard, so opening a video (or
    // pressing back from it) locked the whole vault. Same pattern as
    // the pickers and share sheet.

    private fun playMedia(id: String, result: MethodChannel.Result) {
        if (pendingVideoPlayer != null) {
            result.success(mapOf("status" to "error"))
            return
        }
        executor.execute {
            val prepared = try {
                val entry = vault.list().firstOrNull { it.id == id }
                if (entry == null) {
                    null
                } else {
                    val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
                    // Clear any previous playback temp files first.
                    tmpDir.listFiles()?.forEach {
                        if (it.name.startsWith("play-")) it.delete()
                    }
                    val ext = entry.name.substringAfterLast('.', "")
                        .filter { it.isLetterOrDigit() }.take(8)
                    val file = File(tmpDir,
                        "play-$id" + if (ext.isEmpty()) "" else ".$ext")
                    try {
                        FileOutputStream(file).use { out ->
                            vault.writeDecrypted(id, out)
                        }
                    } catch (e: Exception) {
                        file.delete() // no partial plaintext copy behind
                        throw e
                    }
                    entry to file
                }
            } catch (e: Exception) {
                null
            }
            mainHandler.post {
                if (prepared == null) {
                    result.success(mapOf("status" to "error"))
                    return@post
                }
                val (entry, file) = prepared
                pendingVideoPlayer = result
                try {
                    val intent = Intent(this, VideoPlayerActivity::class.java)
                        .apply {
                            putExtra(VideoPlayerActivity.EXTRA_PATH,
                                file.absolutePath)
                            putExtra(VideoPlayerActivity.EXTRA_TITLE, entry.name)
                            putExtra(VideoPlayerActivity.EXTRA_IS_AUDIO,
                                entry.mime.startsWith("audio/"))
                            putExtra(
                                VideoPlayerActivity.EXTRA_BLOCK_SCREENSHOTS,
                                screenshotPreference().shouldBlock(
                                    sessionUnlocked = true,
                                    decoySession =
                                        vaultManager.activeIsDecoy,
                                    sensitiveScreen = false))
                        }
                    @Suppress("DEPRECATION")
                    startActivityForResult(intent, REQUEST_VIDEO_PLAYER)
                } catch (e: Exception) {
                    pendingVideoPlayer = null
                    file.delete()
                    result.success(mapOf("status" to "error"))
                }
            }
        }
    }

    /** Decodes a downscaled, EXIF-rotated JPEG thumbnail in memory. */
    private fun makeImageThumbnail(uri: Uri): ByteArray? {
        return try {
            val resolver = contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= THUMB_MAX_PX &&
                bounds.outHeight / (sample * 2) >= THUMB_MAX_PX
            ) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val orientation = try {
                resolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (e: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) {
                val matrix = Matrix().apply { postRotate(degrees) }
                val rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                )
                if (rotated !== bitmap) bitmap.recycle()
                bitmap = rotated
            }
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    /** Renders the first PDF page as a JPEG thumbnail, in memory. */
    private fun makePdfThumbnail(uri: Uri): ByteArray? {
        return try {
            val fd = contentResolver.openFileDescriptor(uri, "r") ?: return null
            fd.use {
                PdfRenderer(it).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    renderer.openPage(0).use { page ->
                        val width = THUMB_MAX_PX
                        val height = (width.toLong() * page.height / page.width)
                            .toInt().coerceIn(1, THUMB_MAX_PX * 2)
                        val bitmap = Bitmap.createBitmap(
                            width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        bitmap.recycle()
                        out.toByteArray()
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    // ---- export / share --------------------------------------------------------

    private fun exportItem(id: String, result: MethodChannel.Result) {
        if (pendingExport != null) {
            result.error("BUSY", "export already open", null)
            return
        }
        executor.execute {
            val entry = vault.list().firstOrNull { it.id == id }
            if (entry == null) {
                mainHandler.post {
                    result.success(mapOf("status" to "error"))
                }
                return@execute
            }
            mainHandler.post {
                pendingExport = PendingExport(result, id)
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type = entry.mime
                    putExtra(Intent.EXTRA_TITLE, entry.name)
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQUEST_EXPORT)
            }
        }
    }

    private fun onExportResult(resultCode: Int, data: Intent?) {
        val pending = pendingExport ?: return
        pendingExport = null
        val uri = if (resultCode == Activity.RESULT_OK) data?.data else null
        if (uri == null) {
            pending.result.success(mapOf("status" to "cancelled"))
            return
        }
        executor.execute {
            val status = try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    vault.writeDecrypted(pending.id, out)
                } ?: throw IllegalStateException("cannot open destination")
                "ok"
            } catch (e: Exception) {
                "error"
            }
            mainHandler.post {
                pending.result.success(mapOf("status" to status))
            }
        }
    }

    /**
     * Decrypts to an app-private cache file and opens the share sheet.
     * The temp copy is deleted on lock, on next share, and on app start —
     * not immediately, because the receiving app still has to read it.
     */
    private fun shareItem(id: String, result: MethodChannel.Result) {
        if (pendingShare != null) {
            result.success(mapOf("status" to "error"))
            return
        }
        pendingShare = result
        executor.execute {
            val status = try {
                shareItemInternal(id)
            } catch (e: Exception) {
                "error"
            }
            if (status != "pending") {
                mainHandler.post {
                    if (pendingShare === result) pendingShare = null
                    result.success(mapOf("status" to status))
                }
            }
        }
    }

    /** Returns "pending" once the chooser is open (result completes
     *  in onActivityResult), or a final status string. */
    private fun shareItemInternal(id: String): String {
        val entry = vault.list().firstOrNull { it.id == id }
            ?: return "error"
        val shareDir = File(cacheDir, "share")
        shareDir.deleteRecursively()
        shareDir.mkdirs()
        // Keep the original name for the receiving app, but strip any path.
        val safeName = entry.name.substringAfterLast('/').ifBlank { "file" }
        val file = File(shareDir, safeName)
        try {
            FileOutputStream(file).use { out -> vault.writeDecrypted(id, out) }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        val uri = FileProvider.getUriForFile(
            this, "app.aaral.vault.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = entry.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // The result completes in onActivityResult when the share
        // sheet closes, keeping the Dart auto-lock guard up meanwhile
        // (returning early locked the vault behind the sheet).
        var launched = false
        val latch = java.util.concurrent.CountDownLatch(1)
        mainHandler.post {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(
                    Intent.createChooser(intent, "Share"), REQUEST_SHARE)
                launched = true
            } catch (e: Exception) {
                launched = false
            } finally {
                latch.countDown()
            }
        }
        latch.await()
        return if (launched) "pending" else "error"
    }

    // ---- PDF viewer --------------------------------------------------------------
    // PdfRenderer needs a seekable file descriptor, so the decrypted PDF
    // goes to an app-private temp file (filesDir/tmp) for the viewing
    // session and is deleted on close, on lock, and on app start.

    private fun openPdf(id: String): Int {
        closePdfInternal()
        val tmpDir = File(filesDir, "tmp").apply { mkdirs() }
        val file = File(tmpDir, "view-$id.pdf")
        try {
            FileOutputStream(file).use { out -> vault.writeDecrypted(id, out) }
            val fd = ParcelFileDescriptor.open(
                file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(fd)
            } catch (e: Exception) {
                fd.close()
                throw e
            }
            openPdf = OpenPdf(id, file, fd, renderer)
            return renderer.pageCount
        } catch (e: Exception) {
            file.delete() // no plaintext temp survives a failed open
            throw e
        }
    }

    private fun renderPdfPage(id: String, pageIndex: Int, width: Int): ByteArray? {
        val pdf = openPdf ?: return null
        if (pdf.id != id || pageIndex !in 0 until pdf.renderer.pageCount) return null
        pdf.renderer.openPage(pageIndex).use { page ->
            val w = width.coerceIn(200, 2400)
            val h = (w.toLong() * page.height / page.width).toInt()
                .coerceIn(1, 4800)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            return out.toByteArray()
        }
    }

    private fun closePdfInternal() {
        val pdf = openPdf ?: return
        openPdf = null
        try { pdf.renderer.close() } catch (e: Exception) {}
        try { pdf.fd.close() } catch (e: Exception) {}
        pdf.file.delete()
    }

    // ---- biometric unlock ---------------------------------------------------------
    // A dedicated Keystore key that requires biometric authentication for
    // every use and is invalidated when a new fingerprint is enrolled.
    // It wraps the VMK into bio.bin (see VaultCore). PIN always remains as
    // fallback; biometric failure never endangers the data.

    private fun biometricAvailable(): Boolean {
        val manager = BiometricManager.from(this)
        return manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun getOrCreateBiometricKey(): javax.crypto.SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(BIO_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            BIO_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setUserAuthenticationParameters(
                0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun deleteBiometricKey() {
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(BIO_KEY_ALIAS)) ks.deleteEntry(BIO_KEY_ALIAS)
        } catch (e: Exception) {
            // Slot file is already gone; a leftover key is harmless.
        }
    }

    private fun biometricPrompt(
        title: String,
        onSuccess: (Cipher) -> Unit,
        onError: (String) -> Unit
    ): BiometricPrompt {
        return BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    authResult: BiometricPrompt.AuthenticationResult
                ) {
                    val cipher = authResult.cryptoObject?.cipher
                    if (cipher == null) onError("error") else onSuccess(cipher)
                }

                override fun onAuthenticationError(
                    errorCode: Int, errString: CharSequence
                ) {
                    onError(
                        if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            errorCode == BiometricPrompt.ERROR_CANCELED
                        ) "cancelled" else "error"
                    )
                }
                // onAuthenticationFailed: single bad attempt; prompt stays
                // open for retry, nothing to do.
            }
        )
    }

    private fun promptInfo(title: String): BiometricPrompt.PromptInfo =
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Aaral")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

    private fun enableBiometric(result: MethodChannel.Result) {
        if (vaultManager.activeIsDecoy) {
            // Fingerprint only ever opens the real vault; offering it in
            // the decoy would reveal that another vault exists.
            result.success(mapOf("status" to "unavailable"))
            return
        }
        if (!biometricAvailable()) {
            result.success(mapOf("status" to "unavailable"))
            return
        }
        executor.execute {
            val vmkCopy = try {
                vaultManager.real.exportVmkForBiometric()
            } catch (e: Exception) {
                mainHandler.post { result.success(mapOf("status" to "error")) }
                return@execute
            }
            mainHandler.post {
                try {
                    // Fresh key each time biometric is (re-)enabled.
                    deleteBiometricKey()
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateBiometricKey())
                    biometricPrompt(
                        "Enable fingerprint",
                        onSuccess = { authedCipher ->
                            executor.execute {
                                try {
                                    val iv = authedCipher.iv
                                    val ct = authedCipher.doFinal(vmkCopy)
                                    vaultManager.real.storeBiometricSlot(iv + ct)
                                    mainHandler.post {
                                        result.success(mapOf("status" to "ok"))
                                    }
                                } catch (e: Exception) {
                                    mainHandler.post {
                                        result.success(mapOf("status" to "error"))
                                    }
                                } finally {
                                    Crypto.zeroize(vmkCopy)
                                }
                            }
                        },
                        onError = { status ->
                            Crypto.zeroize(vmkCopy)
                            result.success(mapOf("status" to status))
                        }
                    ).authenticate(
                        promptInfo("Enable fingerprint"),
                        BiometricPrompt.CryptoObject(cipher)
                    )
                } catch (e: Exception) {
                    Crypto.zeroize(vmkCopy)
                    result.success(mapOf("status" to "error"))
                }
            }
        }
    }

    private fun unlockBiometric(result: MethodChannel.Result) {
        if (!biometricAvailable() || !vaultManager.real.hasBiometricSlot()) {
            result.success(mapOf("status" to "unavailable"))
            return
        }
        executor.execute {
            val blob = vaultManager.real.readBiometricSlot()
            if (blob == null || blob.size <= 12) {
                mainHandler.post {
                    result.success(mapOf("status" to "unavailable"))
                }
                return@execute
            }
            mainHandler.post {
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(
                        Cipher.DECRYPT_MODE, getOrCreateBiometricKey(),
                        GCMParameterSpec(128, blob.copyOfRange(0, 12)))
                    biometricPrompt(
                        "Unlock with fingerprint",
                        onSuccess = { authedCipher ->
                            executor.execute {
                                var status = "error"
                                try {
                                    val vmkBytes = authedCipher.doFinal(
                                        blob, 12, blob.size - 12)
                                    status = if (vaultManager.unlockRealWithVmk(vmkBytes)) {
                                        "ok"
                                    } else "error"
                                    Crypto.zeroize(vmkBytes)
                                } catch (e: Exception) {
                                    status = "error"
                                }
                                val s = status
                                applyScreenshotPolicy()
                                mainHandler.post {
                                    result.success(mapOf("status" to s))
                                }
                            }
                        },
                        onError = { status ->
                            result.success(mapOf("status" to status))
                        }
                    ).authenticate(
                        promptInfo("Unlock with fingerprint"),
                        BiometricPrompt.CryptoObject(cipher)
                    )
                } catch (e: KeyPermanentlyInvalidatedException) {
                    // New fingerprint enrolled since enabling: the slot is
                    // dead. Clear it; user unlocks with PIN and can re-enable.
                    executor.execute {
                        vaultManager.real.clearBiometricSlot()
                        deleteBiometricKey()
                    }
                    result.success(mapOf("status" to "invalidated"))
                } catch (e: Exception) {
                    result.success(mapOf("status" to "error"))
                }
            }
        }
    }

    companion object {
        private const val CHANNEL = "app.aaral.vault/channel"
        private const val REQUEST_PICK = 4711
        private const val REQUEST_EXPORT = 4712
        private const val REQUEST_DELETE_ORIGINALS = 4713
        private const val REQUEST_GALLERY_PERMISSION = 4714
        private const val REQUEST_LEGACY_WRITE_PERMISSION = 4715
        private const val REQUEST_BACKUP_EXPORT = 4716
        private const val REQUEST_BACKUP_IMPORT = 4717
        private const val REQUEST_FOLDER_PICK = 4718
        private const val REQUEST_DRIVE_AUTH = 4719
        private const val REQUEST_CAMERA_PERMISSION = 4720
        private const val REQUEST_VIDEO_PLAYER = 4721
        private const val REQUEST_SHARE = 4722
        private const val PREF_FOLDER_ACCESS = "folder_access_trees"
        private const val PREF_DRIVE_CLIENT_ID = "drive_client_id"
        private const val PREF_DRIVE_CONNECTED = "drive_connected"
        private const val PREF_DRIVE_FILE_ID = "drive_file_id"
        private const val PREF_DRIVE_LAST_BACKUP = "drive_last_backup_ms"
        private const val PREF_DRIVE_PENDING = "drive_backup_pending"
        private const val PREF_DRIVE_EMAIL = "drive_account_email"
        private const val MAX_PICK = 50
        private const val THUMB_MAX_PX = 512
        private const val BIO_KEY_ALIAS = "aaral_biometric_key_v1"
        private const val PREF_AUTO_LOCK_SEC = "auto_lock_sec"
        private const val PREF_AUTO_DELETE = "auto_delete_originals"
        private const val PREF_INTRUDER_ENABLED = "intruder_selfie_enabled"
        private const val PREF_INTRUDER_LAST_SEEN = "intruder_last_seen_ms"
        private const val INTRUDER_KEY_ALIAS = "aaral_intruder_key_v1"
        private const val PREF_GUIDE_LANGUAGE = "guide_language"
        private const val APP_VERSION = AppVersion.VERSION
    }
}
