# Aaral

Offline-core, ad-free privacy vault for Android with real AES-256
encryption. Your private photos, videos and documents, out of sight —
no account, no ads, no analytics. The vault works fully without a
network; the only online features are the optional Google Drive and
Telegram backups you can connect in Settings (see below). The app UI is in English.

**Logo (v0.6.7):** a blue glass shield with a glowing cyan rim holding
a bold gold "A" whose body holds a keyhole — the initial itself is the
vault door, behind a shield — on deep navy. No text; the A and keyhole
stay readable at 48px. Used for the adaptive launcher icon (raster
foreground rendered from the final artwork, deep-navy gradient
background, monochrome themed-icon silhouette), the round icon, legacy
mipmaps, the Play Store 512×512 icon, and the in-app logo mark (PIN
screens, home header, Settings/About), which embeds the same artwork
as base64 WebP in `lib/logo_image.dart`. A flat vector version of the
shield/A/keyhole is the adaptive-icon fallback where the raster
foreground is absent. The Calculator/Notes/Weather disguise icons are
unchanged.

**Status: v0.6.7 test build (phase 6: Telegram backup).** This is an early, unaudited build for
testing. Do not store your only copy of critical documents (NID,
passport, etc.) in it yet. See "Limitations" below.

**v0.6.7:** new logo (see above) everywhere the old gold-A mark was:
adaptive icon foreground/background, round icon, legacy mipmaps at
every density, monochrome themed icon, Play Store 512×512 icon, and
the in-app mark on the PIN screens, home header and Settings/About.
No behaviour, permission, package or signing change; installs over
v0.6.6 with vault data intact. Still to confirm on the phone: the
launcher icon's real look under the HyperOS mask and the themed-icon
tint. **v0.6.6:** bug-fix build from a full audit. (1) **Photo/PDF swipe
was dead on a real phone:** InteractiveViewer's scale recognizer
claimed the gesture arena on a large first move event (batched
device events jump past pan slop in one move), so the PageView never
received the swipe — `panEnabled: false` only returned early after
already winning. Replaced with a custom scale recognizer that never
claims a one-finger drag at normal size (a second finger pinch or a
drag while zoomed still claims), manual focal-anchored transform
(scale clamp 1–6, viewport clamp, double-tap 2.5×); while zoomed,
drags pan and page swipe stays blocked. The viewer widget test's
mock used the wrong method name (`fileBytes` instead of
`getFileBytes`), so it never exercised the real path — fixed, with
big-first-move swipe, zoomed-pan/unzoom-swipe, pinch and
corrupt-image regression tests. (2) PDF page counter is plain
English digits; a corrupt image shows "This image could not be
shown" and still swipes; a video/audio playback failure is now
reported from the native player to Dart and shown in English
instead of the player closing silently. (3) Replacing the recovery
key now says plainly that older backups still open with the OLD 24
words, and a fresh Drive/Telegram re-backup (new recovery slot) is
scheduled automatically when either is connected. (4) One version
constant (`AppVersion.VERSION` = 0.6.6) feeds both Settings and
TDLib (they showed 0.6.2 / 0.6.4). (5) Connected Drive/Telegram
tiles no longer sit silent with a chevron — tapping shows account
details; **Restore from Drive is always visible**, connected or
not, with connect-first steps like Telegram restore. (6) Home back
behaviour: first clear any multi-selection, then return to the
Photos tab, then exit. (7) api_id/api_hash and 2FA password dialogs
are screenshot-blocked even when the Settings screenshot switch is
off. (8) New manual-only GitHub Actions emulator workflow
(`.github/workflows/emulator-tests.yml`, workflow_dispatch only —
never runs on push) builds/caches TDLib for x86_64 and runs an
integration smoke test (app starts, PIN setup screen) on an API 34
emulator; it has not been run yet, so its first manual run may need
runner-image fixes. Vault data, package and signing are unchanged;
the build installs over v0.6.5. Still to confirm on the
Xiaomi/HyperOS phone: real-finger swipe/pinch/pan feel, the
playback-error message with a damaged file, and the scheduled
re-backup after a recovery-key change. **v0.6.5:** bug fix — locking a **document** left the original in
the file manager (photos/videos deleted fine). Root causes, all in
the document delete path: (1) it only tried granted folder access,
`DocumentsContract.deleteDocument` on the picker URI, and direct
path delete when the auto-delete switch was ON — the HyperOS picker
often grants read only (or a provider without delete support), so
`deleteDocument` failed and, with the switch off, nothing else was
ever tried; documents had no MediaStore consent fallback like
photos. (2) The persistable grant was demanded as read+write, which
throws when only read was offered and kept nothing. (3) Path delete
and folder access only recognised "allowed" top-level folders, so
documents under `Android/media/...`, `MIUI/...` etc. could not even
be named. Now, after encrypt + SHA-256 verify (unchanged — a failed
verify never touches the original), document originals try every
legitimate path in order: granted folder access → SAF
`deleteDocument` with whatever grant the picker actually offered →
All files access path delete (silently only with the auto-delete
switch ON; switch OFF + All files access granted first shows
Aaral's English explanation — "Permission needed to lock your
files", Continue / Keep originals — never a silent bypass) →
MediaStore batch consent popup (Downloads/Files/Images/Video/Audio
row matched strictly on RELATIVE_PATH + DISPLAY_NAME + SIZE;
ambiguous or mismatched rows are never offered) behind the same
explanation. Path/folder deletes refuse a file whose size is not
the verified size. If nothing can delete, Aaral says plainly the
original is still in the gallery / file manager and must be deleted
manually (Trash included), and the lock animation no longer claims
"Locked safely" alone when originals remain (partial/kept states
say so). Unlock-to-original-folder and the decoy vault behave as
before; no schema change, saved api_id/api_hash and vault data are
untouched. Still to confirm on the Xiaomi/HyperOS phone: whether
its picker grants write access, and whether the Downloads consent
popup appears (Android may only expose MediaStore rows Aaral has
permission to see). **v0.6.4:** bug fix — Telegram login code was a dead end: after
entering the phone number the app only said "Enter the login code
Telegram sent you", never where Telegram actually sent it, with no
Resend button and no way to correct a wrong number (the code had
not arrived in the Telegram app's official chat and there was
nothing to tap). Root cause: TDLib's `AuthorizationStateWaitCode`
carries `codeInfo` (delivery type, next delivery method, resend
timeout, phone number) and the app discarded it. Now the code
screen states exactly where the code went — the official
"Telegram" chat in the Telegram app, SMS, a voice/flash/missed
call, Fragment, etc., with the number and code length — shows a
**Resend code** button that counts down to when Telegram allows
another code and then names the next method (e.g. **Resend code
via SMS**, via TDLib `ResendAuthenticationCode`; when Telegram
offers no next method, resending restarts the login with the same
number), and **Wrong number? Start over** cancels the unfinished
login back to the phone-number step (prefilled, editable) while
keeping the saved api_id/api_hash. Wrong/expired code and
flood-wait errors appear inside the dialog in plain English, the
flood wait spelled out ("wait 2 minutes 5 seconds"); the 2FA
screen likewise shows the password hint, recovery-email pattern,
inline wrong-password error and **Wrong account? Start over**.
Settings' live status line also names where the waiting code was
sent. Saved api_id/api_hash and all vault data are untouched.
**v0.6.3:** bug fix — Telegram **Continue login did nothing** and
"Checking Telegram connection…" could stick forever. Root cause:
`SetTdlibParameters` was sent with a blocking call on TDLib's own
update thread, but TDLib delivers that call's result on the same
thread, so it deadlocked until a 120 s timeout and the auth stage
never left "starting"; on top of that, the status check and
Continue login queued on the same single executor, and the connect
flow awaited a status check before showing anything. Fixes: the
parameters are sent asynchronously; Telegram work runs on its own
thread; the status check is non-blocking and the UI polls it with
a ~24 s bound, then shows a plain error with **Retry** and
**Continue login**; Continue login opens the login flow
immediately with a progress dialog; every Telegram/Drive button
(Connect, Back up now, Restore, Delete cloud backup, Disconnect)
shows progress at once and turns any failure/timeout into an
English message — no silent dead taps. Saved api_id/api_hash and
all vault data are untouched by the update. **v0.6.2:** two findability/choice fixes. (1) Settings → Security →
**Block screenshots** switch (real vault only, **on by default** —
the previous always-blocked behaviour). Turning it off first shows
an English warning (screenshots could let another app or person
see/save private files as normal pictures, and Aaral may appear in
the Recent Apps preview); Cancel leaves it on. Off takes effect
immediately, no restart, and the choice is remembered across
restarts. Three things always stay blocked whatever the switch
says: the **decoy vault** (the switch is hidden there and the real
choice never leaks into it), **PIN-entry screens**, and the
**recovery-key screens** (showing or entering the 24 words) — plus
the locked state. The video player follows the same rule. (2)
**Restore from Telegram is now always visible** in Settings →
Telegram backup, connected or not: when not connected it says
"Connect Telegram to restore your backup" and tapping it explains
the steps, runs the connect/login flow, then continues to the
recovery key. Before any Telegram restore (Settings or first
install) a step-by-step dialog spells out: 1) connect Telegram,
2) Restore from Telegram, 3) enter the 24-word recovery key and
set a PIN, 4) the latest complete backup is downloaded and
restored — with the warning that restoring replaces the current
vault's PIN and files. Restore logic is unchanged (latest complete
set, recovery key required, atomic). The User Guide backup chapter
(Bangla + English) now carries the same Telegram restore steps.
**v0.6.1:** Settings now shows exactly which account is connected —
Telegram profile photo, name, @username and phone number
("Connected as ..."), the Google Drive account email — and, when
api_id/api_hash were entered but login was never finished, says
"Not connected — login not finished", names the waiting step
(phone number / login code / 2FA password) and offers **Continue
login** (plus removing the saved credentials). Opening Settings
re-checks the live Telegram auth stage. **v0.6.0:** optional Telegram
backup beside Google Drive (below) — use either medium, or both. **v0.5.1:** the photo viewer now swipes left/right through the photos
of the tab/album it was opened from (grid order, with a counter);
pinch or double-tap zooms, and while zoomed drags pan the photo
instead of changing page. The PDF viewer got the same zoom/pan fix.

**Updating to v0.3 from v0.2.1 — read this:** the original debug signing
key was lost in a sandbox restart, so v0.3 is signed with a new test key
and Android will refuse to install it over v0.2.1. You must uninstall
the old app first, which **deletes the existing vault** (unlock anything
important back to the gallery before uninstalling). The new signing key
is now stored persistently outside the repo
(`~/workspace/tools/aaral-signing/`), so future updates install over
v0.3 normally and keep PIN and files. From v0.3 on, also export an
encrypted backup before updating, just in case.

## Lock / unlock behaviour (v0.4.0)

- **Lock — from anywhere, the original is deleted:** pick
  photos/videos in Aaral's own gallery picker, or documents/files via
  the system file picker, from the Photos/Videos/Documents tabs, from
  any album, or inside the decoy vault. Each item is encrypted into
  the vault and the encrypted copy is **verified byte-for-byte
  (SHA-256)**. Only then is the original deleted: Android shows its
  consent dialog for gallery items, preceded by Aaral's own English
  explanation ("Permission needed to lock your files") with
  **Continue** (shows Android's popup) and **Keep originals** (the
  original stays in the gallery and Aaral says so plainly). Documents
  try the same paths in order (v0.6.5): granted folder access, the
  file provider's delete when it grants write access, All files
  access by path (silently only with the auto-delete switch on;
  otherwise only after the explanation dialog), then Android's
  MediaStore consent popup for a strictly matched Downloads/Files
  row. If
  deletion is declined or the provider refuses, Aaral tells you
  plainly that the original is still in the gallery / Files and must
  be deleted manually — locking is never a silent copy. If locking
  itself fails, the original is never touched.
- **Folders mirror the originals:** locking remembers where each file
  came from (e.g. `DCIM/Camera`, `Pictures/WhatsApp`, `Download`) in
  the encrypted index, and the file lands in a vault album of the same
  folder name ("Camera", "WhatsApp", "Download" — created on first
  use, reused after; locking from inside an album you chose keeps that
  album instead). Photos, Videos and Documents still never mix: tabs
  and album sections separate them by type. Your own albums work as
  before, and files can be moved between albums.
- **While locked:** files exist only as AES-256-GCM ciphertext with
  encrypted names/metadata/thumbnails. Photos, PDFs, videos and audio
  can be viewed/played inside the vault without unlocking them.
- **Unlock returns to the original place:** the file is decrypted
  back to the folder it was locked from — a photo from `DCIM/Camera`
  reappears in the Camera album, a document returns to its original
  folder when the file provider still allows it. The written copy is
  verified (size + SHA-256 re-read) and only then is the vault copy
  removed; name collisions get a safe `name (1).ext`. Files locked
  before v0.3.1 have no recorded origin, and an original folder that
  is no longer reachable (permission gone, different phone) falls
  back to `Pictures/Aaral` / `Download/Aaral` — Aaral tells you when
  that happens and where the file went. The same fallback retry now
  also runs when writing to the original folder fails for any other
  reason (e.g. small PNGs locked from `Download/` or another app's
  folder, which Android's media store refuses as a home for images):
  the file is retried in the default Aaral folder instead of staying
  locked, and a file is only reported as failed — with the reason in
  plain English — when every destination failed. The lock/unlock
  animation likewise only claims success when files really moved;
  partial results say exactly how many succeeded and how many did
  not. Works per file, multi-select
  (long-press in the grid), or for a whole album. Export-a-copy and
  share remain available separately. The original-location metadata
  is part of the encrypted index and of encrypted backups, so a
  restore on another phone still unlocks back to the same folders
  (created there if missing).
- **Folder access (no popup) — the Play-safe way:** Settings →
  "Folder access (no popup)" lets you grant Aaral lasting access to a
  folder (e.g. `DCIM`, `Pictures`, `Movies`) through Android's folder
  picker, after an English explanation. Locking files from a granted
  folder then deletes the verified originals automatically — no
  consent popup, and no All files access needed. Grants are
  persistable and can be removed in Settings at any time. Android
  11+ does not allow granting the `Download` folder (or storage
  root / `Android/data`) this way, so files locked from Download
  still use the explanation + consent-dialog path; the Settings UI
  says so plainly.
- **Auto-delete originals (no popup) — optional, off by default:**
  Settings has an "Auto-delete originals (no popup)" switch. Turning
  it on shows an English explanation, then sends you to Android's
  system settings to grant **All files access**
  (`MANAGE_EXTERNAL_STORAGE`) — the only way Android lets an app
  delete other apps' gallery items without the consent popup. With
  it granted, locking deletes each verified original directly, with
  no popup and no explanation dialog; the lock animation still shows
  every file flying into the vault. Without the grant (or with the
  switch off) the explanation + consent-dialog path above is used.
  This is a powerful permission: Aaral only uses it to delete
  originals you lock, after their encrypted copies verify. Folder
  access (above) is the gentler alternative and the one intended for
  the Play Store build: file-encryption/locking apps *can* request
  `MANAGE_EXTERNAL_STORAGE` with a declaration, but approval is not
  guaranteed, so the Play build should rely on folder access and
  drop or gate this permission. It is included in this sideload test
  build at the user's request.
- **Lock / unlock animation:** locking shows the selected thumbnails
  flying into the vault lock one by one ("Locking 3 of 10…"), driven
  by real per-file progress from the encryption work; unlocking plays
  the reverse. It is not a decorative delay.
- The in-app gallery picker needs `READ_MEDIA_IMAGES` /
  `READ_MEDIA_VIDEO` (asked only when the picker opens, with an
  explanation first) so it can see real MediaStore items that Android
  can delete after locking. Decline it and the system Photo Picker /
  file picker still works — you then delete originals yourself.

## Google Drive backup (v0.4.0, optional)

Settings → "Connect Google Drive" links the vault to your own Google
Drive. What syncs is exactly the encrypted `.aaralbak` backup — into
the hidden **appDataFolder** (OAuth scope `drive.appdata`, so Aaral
cannot see any other Drive file), readable only with your 24-word
recovery key. Google cannot read it. After connecting, the backup
uploads automatically (debounced) after you lock, unlock or delete
files; if the vault locks first or Google needs interaction, it
stays pending and retries after the next unlock — it never pops
sign-in UI by itself. Settings also has **Back up now**, **Restore
from Drive** (recovery key + new PIN, replaces the vault atomically,
same guarantees as file restore), **Delete cloud backup** (purge)
and **Disconnect**. Restore from Drive is also offered on the setup
screen of a fresh install. The decoy vault never syncs and Drive
settings are hidden inside it. Access tokens are obtained per
operation via Google Identity and never stored. Since v0.6.1 the
connected account's email (Drive `about` endpoint, same
`drive.appdata` scope, display-only) is remembered and shown in
Settings as "Connected as <email>"; it is forgotten on disconnect.
An account connected before v0.6.1 shows its email after the next
connect or backup.

One-time setup by the developer is required: a Google Cloud project
with the Drive API enabled, an OAuth consent screen, and an Android
OAuth client for `app.aaral.vault` with the signing certificate's
SHA-1. The OAuth Client ID goes in `DriveConfig.CLIENT_ID`
(`android/.../drive/DriveConfig.kt`) or can be pasted in the app
when connecting. Until it is set, the app politely reports that
setup is still needed. Bangla step-by-step guide:
`drive-setup-guide.md` (delivered with the app). Note the current
test-signing SHA-1 is in that guide; a Play Store release key needs
its own Android OAuth client added.

This is why the app now has the INTERNET permission: offline core,
optional Drive sync. Nothing else is sent anywhere — no ads, no
analytics, no trackers, no developer server.

## Telegram backup (v0.6.0, optional)

Settings → "Connect Telegram" is a second backup medium beside
Google Drive; connect either one, or both — whichever is connected
syncs automatically after lock/unlock/delete (debounced, retried
after the next unlock, never popping login UI by itself). What
syncs is exactly the same encrypted `.aaralbak` backup, uploaded via
TDLib to a private **"Aaral Backup" channel** in your own Telegram
account (created on first backup; backups over Telegram's 2 GB
per-file limit are split into parts and rejoined on restore).
Telegram cannot read it — only your 24-word recovery key can open
it. **Honest warning:** if you lose the Telegram account or it is
banned, this copy of the backup is lost with it; keep the recovery
key safe and ideally a second copy elsewhere (e.g. Drive as well).

Login uses **your own api_id/api_hash** from my.telegram.org (API
development tools) — nothing is embedded in the app, the same rule
as TeleVault. Enter them in Settings, then your phone number, the
login code Telegram sends, and your 2FA password if you have one.
Credentials and the TDLib database key are stored encrypted with an
Android Keystore key; the TDLib session lives in app-private
storage with its database encrypted. Settings also has **Back up
now**, **Restore from Telegram** (recovery key + new PIN, atomic),
**Delete cloud backup** (deletes the backup messages from the
channel) and **Disconnect** (logs out and wipes the session and
stored credentials). Restore from Telegram is also offered on the
setup screen of a fresh install. The decoy vault never syncs and
Telegram settings are hidden inside it.

Since v0.6.1 Settings shows which Telegram account is connected:
TDLib `GetMe` provides the name, @username and phone number, and
the small profile photo is downloaded into the app-private cache
(`cacheDir/telegram-profile/`, round avatar in Settings; first
letter when the account has no photo). The identity is stored
encrypted with the same Keystore key as the credentials, refreshed
whenever Settings checks the live auth stage, and wiped — photo
included — on disconnect or when TDLib reports the session needs
login again. Entering api_id/api_hash alone no longer looks like
success: until login finishes, Settings says "Not connected —
login not finished", shows the waiting step, and offers **Continue
login** / **Remove api_id/api_hash**. A failed start (e.g. rejected
credentials) is also retryable instead of repeating a stale error.

TDLib is built from source at the pinned tdlib/td commit
`ba53e6aefe05047ca11c476bfad519c5d580e7d5` (TDLib 1.8.72, same pin
as TeleVault) into `tdlib-out/` at the repo root (`tdlib.jar` +
`libs/arm64-v8a/libtdjni.so`); `tdlib-out/` is gitignored and
binaries are never committed. To rebuild: clone tdlib/td at that
commit, run `example/android/build-openssl.sh` and
`build-tdlib.sh <sdk> <ndk> '' '' Java 26 arm64-v8a`, then copy the
jar and `libtdjni.so` into `tdlib-out/`. Note: the sandbox build
machine cannot link the usual LTO/`-Oz` RelWithDebInfo build (linker
OOM), so the shipped test APK uses a plain Release native build —
`libtdjni.so` is ~33 MB before APK compression, noticeably larger
than an LTO build would be.

## App disguise & intruder selfie (v0.5.0)

Both live in Settings inside the **real vault only** — a decoy session
shows neither, so it reveals nothing about them.

- **App disguise:** Settings → "App disguise" switches the
  home-screen / app-drawer name and icon between **Aaral** (default)
  and three plain disguises — **Calculator**, **Notes** and
  **Weather** — each a generic flat icon with no Aaral branding.
  Technically these are four `activity-alias` launcher components
  (exactly one enabled at a time; the new one is enabled before the
  old is disabled, so there is always a launcher entry, and the app
  is not killed by the switch). Before changing, Aaral warns in
  English that the existing home-screen shortcut may disappear (add
  the new icon from the app drawer), that you must remember the new
  name, and that you change it back in Settings → App disguise after
  unlocking the real vault. Honest limits: this only changes the
  launcher entry — Android Settings → Apps still lists the app as
  Aaral, and the package id stays `app.aaral.vault`. Some launchers
  take a few seconds to refresh the icon, and updating from v0.4.0
  may drop the old home-screen shortcut once (the launcher component
  changed); re-add it from the app drawer. Your PIN, files, decoy
  vault and recovery key are untouched by the disguise and by the
  update.
- **Intruder selfie (off by default):** Settings → "Intruder selfie"
  explains the feature first, then asks for the CAMERA permission;
  without the grant the switch stays off. From the **3rd consecutive
  wrong PIN** on, every further wrong PIN takes one front-camera
  photo (Camera2, no preview shown, small JPEG; the back camera is
  never used). The first two wrong PINs never photograph anyone.
  Because the vault is locked at that moment, photos cannot use the
  vault key: each is encrypted with a **separate device-bound
  Android Keystore key** (`aaral_intruder_key_v1`) into app-private
  storage, timestamp inside the ciphertext — plaintext never touches
  disk, and photos cannot be decrypted off this phone. At most 50
  are kept (oldest deleted first). After the next successful
  real-vault unlock Aaral tells you new photos were saved; Settings
  → "Intruder attempts" lists them with time and photo (decrypted in
  memory only), with per-photo and delete-all options. Camera
  failure is silent and never blocks PIN entry. Honest limits:
  Android may show its camera-in-use indicator (the green dot) while
  a photo is taken, so this is discreet, not completely secret; in
  the dark the photo may be too dark to recognise anyone; and
  wrong recovery phrases / fingerprint failures do not trigger it —
  only wrong PINs.

Settings → **User Guide** (real vault only, since it explains the
decoy vault and recovery key) is a step-by-step manual in 12
chapters — PIN setup, locking/unlocking, albums and tabs, decoy
vault, recovery key, backup and Drive sync, folder access and
auto-delete, fingerprint, app disguise, intruder selfie, and safety
warnings. It is the only bilingual part of the app: Bangla or
English, chosen inside the guide and remembered; the rest of the UI
stays English. Developed by AH Rasel.

## What v0.3 includes

Everything from v0.2.1, plus the phase-3 safety features:

- **24-word recovery key** (BIP39 phrase with checksum). On first opening
  the real vault after updating, Aaral offers setup: write the words down
  offline, verify a few of them, done. Settings warns until it is set up.
  The phrase itself is never stored; it derives a key that wraps a copy
  of the VMK in a recovery slot that is deliberately *not* device-bound.
- **Forgot PIN:** "Forgot PIN?" on the unlock screen opens the vault with
  the recovery key and forces a new PIN. Wrong phrases count toward the
  same lockout as wrong PINs.
- **Encrypted backup (.aaralbak):** export from Settings, restore on a
  fresh install ("Restore from encrypted backup" on the setup screen) or
  from Settings. The backup contains the vault's encrypted files, index
  and albums, encrypted again under a VMK-derived key; opening it needs
  the recovery key. Restore is atomic — extraction and validation happen
  in a staging directory, and a wrong phrase or damaged file leaves the
  existing vault untouched. Replacing a vault asks for explicit
  confirmation first. **The decoy vault is never included in a backup.**
- **Separate folders:** Photos, Videos and Documents (PDFs and other
  files) each have their own tab and never mix in one grid; search works
  inside the tab. Albums have the same three sections, and the gallery
  picker has separate Photos/Videos tabs. Existing files appear in the
  right folder automatically by type. The decoy vault has the same
  structure.
- **Decoy vault:** Settings (real vault only) sets a second PIN — it must
  differ from the real PIN — that opens a completely separate vault with
  its own key, files and albums. Locking, viewing and unlocking files all
  work there, so it looks and behaves like the real thing. Inside the
  decoy, recovery/backup/decoy/fingerprint settings are hidden, so it
  reveals nothing about the real vault. Fingerprint always opens the
  *real* vault; when a decoy is configured the fingerprint prompt no
  longer appears automatically on the unlock screen (button only), so it
  does not hint at the real vault. Wrong-PIN lockout is shared across
  both vaults and recovery attempts. Removing the decoy (real PIN
  required) deletes it and its files permanently.

## What v0.2.1 included

Everything from v0.2 (premium dark UI, albums, search, PDF viewer,
export/share, rename, fingerprint unlock, settings, `FLAG_SECURE`,
auto-lock, screenshot blocking, no INTERNET permission,
`allowBackup=false`), plus:

- **Reliable lock flow** with in-app gallery picker (multi-select,
  thumbnails, video duration badges) and verified-then-delete
  originals, as described above.
- **Unlock back to gallery** per file / multi-select / whole album.
- **In-vault video & audio playback** (play/pause/seek, FLAG_SECURE).
  Playback decrypts in chunks to an app-private temp file — big
  videos never sit in memory — deleted when the player closes, when
  the vault locks, and on app start.
- Grid badges: video/audio duration, PDF page count, file type.
- **English UI throughout** (PIN keypad digits, dates, messages).

## Permissions

- `USE_BIOMETRIC` (+ legacy `USE_FINGERPRINT` merged by AndroidX):
  optional fingerprint unlock. Normal/auto-granted.
- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`,
  `READ_MEDIA_VISUAL_USER_SELECTED`: in-app gallery picker (runtime,
  only when it opens). `READ_EXTERNAL_STORAGE` (maxSdk 32) is the
  same on older Android.
- `WRITE_EXTERNAL_STORAGE` (maxSdk 28): writing unlocked files back
  to Pictures/Downloads on Android 8–9 only.
- `INTERNET`: only for the optional Google Drive / Telegram backups
  above. With neither connected, nothing leaves the phone.
- `MANAGE_EXTERNAL_STORAGE`: only for the optional auto-delete
  switch (see above); folder access needs no permission at all
  beyond the per-folder grant you give.
- `CAMERA` (runtime, asked only when you turn on intruder selfie,
  with an explanation first): front-camera photo from the 3rd
  consecutive wrong PIN, encrypted on-device as described above.
  Off by default; `uses-feature camera required=false`, so phones
  without a front camera can still install and use the vault.

## How the encryption works

- A random 256-bit **Vault Master Key (VMK)** encrypts everything else.
- The VMK is wrapped by a key derived from your PIN with
  **Argon2id** (memory-hard; t=3, m=32 MiB, p=1, random salt —
  pure-Kotlin implementation in `crypto/Argon2id.kt`, verified
  against reference test vectors), and that blob is wrapped again by
  a **non-exportable Android Keystore key**. Because of the
  device-bound layer, vault files copied off the phone (USB, file
  manager, PC) cannot be brute-forced against the PIN offline — they
  can only be opened on this device with the PIN. Vaults created
  before v0.4 used PBKDF2-HMAC-SHA256 (600,000 iterations); their PIN
  slot (meta format v1) still opens with the same PIN and is
  migrated to Argon2id (meta v2, KDF parameters stored in the file)
  on first successful unlock. KDF parameters read from disk are
  sanity-bounded so a corrupt meta cannot force huge allocations.
- Each file gets its own random 256-bit **DEK**; file data is
  **AES-256-GCM** in 1 MiB chunks. Each chunk's nonce and AAD bind the
  header, chunk index and final-chunk flag, so reordering, splicing,
  truncation or tampering is detected instead of silently decrypting wrong.
- File names, metadata and thumbnails are encrypted too (HKDF-derived
  subkeys). On disk, files have random IDs — no original names in plaintext.
- Locking zeroizes keys in memory.

Optional fingerprint unlock adds a second VMK slot (`bio.bin`): the VMK
wrapped by a Keystore key that requires biometric authentication for every
use and is invalidated when a new fingerprint is enrolled, that blob
wrapped again by the device key. Changing the PIN re-wraps only the PIN
slot; the VMK and biometric slot are untouched.

The recovery slot (`recovery.bin`, real vault only) wraps the VMK under a
key derived from the 24-word BIP39 phrase (seed stretching + HKDF). It is
not device-bound, by design, so phrase + backup restore the vault on a
new phone. Backups (`.aaralbak`) carry the recovery slot in their header
and the vault's encrypted files re-encrypted under an HKDF(VMK) key,
streamed in chunks. The decoy vault has its own VMK, index and files in a
separate directory; PIN routing checks both slots without counting a
correct decoy entry as a failed real attempt, and lockout accounting is
shared.

Crypto core is pure Kotlin/JVM (`android/app/src/main/kotlin/app/aaral/vault/crypto`
and `.../vault/`) with unit tests in
`android/app/src/test/kotlin/app/aaral/vault/` (113 Kotlin tests, plus 62 Flutter widget tests in `test/`) covering
roundtrips, wrong PIN, tampering, chunk reordering, truncation, "copied
to another device" unlock failure, v0.1 → v0.2 index migration against a
real v0.1 vault fixture, albums, rename/search, PIN change, the biometric
slot, lock/unlock verification (hash-checked copies), index v3 metadata,
unlock naming/collision handling, BIP39 checksum vectors, decoy vault
isolation and lockout behaviour, forgot-PIN recovery, backup
export→restore roundtrip, wrong-phrase backup rejection, and failed
restore leaving the existing vault intact, original-location
metadata roundtrip/migration, unlock destination selection, and
backup preserving the origin folder, and unlock fallback for
small PNGs locked from non-gallery folders, Argon2id reference
vectors, PBKDF2→Argon2id slot migration, large files across chunk
boundaries, interrupted-import cleanup (no partial artefacts, index
unchanged), corrupt-index fail-closed behaviour, SAF
folder-access path mapping, disguise component selection (exactly
one launcher enabled, enable-before-disable switch order, current
disguise from PackageManager states), the intruder-selfie threshold
(3rd consecutive wrong PIN, off/no-permission never captures), the
encrypted intruder store (roundtrip, no plaintext on disk, deletion,
50-photo pruning, path-traversal and corrupt/foreign-entry
handling), wrong-PIN failure counting through VaultManager, and the v0.6.2 screenshot policy (default blocked, choice persisted across restart, decoy always blocked and unable to see/change the real choice, PIN/recovery screens and the locked state always blocked).

## Limitations of v0.6.2 (read before trusting it)

- **Recovery key = master key.** Anyone who has your 24 words can open
  the vault and any backup. Keep them written down offline, never in the
  phone. If you lose *both* the PIN and the recovery key, your files
  cannot be recovered — by anyone, including us. There is no reset.
- A backup is only as safe as where you keep it plus the recovery key;
  export a fresh one after locking important new files. The decoy vault
  is not backed up.
- The decoy vault hides the real vault from casual coercion, but it is
  not proof against forensic analysis of the phone (app data size, the
  second vault directory), and fingerprint unlock always opens the real
  vault — do not enable it if that is a risk for you.
- **Disguise and intruder selfie are casual-privacy features, not
  invisibility.** The disguise changes only the launcher name/icon
  (Android Settings still shows Aaral); intruder selfie may trigger
  Android's camera indicator (green dot) and can produce dark or
  blurry photos. Both need real-device verification — launcher icon
  refresh behaviour and front-camera capture vary by phone maker.
  Drive sync needs the one-time Google Cloud setup described above and
  real-device verification; until the OAuth Client ID is set it
  reports "not set up yet" and does nothing. Telegram backup needs
  your own api_id/api_hash and a real Telegram login, and likewise
  needs real-device verification (login flow, channel creation,
  upload/download, flood-wait behaviour); losing the Telegram
  account loses that backup copy.
- Deleting gallery originals needs your consent in Android's dialog
  unless you granted folder access for that folder or enabled
  auto-delete — no app can delete them silently without one of
  those grants. Copies in Google Photos backup,
  thumbnail caches, or Trash are outside Aaral's control; empty Trash
  yourself if you want them fully gone.
- **Video/audio playback temp file:** playback decrypts (chunked) to
  an app-private temp file (`filesDir/tmp`) because the player needs a
  seekable file. It is deleted when the player closes, when the vault
  locks, and on app start. It is never written to shared storage.
  The player has an always-visible ✕ close button (tapping the video
  brings the play/pause/seek controls back), and both it and the
  system back button return to the grid **without locking the
  vault** — auto-lock is suppressed for the whole playback, the same
  way it is for pickers and the share sheet. (Before v0.5.0 the
  player had no close button and returning from it locked the app;
  the photo and PDF viewers are in-app screens with a visible back
  button and never had this problem.)
- **PDF viewer temp file:** Android's `PdfRenderer` needs a seekable file
  descriptor, so viewing a PDF decrypts it to an app-private temp file
  (`filesDir/tmp`) for the viewing session. It is deleted when the viewer
  closes, when the vault locks, and on app start. It is never written to
  shared storage. Images and thumbnails are decrypted in memory only.
- **Share temp file:** sharing decrypts a copy into the app-private cache
  (`cacheDir/share`) so the receiving app can read it. It is deleted on
  lock, on the next share, and on app start. Once shared/exported, the
  file is plaintext outside Aaral's control — the app warns before both.
- The image viewer loads the whole decrypted image into memory (128 MiB
  cap) and may not apply EXIF rotation on some devices; thumbnails are
  rotated correctly.
- Test build, release-mode but signed with the debug key, minSdk 26
  (Android 8.0+). The arm64 APK does not install on old 32-bit phones.
- Not security-audited. "AES-256" alone does not make an app safe; key
  management and implementation details matter, and those still need
  review and real-device testing.

## Building

Requirements: Flutter (stable), JDK 17, Android SDK platform 36 +
build-tools 36.

```sh
flutter pub get
flutter analyze
cd android && ./gradlew :app:testDebugUnitTest   # crypto unit tests
cd .. && flutter build apk --debug               # or: cd android && ./gradlew :app:assembleDebug
```

Note: the debug/profile manifests deliberately omit the INTERNET
permission the Flutter template normally adds, so hot reload / debugger
attach will not work in debug builds. Use full rebuilds. (The release
manifest has INTERNET for the optional Drive/Telegram backup only.)

### Building inside the Muse sandbox

Java cannot reach the network in this sandbox (the egress proxy requires
preemptive auth, which Java's HttpURLConnection cannot do), so the
toolchain was assembled manually under `~/workspace/tools/`:

- Temurin JDK 17, Android SDK platform/build-tools 36 (component zips
  fetched with curl; `sdkmanager` cannot download), Flutter stable.
- Gradle 9.5.0 distribution fetched with curl and seeded into the wrapper
  cache (`GRADLE_USER_HOME=~/.gradle`).
- All Maven dependencies pre-fetched by `~/workspace/tools/fetch_maven.py`
  into `~/workspace/tools/local-maven`, with
  `~/.gradle/init.d/local-maven.gradle` redirecting Gradle repositories
  there. None of this is needed on a normal machine.
- NDK 28.2.13676358 and CMake 3.22.1 were also installed from component
  zips (Flutter's native-assets step requires them).
- Forked JVMs cannot open localhost sockets in this sandbox, so the
  Gradle daemon, Kotlin daemon and AGP's javac worker daemon cannot run.
  Builds therefore use `--no-daemon` with matching `GRADLE_OPTS`,
  in-process Kotlin compilation, and `GeneratedPluginRegistrant.java`
  (the only Java source) is compiled manually with `javac` into
  `build/app/intermediates/javac/debug/compileDebugJavaWithJavac/classes`,
  then Gradle runs with `-x compileDebugJavaWithJavac`. Source
  `~/workspace/tools/env.sh` first; `~/workspace/tools/build_loop.py`
  retries while pre-fetching any missing Maven artifacts.
- For the same socket reason, the crypto unit tests were compiled with
  the Kotlin compiler embeddable jar and run directly with JUnitCore
  (113 tests, all passing; `flutter test` runs the 62 Dart/widget tests) instead of the Gradle test worker. On a normal
  machine `./gradlew :app:testDebugUnitTest` runs the same tests.
- The resulting debug APK is ~151 MB because it is a universal debug
  build (all ABIs + JIT kernel blob). Release/split builds will be far
  smaller.

## Release signing & Play Store prep (phase 4)

Draft documents delivered with the app: `privacy-policy.md` (English
draft), `data-safety-draft.md` (Data Safety form answers) and
`drive-setup-guide.md` (Bangla). Before publishing:

1. **Create your own release keystore** (never commit it):
   `keytool -genkeypair -v -keystore aaral-release.jks -alias aaral
   -keyalg RSA -keysize 2048 -validity 10000`. Back it up offline —
   losing it means you can never update the app on Play again (Play
   App Signing can reset an upload key, but do not rely on that).
2. Point `android/app/build.gradle.kts` release signing at it via a
   `key.properties` file kept out of git (storeFile/storePassword/
   keyAlias/keyPassword), replacing the test keystore. Note: an APK
   signed with the release key will **not** install over the current
   test-signed build — testers must export a backup, uninstall, then
   restore. Add the release SHA-1 as a second Android OAuth client
   in Google Cloud so Drive sync keeps working.
3. Build the Play bundle: `flutter build appbundle --release`
   (AAB, per-ABI splits handled by Play). Verify with
   `bundletool` / Play Console internal testing first.
4. Decide on `MANAGE_EXTERNAL_STORAGE`: rely on folder access and
   remove/gate the permission, or submit the declaration for a
   file-encryption app and accept review risk.
5. Verify the name/trademark ("Aaral") and package id
   `app.aaral.vault` in Play Console — the package id cannot change
   after first release.
6. Publish the privacy policy at a public URL, fill Data Safety from
   the draft, and complete the OAuth consent-screen verification if
   Drive sync is offered to the public.

## Roadmap

See the MVP plan (`vault-app-mvp-plan.md`): phase 5 (app disguise,
intruder selfie) is in v0.5.0 for phone testing, on top of phase 4
(folder access, Drive sync, Argon2id, hardening, Play prep
documents) in v0.4.0; v1.0 follows after that feedback, release
signing and Play submission.
