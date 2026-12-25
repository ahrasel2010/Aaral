import 'dart:async';
import 'dart:convert' show base64Decode;
import 'dart:io' show File;
import 'dart:math' as math;

import 'package:flutter/gestures.dart';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import 'logo_image.dart';
import 'user_guide.dart';

void main() {
  runApp(const AaralApp());
}

// ---------------------------------------------------------------------------
// Theme: deep navy + muted gold, rounded cards, soft gradients.
// ---------------------------------------------------------------------------

const _kBg = Color(0xFF0B0F1A);
const _kSurface = Color(0xFF151C2E);
const _kSurface2 = Color(0xFF1D2740);
const _kAccent = Color(0xFFE3B778);
const _kAccentDeep = Color(0xFFC98F3D);
const _kOnAccent = Color(0xFF241A08);
const _kText = Color(0xFFF2F4FA);
const _kMuted = Color(0xFF9AA7C2);
const _kDanger = Color(0xFFFF7A72);
const _kBorder = Color(0xFF273354);

ThemeData _buildTheme() {
  final scheme = const ColorScheme.dark(
    primary: _kAccent,
    onPrimary: _kOnAccent,
    secondary: _kAccent,
    onSecondary: _kOnAccent,
    surface: _kSurface,
    onSurface: _kText,
    onSurfaceVariant: _kMuted,
    error: _kDanger,
    onError: Color(0xFF2A0E0C),
    outline: _kBorder,
    outlineVariant: _kBorder,
  );
  return ThemeData(
    brightness: Brightness.dark,
    colorScheme: scheme,
    useMaterial3: true,
    scaffoldBackgroundColor: _kBg,
    appBarTheme: const AppBarTheme(
      backgroundColor: _kBg,
      foregroundColor: _kText,
      elevation: 0,
      scrolledUnderElevation: 0,
      centerTitle: false,
      titleTextStyle: TextStyle(
        color: _kText,
        fontSize: 20,
        fontWeight: FontWeight.w700,
      ),
    ),
    cardTheme: CardThemeData(
      color: _kSurface,
      elevation: 0,
      margin: EdgeInsets.zero,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: const BorderSide(color: _kBorder, width: 0.7),
      ),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: const Color(0xFF10172A),
      indicatorColor: _kAccent.withValues(alpha: 0.18),
      elevation: 0,
      labelTextStyle: WidgetStateProperty.resolveWith(
        (states) => TextStyle(
          fontSize: 12.5,
          fontWeight: states.contains(WidgetState.selected)
              ? FontWeight.w700
              : FontWeight.w500,
          color: states.contains(WidgetState.selected) ? _kAccent : _kMuted,
        ),
      ),
      iconTheme: WidgetStateProperty.resolveWith(
        (states) => IconThemeData(
          color: states.contains(WidgetState.selected) ? _kAccent : _kMuted,
        ),
      ),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: _kSurface,
      hintStyle: const TextStyle(color: _kMuted),
      prefixIconColor: _kMuted,
      suffixIconColor: _kMuted,
      contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(color: _kBorder, width: 0.7),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(color: _kBorder, width: 0.7),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(color: _kAccent, width: 1.2),
      ),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        backgroundColor: _kAccent,
        foregroundColor: _kOnAccent,
        textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 13),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(
        foregroundColor: _kAccent,
        textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        foregroundColor: _kText,
        side: const BorderSide(color: _kBorder),
        textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600),
        padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 13),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
    ),
    floatingActionButtonTheme: const FloatingActionButtonThemeData(
      backgroundColor: _kAccent,
      foregroundColor: _kOnAccent,
      elevation: 4,
    ),
    dialogTheme: DialogThemeData(
      backgroundColor: _kSurface,
      elevation: 8,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      titleTextStyle: const TextStyle(
        color: _kText,
        fontSize: 19,
        fontWeight: FontWeight.w700,
      ),
      contentTextStyle: const TextStyle(
        color: _kMuted,
        fontSize: 15,
        height: 1.45,
      ),
    ),
    bottomSheetTheme: const BottomSheetThemeData(
      backgroundColor: _kSurface,
      elevation: 8,
      showDragHandle: true,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
    ),
    snackBarTheme: SnackBarThemeData(
      backgroundColor: _kSurface2,
      contentTextStyle: const TextStyle(color: _kText, fontSize: 14.5),
      behavior: SnackBarBehavior.floating,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
    ),
    popupMenuTheme: PopupMenuThemeData(
      color: _kSurface2,
      elevation: 8,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      textStyle: const TextStyle(color: _kText, fontSize: 15),
    ),
    listTileTheme: const ListTileThemeData(
      iconColor: _kAccent,
      textColor: _kText,
    ),
    dividerTheme: const DividerThemeData(color: _kBorder, thickness: 0.7),
    progressIndicatorTheme: const ProgressIndicatorThemeData(color: _kAccent),
    switchTheme: SwitchThemeData(
      thumbColor: WidgetStateProperty.resolveWith(
        (states) =>
            states.contains(WidgetState.selected) ? _kOnAccent : _kMuted,
      ),
      trackColor: WidgetStateProperty.resolveWith(
        (states) =>
            states.contains(WidgetState.selected) ? _kAccent : _kSurface2,
      ),
      trackOutlineColor: const WidgetStatePropertyAll(_kBorder),
    ),
    chipTheme: ChipThemeData(
      backgroundColor: _kSurface,
      selectedColor: _kAccent.withValues(alpha: 0.2),
      side: const BorderSide(color: _kBorder),
      labelStyle: const TextStyle(color: _kText, fontSize: 14),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      showCheckmark: false,
    ),
  );
}

/// Lets the native side ask the UI a question mid-operation (the
/// explanation dialog shown just before Android's delete popup).
final _navigatorKey = GlobalKey<NavigatorState>();

class AaralApp extends StatelessWidget {
  const AaralApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      navigatorKey: _navigatorKey,
      title: 'Aaral',
      debugShowCheckedModeBanner: false,
      theme: _buildTheme(),
      home: const RootScreen(),
    );
  }
}

// ---------------------------------------------------------------------------
// Models
// ---------------------------------------------------------------------------

/// The three always-separate folders of the vault. Photos, videos and
/// documents never mix in one grid: each has its own tab, album filter
/// and picker tab. Existing files land in the right folder by type.
enum VaultCategory {
  photos('Photos', Icons.photo_outlined, Icons.photo_rounded),
  videos('Videos', Icons.movie_outlined, Icons.movie_rounded),
  documents('Documents', Icons.folder_outlined, Icons.folder_rounded);

  final String label;
  final IconData icon;
  final IconData selectedIcon;
  const VaultCategory(this.label, this.icon, this.selectedIcon);
}

class VaultItem {
  final String id;
  final String name;
  final String mime;
  final int size;
  final int addedAt;
  final bool hasThumb;
  final String? albumId;
  final int durationMs;
  final int pageCount;

  const VaultItem({
    required this.id,
    required this.name,
    required this.mime,
    required this.size,
    required this.addedAt,
    required this.hasThumb,
    required this.albumId,
    this.durationMs = 0,
    this.pageCount = 0,
  });

  factory VaultItem.fromMap(Map<String, dynamic> m) => VaultItem(
    id: m['id'] as String,
    name: (m['name'] as String?) ?? 'Untitled file',
    mime: (m['mime'] as String?) ?? '',
    size: (m['size'] as num?)?.toInt() ?? 0,
    addedAt: (m['addedAt'] as num?)?.toInt() ?? 0,
    hasThumb: m['hasThumb'] as bool? ?? false,
    albumId: m['albumId'] as String?,
    durationMs: (m['durationMs'] as num?)?.toInt() ?? 0,
    pageCount: (m['pageCount'] as num?)?.toInt() ?? 0,
  );

  bool get isImage => mime.startsWith('image/');
  bool get isPdf =>
      mime == 'application/pdf' || name.toLowerCase().endsWith('.pdf');
  bool get isVideo => mime.startsWith('video/');
  bool get isAudio => mime.startsWith('audio/');

  VaultCategory get category => isImage
      ? VaultCategory.photos
      : isVideo
      ? VaultCategory.videos
      : VaultCategory.documents;

  String get extension {
    final dot = name.lastIndexOf('.');
    if (dot < 0 || dot == name.length - 1) return '';
    return name.substring(dot + 1).toUpperCase();
  }

  VaultItem copyWith({String? name, String? albumId, bool clearAlbum = false}) {
    return VaultItem(
      id: id,
      name: name ?? this.name,
      mime: mime,
      size: size,
      addedAt: addedAt,
      hasThumb: hasThumb,
      albumId: clearAlbum ? null : (albumId ?? this.albumId),
      durationMs: durationMs,
      pageCount: pageCount,
    );
  }
}

class Album {
  final String id;
  final String name;
  final int createdAt;
  final int count;

  const Album({
    required this.id,
    required this.name,
    required this.createdAt,
    required this.count,
  });

  factory Album.fromMap(Map<String, dynamic> m) => Album(
    id: m['id'] as String,
    name: (m['name'] as String?) ?? 'Untitled album',
    createdAt: (m['createdAt'] as num?)?.toInt() ?? 0,
    count: (m['count'] as num?)?.toInt() ?? 0,
  );
}

class BiometricStatus {
  final bool available;
  final bool enabled;

  /// Internal: when a decoy vault exists the fingerprint prompt must not
  /// auto-appear on the unlock screen (it would hint at the real vault).
  final bool decoyConfigured;
  const BiometricStatus({
    required this.available,
    required this.enabled,
    this.decoyConfigured = false,
  });
  static const none = BiometricStatus(available: false, enabled: false);
}

class VaultSettings {
  final int autoLockSec;
  final String version;

  /// True when the current session is the decoy vault. Sensitive
  /// settings (recovery key, decoy setup, backup, fingerprint) are
  /// hidden then, so the decoy reveals nothing about the real vault.
  final bool decoy;
  final bool hasRecovery;
  final bool decoyConfigured;

  /// Popup-free auto-delete of originals after locking. Only takes
  /// effect when [allFilesAccess] is also granted; otherwise Android's
  /// consent dialog is shown as before.
  final bool autoDeleteOriginals;
  final bool allFilesAccess;
  final bool autoDeleteSupported;

  /// Folders granted through Android's folder picker, as
  /// (uri, label) pairs. Locking from these needs no delete popup.
  final List<(String, String)> folderAccess;

  /// Optional Google Drive sync (real vault only).
  final bool driveConfigured;
  final bool driveConnected;
  final int driveLastBackupMs;

  /// Email of the connected Google account, once known (learned on
  /// connect/backup). Null in a decoy session and before the first
  /// successful Drive operation of this version.
  final String? driveEmail;

  /// Optional Telegram backup (real vault only), beside Drive.
  /// Either medium, or both, may be connected.
  final bool telegramConfigured;
  final bool telegramConnected;
  final int telegramLastBackupMs;

  /// Which Telegram account is connected (name, username without
  /// "@", phone with "+", cached profile-photo path in the
  /// app-private cache). All null in a decoy session, before login
  /// finishes, and after disconnect.
  final String? telegramAccountName;
  final String? telegramAccountUsername;
  final String? telegramAccountPhone;
  final String? telegramAccountPhotoPath;

  /// App disguise + intruder selfie (real vault only; neutral
  /// defaults in a decoy session so nothing is revealed there).
  /// [disguise] is aaral | calculator | notes | weather.
  final String disguise;
  final bool intruderEnabled;
  final bool cameraPermission;
  final int intruderCount;
  final int intruderNewCount;

  /// User Guide language: 'bn' (default) or 'en'. Only the guide is
  /// bilingual; the rest of the UI stays English.
  final String guideLanguage;

  /// "Block screenshots" switch (v0.6.2), default ON. Real vault
  /// only: a decoy session always reports true (the switch is hidden
  /// there and screenshots always stay blocked in the decoy), so the
  /// real choice never leaks into the decoy.
  final bool blockScreenshots;
  const VaultSettings({
    required this.autoLockSec,
    required this.version,
    this.decoy = false,
    this.hasRecovery = false,
    this.decoyConfigured = false,
    this.autoDeleteOriginals = false,
    this.allFilesAccess = false,
    this.autoDeleteSupported = false,
    this.folderAccess = const [],
    this.driveConfigured = false,
    this.driveConnected = false,
    this.driveLastBackupMs = 0,
    this.driveEmail,
    this.telegramConfigured = false,
    this.telegramConnected = false,
    this.telegramLastBackupMs = 0,
    this.telegramAccountName,
    this.telegramAccountUsername,
    this.telegramAccountPhone,
    this.telegramAccountPhotoPath,
    this.disguise = 'aaral',
    this.intruderEnabled = false,
    this.cameraPermission = false,
    this.intruderCount = 0,
    this.intruderNewCount = 0,
    this.guideLanguage = 'bn',
    this.blockScreenshots = true,
  });
}

/// One saved intruder-selfie attempt (metadata only; the photo itself
/// is fetched separately and decrypted in memory for display).
class IntruderAttempt {
  final String id;
  final int timestampMs;
  const IntruderAttempt({required this.id, required this.timestampMs});
}

/// Launcher identities for the app disguise: (id, label).
const disguiseOptions = <(String, String)>[
  ('aaral', 'Aaral'),
  ('calculator', 'Calculator'),
  ('notes', 'Notes'),
  ('weather', 'Weather'),
];

String disguiseLabel(String id) => disguiseOptions
    .firstWhere((o) => o.$1 == id, orElse: () => ('aaral', 'Aaral'))
    .$2;

class ImportResult {
  final int imported;
  final int failed;

  /// deleted | partial | kept | declined | unsupported | none
  final String deleteStatus;
  const ImportResult(this.imported, this.failed, this.deleteStatus);
}

/// Honest end-of-animation label + success flag for a lock batch
/// (v0.6.5). "Locked safely" alone is only claimed when the
/// originals really are gone; when originals remain in the
/// gallery / file manager the label says so plainly instead of
/// implying the files now exist only inside the vault.
(String, bool) lockCompletion(ImportResult r) {
  if (r.imported <= 0) return ('Could not lock', false);
  final failedSuffix = r.failed > 0 ? ' (${r.failed} could not be locked)' : '';
  return switch (r.deleteStatus) {
    'deleted' => (
      'Locked safely — originals deleted$failedSuffix',
      r.failed == 0,
    ),
    'partial' => (
      'Locked in vault — some originals still in gallery / Files'
          '$failedSuffix',
      false,
    ),
    'kept' => (
      'Locked in vault — originals kept in gallery / Files$failedSuffix',
      false,
    ),
    'declined' => (
      'Locked in vault — originals still in gallery / Files'
          '$failedSuffix',
      false,
    ),
    'unsupported' => (
      'Locked in vault — delete originals yourself from Files'
          '$failedSuffix',
      false,
    ),
    _ => ('Locked safely in the vault$failedSuffix', r.failed == 0),
  };
}

class UnlockResult {
  final int unlocked;
  final int failed;
  final String? destination;

  /// Files that could not go back to their original folder and landed
  /// in Pictures/Aaral or Download/Aaral instead.
  final int fallback;

  /// Plain-English reason the first failed file could not be
  /// unlocked, when any failed.
  final String? reason;
  const UnlockResult(
    this.unlocked,
    this.failed,
    this.destination, [
    this.fallback = 0,
    this.reason,
  ]);
}

/// One photo/video in the phone gallery, shown in the in-app picker.
class GalleryItem {
  final String uri;
  final String name;
  final String mime;
  final int size;
  final int dateAdded;
  final bool isVideo;
  final int durationMs;

  const GalleryItem({
    required this.uri,
    required this.name,
    required this.mime,
    required this.size,
    required this.dateAdded,
    required this.isVideo,
    required this.durationMs,
  });

  factory GalleryItem.fromMap(Map<String, dynamic> m) => GalleryItem(
    uri: m['uri'] as String,
    name: (m['name'] as String?) ?? 'file',
    mime: (m['mime'] as String?) ?? '',
    size: (m['size'] as num?)?.toInt() ?? 0,
    dateAdded: (m['dateAdded'] as num?)?.toInt() ?? 0,
    isVideo: m['isVideo'] as bool? ?? false,
    durationMs: (m['durationMs'] as num?)?.toInt() ?? 0,
  );
}

// ---------------------------------------------------------------------------
// MethodChannel bridge. Plaintext bytes returned here are only for display
// (thumbnail / viewer) and are never written to disk by the UI layer.
// ---------------------------------------------------------------------------

/// Real lock/unlock progress reported by the native side, one event
/// per finished file. Drives the lock animation overlay.
class LockProgress {
  final String op; // lock | unlock
  final String phase; // encrypt | delete | decrypt
  final int done;
  final int total;
  const LockProgress(this.op, this.phase, this.done, this.total);
}

class VaultChannel {
  static const _channel = MethodChannel('app.aaral.vault/channel');

  final _progressController = StreamController<LockProgress>.broadcast();
  Stream<LockProgress> get progress => _progressController.stream;

  VaultChannel() {
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'progress') {
        final m = Map<String, dynamic>.from(call.arguments as Map);
        _progressController.add(
          LockProgress(
            m['op'] as String? ?? '',
            m['phase'] as String? ?? '',
            (m['done'] as num?)?.toInt() ?? 0,
            (m['total'] as num?)?.toInt() ?? 0,
          ),
        );
      }
      if (call.method == 'confirmDeleteOriginals') {
        // The encrypted copies are verified. Mode "consent": Android
        // is about to show its own "Allow delete?" popup. Mode
        // "allFiles" (v0.6.5, documents): All files access is
        // granted but auto-delete is off in Settings, so this dialog
        // is the consent for using it. Explain first, in plain
        // English, and let the user keep the originals instead.
        final args = call.arguments is Map
            ? Map<String, dynamic>.from(call.arguments as Map)
            : const <String, dynamic>{};
        final allFiles = args['mode'] == 'allFiles';
        final context = _navigatorKey.currentContext;
        if (context == null) return !allFiles;
        final yes = await showDialog<bool>(
          context: context,
          barrierDismissible: false,
          builder: (context) => AlertDialog(
            icon: const Icon(
              Icons.lock_outline_rounded,
              color: _kAccent,
              size: 34,
            ),
            title: const Text('Permission needed to lock your files'),
            content: Text(
              allFiles
                  ? 'Your files are encrypted and safely stored in the '
                        'vault. Aaral has All files access on this phone, '
                        'but auto-delete is off in Settings. Tap Continue '
                        'to remove the originals from your gallery / '
                        'Files now (Android may still ask once more for '
                        'some files), or Keep originals to leave them '
                        'where they are.'
                  : 'Your files are encrypted and safely stored in the '
                        'vault. Please allow permission on the next screen '
                        'so Aaral can remove the originals from your '
                        'gallery / Files.',
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Keep originals'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('Continue'),
              ),
            ],
          ),
        );
        return yes ?? false;
      }
      return null;
    });
  }

  /// > 0 while a system UI (picker, share sheet, export dialog, biometric
  /// prompt) is open. Auto-lock must not fire during that time, because
  /// those flows also pause the app.
  int systemUiDepth = 0;

  Future<T> _guardSystemUi<T>(Future<T> Function() body) async {
    systemUiDepth++;
    try {
      return await body();
    } finally {
      systemUiDepth--;
    }
  }

  Future<bool> vaultExists() async =>
      await _channel.invokeMethod<bool>('vaultExists') ?? false;

  Future<bool> createVault(String pin) async =>
      await _channel.invokeMethod<bool>('createVault', {'pin': pin}) ?? false;

  /// Returns (status, untilEpochMs, decoy): status is ok | wrong | locked.
  Future<(String, int?, bool)> unlock(String pin) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('unlock', {
      'pin': pin,
    });
    return (
      r?['status'] as String? ?? 'wrong',
      (r?['until'] as num?)?.toInt(),
      r?['decoy'] as bool? ?? false,
    );
  }

  /// status: ok | cancelled | unavailable | error | invalidated
  Future<String> unlockBiometric() => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'unlockBiometric',
    );
    return r?['status'] as String? ?? 'error';
  });

  Future<BiometricStatus> biometricStatus() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'biometricStatus',
    );
    return BiometricStatus(
      available: r?['available'] as bool? ?? false,
      enabled: r?['enabled'] as bool? ?? false,
      decoyConfigured: r?['decoyConfigured'] as bool? ?? false,
    );
  }

  /// Must be called while unlocked. status: ok | cancelled | unavailable | error
  Future<String> enableBiometric() => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'enableBiometric',
    );
    return r?['status'] as String? ?? 'error';
  });

  Future<bool> disableBiometric() async =>
      await _channel.invokeMethod<bool>('disableBiometric') ?? false;

  Future<bool> lock() async =>
      await _channel.invokeMethod<bool>('lock') ?? false;

  Future<List<VaultItem>> listItems() async {
    final raw = await _channel.invokeListMethod<dynamic>('listItems') ?? [];
    return raw
        .map((e) => VaultItem.fromMap(Map<String, dynamic>.from(e as Map)))
        .toList();
  }

  Future<List<Album>> listAlbums() async {
    final raw = await _channel.invokeListMethod<dynamic>('listAlbums') ?? [];
    return raw
        .map((e) => Album.fromMap(Map<String, dynamic>.from(e as Map)))
        .toList();
  }

  Future<Album> createAlbum(String name) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('createAlbum', {
      'name': name,
    });
    return Album.fromMap(r ?? const {});
  }

  Future<bool> renameAlbum(String id, String name) async =>
      await _channel.invokeMethod<bool>('renameAlbum', {
        'id': id,
        'name': name,
      }) ??
      false;

  Future<bool> deleteAlbum(String id, {required bool deleteFiles}) async =>
      await _channel.invokeMethod<bool>('deleteAlbum', {
        'id': id,
        'deleteFiles': deleteFiles,
      }) ??
      false;

  Future<bool> moveItem(String id, String? albumId) async =>
      await _channel.invokeMethod<bool>('moveItem', {
        'id': id,
        'albumId': albumId,
      }) ??
      false;

  Future<bool> renameItem(String id, String name) async =>
      await _channel.invokeMethod<bool>('renameItem', {
        'id': id,
        'name': name,
      }) ??
      false;

  Future<Uint8List?> thumbnail(String id) =>
      _channel.invokeMethod<Uint8List>('getThumbnail', {'id': id});

  Future<Uint8List?> fileBytes(String id) =>
      _channel.invokeMethod<Uint8List>('getFileBytes', {'id': id});

  Future<bool> deleteItem(String id) async =>
      await _channel.invokeMethod<bool>('deleteItem', {'id': id}) ?? false;

  Future<ImportResult> pickAndImport({required String kind, String? albumId}) =>
      _guardSystemUi(() async {
        final r = await _channel.invokeMapMethod<String, dynamic>(
          'pickAndImport',
          {'kind': kind, 'albumId': albumId},
        );
        return ImportResult(
          (r?['imported'] as num?)?.toInt() ?? 0,
          (r?['failed'] as num?)?.toInt() ?? 0,
          r?['deleteStatus'] as String? ?? 'none',
        );
      });

  Future<({bool images, bool videos})> galleryPermissionStatus() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'galleryPermissionStatus',
    );
    return (
      images: r?['images'] as bool? ?? false,
      videos: r?['videos'] as bool? ?? false,
    );
  }

  Future<({bool images, bool videos})> requestGalleryPermission() =>
      _guardSystemUi(() async {
        final r = await _channel.invokeMapMethod<String, dynamic>(
          'requestGalleryPermission',
        );
        return (
          images: r?['images'] as bool? ?? false,
          videos: r?['videos'] as bool? ?? false,
        );
      });

  Future<List<GalleryItem>> listGalleryMedia({
    int limit = 300,
    int offset = 0,
  }) async {
    final raw =
        await _channel.invokeListMethod<dynamic>('listGalleryMedia', {
          'limit': limit,
          'offset': offset,
        }) ??
        [];
    return raw
        .map((e) => GalleryItem.fromMap(Map<String, dynamic>.from(e as Map)))
        .toList();
  }

  Future<Uint8List?> galleryThumbnail(String uri) =>
      _channel.invokeMethod<Uint8List>('galleryThumbnail', {'uri': uri});

  /// Encrypts the selected gallery items into the vault, verifies each
  /// copy, then asks Android (consent dialog) to delete the originals.
  Future<ImportResult> lockMedia(List<String> uris, {String? albumId}) =>
      _guardSystemUi(() async {
        final r = await _channel.invokeMapMethod<String, dynamic>('lockMedia', {
          'uris': uris,
          'albumId': albumId,
        });
        return ImportResult(
          (r?['imported'] as num?)?.toInt() ?? 0,
          (r?['failed'] as num?)?.toInt() ?? 0,
          r?['deleteStatus'] as String? ?? 'none',
        );
      });

  /// Decrypts items back to Pictures/Aaral (media) or Download/Aaral
  /// (files), verifies the written copy, then removes the vault copy.
  Future<UnlockResult> unlockItems(List<String> ids) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('unlockItems', {
      'ids': ids,
    });
    return UnlockResult(
      (r?['unlocked'] as num?)?.toInt() ?? 0,
      (r?['failed'] as num?)?.toInt() ?? 0,
      r?['destination'] as String?,
      (r?['fallback'] as num?)?.toInt() ?? 0,
      r?['reason'] as String?,
    );
  }

  /// Android 8-9 only; resolves true immediately on newer versions.
  Future<bool> requestLegacyWritePermission() => _guardSystemUi(
    () async =>
        await _channel.invokeMethod<bool>('requestLegacyWritePermission') ??
        false,
  );

  /// Plays a locked video/audio inside the vault (native player).
  /// Opens the native video/audio player. The future completes only
  /// when the player closes (close button or system back), so the
  /// system-UI guard stays up for the whole playback and auto-lock
  /// does not fire while MainActivity is paused behind the player —
  /// returning from a video must not lock the vault.
  Future<String> playMedia(String id) => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>('playMedia', {
      'id': id,
    });
    return r?['status'] as String? ?? 'error';
  });

  /// status: ok | cancelled | error
  Future<String> exportItem(String id) => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>('exportItem', {
      'id': id,
    });
    return r?['status'] as String? ?? 'error';
  });

  /// status: ok | error
  Future<String> shareItem(String id) => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>('shareItem', {
      'id': id,
    });
    return r?['status'] as String? ?? 'error';
  });

  /// Returns page count. Throws PlatformException on error.
  Future<int> openPdf(String id) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('openPdf', {
      'id': id,
    });
    return (r?['pages'] as num?)?.toInt() ?? 0;
  }

  Future<Uint8List?> renderPdfPage(String id, int page, int width) =>
      _channel.invokeMethod<Uint8List>('renderPdfPage', {
        'id': id,
        'page': page,
        'width': width,
      });

  Future<bool> closePdf(String id) async =>
      await _channel.invokeMethod<bool>('closePdf', {'id': id}) ?? false;

  /// status: ok | wrong | error
  Future<String> changePin(String oldPin, String newPin) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('changePin', {
      'oldPin': oldPin,
      'newPin': newPin,
    });
    return r?['status'] as String? ?? 'error';
  }

  Future<VaultSettings> getSettings() async {
    final r = await _channel.invokeMapMethod<String, dynamic>('getSettings');
    return VaultSettings(
      autoLockSec: (r?['autoLockSec'] as num?)?.toInt() ?? 0,
      version: r?['version'] as String? ?? '',
      decoy: r?['decoy'] as bool? ?? false,
      hasRecovery: r?['hasRecovery'] as bool? ?? false,
      decoyConfigured: r?['decoyConfigured'] as bool? ?? false,
      autoDeleteOriginals: r?['autoDeleteOriginals'] as bool? ?? false,
      allFilesAccess: r?['allFilesAccess'] as bool? ?? false,
      autoDeleteSupported: r?['autoDeleteSupported'] as bool? ?? false,
      folderAccess: ((r?['folderAccess'] as List?) ?? const []).map((e) {
        final m = Map<String, dynamic>.from(e as Map);
        return (m['uri'] as String? ?? '', m['label'] as String? ?? '');
      }).toList(),
      driveConfigured: r?['driveConfigured'] as bool? ?? false,
      driveConnected: r?['driveConnected'] as bool? ?? false,
      driveLastBackupMs: (r?['driveLastBackupMs'] as num?)?.toInt() ?? 0,
      driveEmail: r?['driveEmail'] as String?,
      telegramConfigured: r?['telegramConfigured'] as bool? ?? false,
      telegramConnected: r?['telegramConnected'] as bool? ?? false,
      telegramLastBackupMs: (r?['telegramLastBackupMs'] as num?)?.toInt() ?? 0,
      telegramAccountName: r?['telegramAccountName'] as String?,
      telegramAccountUsername: r?['telegramAccountUsername'] as String?,
      telegramAccountPhone: r?['telegramAccountPhone'] as String?,
      telegramAccountPhotoPath: r?['telegramAccountPhotoPath'] as String?,
      disguise: r?['disguise'] as String? ?? 'aaral',
      intruderEnabled: r?['intruderEnabled'] as bool? ?? false,
      cameraPermission: r?['cameraPermission'] as bool? ?? false,
      intruderCount: (r?['intruderCount'] as num?)?.toInt() ?? 0,
      intruderNewCount: (r?['intruderNewCount'] as num?)?.toInt() ?? 0,
      guideLanguage: r?['guideLanguage'] as String? ?? 'bn',
      blockScreenshots: r?['blockScreenshots'] as bool? ?? true,
    );
  }

  Future<bool> setAutoLock(int sec) async =>
      await _channel.invokeMethod<bool>('setAutoLock', {'sec': sec}) ?? false;

  /// Turns screenshot blocking on/off (real vault only; the native
  /// side refuses in a decoy/locked session). Applies immediately —
  /// no restart. Returns the value now in effect as reported to
  /// this session.
  Future<bool> setBlockScreenshots(bool block) async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'setBlockScreenshots',
      {'block': block},
    );
    return r?['blockScreenshots'] as bool? ?? block;
  }

  /// Tells the native side a PIN-entry / recovery-key screen is (or
  /// is no longer) visible. Those screens always block screenshots,
  /// whatever the Settings switch says. Static + error-swallowing:
  /// guards fire from initState/dispose and must never crash the UI.
  static Future<void> reportSensitiveScreen(bool sensitive) async {
    try {
      await _channel.invokeMethod<bool>('setSensitiveScreen', {
        'sensitive': sensitive,
      });
    } catch (_) {
      // No native side (tests) or channel gone: the window starts
      // FLAG_SECURE and only this report can relax it, so failing
      // closed is the safe direction.
    }
  }

  /// Turns popup-free auto-delete on/off. Turning it on without All
  /// files access opens Android's system settings; the future completes
  /// when the user returns, with whether access was granted.
  Future<({bool enabled, bool allFilesAccess})> setAutoDeleteOriginals(
    bool enabled,
  ) => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'setAutoDeleteOriginals',
      {'enabled': enabled},
    );
    return (
      enabled: r?['enabled'] as bool? ?? enabled,
      allFilesAccess: r?['allFilesAccess'] as bool? ?? false,
    );
  });

  // ---- recovery key / decoy vault / backup (real vault only) -------------

  Future<bool> verifyRealPin(String pin) async =>
      await _channel.invokeMethod<bool>('verifyRealPin', {'pin': pin}) ?? false;

  Future<List<String>> generateRecoveryPhrase() async {
    final raw =
        await _channel.invokeListMethod<dynamic>('generateRecoveryPhrase') ??
        [];
    return raw.map((e) => e.toString()).toList();
  }

  /// status: ok | invalid
  Future<String> setupRecovery(String phrase) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('setupRecovery', {
      'phrase': phrase,
    });
    return r?['status'] as String? ?? 'error';
  }

  /// status: ok | wrong | same | exists
  Future<String> setupDecoy(String realPin, String decoyPin) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('setupDecoy', {
      'realPin': realPin,
      'decoyPin': decoyPin,
    });
    return r?['status'] as String? ?? 'error';
  }

  /// status: ok | wrong
  Future<String> removeDecoy(String realPin) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('removeDecoy', {
      'realPin': realPin,
    });
    return r?['status'] as String? ?? 'error';
  }

  /// Forgot-PIN recovery. Returns (status, untilEpochMs).
  Future<(String, int?)> recoverWithPhrase(String phrase) async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'recoverWithPhrase',
      {'phrase': phrase},
    );
    return (r?['status'] as String? ?? 'wrong', (r?['until'] as num?)?.toInt());
  }

  /// status: ok | same (new PIN equals the decoy PIN)
  Future<String> resetPinAfterRecovery(String pin) async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'resetPinAfterRecovery',
      {'pin': pin},
    );
    return r?['status'] as String? ?? 'error';
  }

  /// status: ok | cancelled | noRecovery | error
  Future<String> exportBackup() => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>('exportBackup');
    return r?['status'] as String? ?? 'error';
  });

  /// status: ok | cancelled | wrongPhrase | corrupt | samePin | error
  Future<String> importBackup(String phrase, String newPin) =>
      _guardSystemUi(() async {
        final r = await _channel.invokeMapMethod<String, dynamic>(
          'importBackup',
          {'phrase': phrase, 'newPin': newPin},
        );
        return r?['status'] as String? ?? 'error';
      });

  // ---- folder access (popup-free locking from granted folders) -----------

  /// Opens Android's folder picker. status: ok | cancelled | error
  Future<({String status, String? label})> pickFolderAccess() =>
      _guardSystemUi(() async {
        final r = await _channel.invokeMapMethod<String, dynamic>(
          'pickFolderAccess',
        );
        return (
          status: r?['status'] as String? ?? 'error',
          label: r?['label'] as String?,
        );
      });

  Future<String> removeFolderAccess(String uri) async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'removeFolderAccess',
      {'uri': uri},
    );
    return r?['status'] as String? ?? 'error';
  }

  // ---- Google Drive sync (optional) ----------------------------------------
  // Statuses: ok | cancelled | notConfigured | needsSignIn | busy |
  // noRecovery | noBackup | locked | wrongPhrase | corrupt | samePin |
  // error. Only the encrypted backup is ever transferred.

  /// Returns (status, connected account email when known).
  Future<({String status, String? email})> driveConnect({String? clientId}) =>
      _guardSystemUi(() async {
        // No short timeout: Google sign-in waits for the user.
        final r = await _driveCall('driveConnect', {
          'clientId': clientId,
        }, const Duration(minutes: 10));
        return (
          status: r?['status'] as String? ?? 'error',
          email: r?['accountEmail'] as String?,
        );
      });

  /// Drive calls never throw either (v0.6.3 audit): every failure
  /// becomes an 'error' status the flow turns into a message.
  Future<Map<String, dynamic>?> _driveCall(
    String method, [
    Map<String, dynamic>? args,
    Duration timeout = const Duration(minutes: 5),
  ]) async {
    try {
      return await _channel
          .invokeMapMethod<String, dynamic>(method, args)
          .timeout(timeout);
    } catch (_) {
      return const {'status': 'error'};
    }
  }

  Future<String> driveDisconnect() async {
    final r = await _driveCall('driveDisconnect');
    return r?['status'] as String? ?? 'error';
  }

  Future<String> driveBackupNow() => _guardSystemUi(() async {
    final r = await _driveCall(
      'driveBackupNow',
      null,
      const Duration(hours: 2),
    );
    return r?['status'] as String? ?? 'error';
  });

  Future<String> driveDeleteBackup() => _guardSystemUi(() async {
    final r = await _driveCall('driveDeleteBackup');
    return r?['status'] as String? ?? 'error';
  });

  Future<String> driveRestore(String phrase, String newPin) =>
      _guardSystemUi(() async {
        final r = await _driveCall('driveRestore', {
          'phrase': phrase,
          'newPin': newPin,
        }, const Duration(hours: 2));
        return r?['status'] as String? ?? 'error';
      });

  // ---- Telegram backup (optional, second medium beside Drive) -----------
  // Each user enters their own api_id/api_hash from my.telegram.org;
  // nothing is embedded. Statuses: ok | waitPhone | waitCode |
  // waitPassword | notConfigured | badCredentials | notConnected |
  // noRecovery | noBackup | locked | wrongPhrase | corrupt | error.
  // The map also carries stage/configured/connected/accountName/
  // accountUsername/accountPhone/accountPhotoPath/lastBackupMs/
  // error, so Settings can show exactly which account is connected
  // (or which login step is still waiting). Only the encrypted
  // backup is transferred.

  /// Every Telegram call is time-bounded and never throws: a stuck
  /// native side must surface as a plain error the UI can show,
  /// not as a button that silently does nothing (v0.6.3).
  Future<Map<String, dynamic>> _telegramCall(
    String method, [
    Map<String, dynamic>? args,
    Duration timeout = const Duration(seconds: 60),
  ]) => _guardSystemUi(() async {
    try {
      final r = await _channel
          .invokeMapMethod<String, dynamic>(method, args)
          .timeout(timeout);
      return r ?? const {'status': 'error', 'stage': 'error'};
    } on TimeoutException {
      return const {
        'status': 'error',
        'stage': 'timeout',
        'error':
            'Telegram did not respond in time. Check your internet '
            'connection and try again.',
      };
    } catch (_) {
      return const {
        'status': 'error',
        'stage': 'error',
        'error': 'Something went wrong with Telegram. Try again.',
      };
    }
  });

  Future<Map<String, dynamic>> telegramStatus() =>
      _telegramCall('telegramStatus', null, const Duration(seconds: 10));

  Future<Map<String, dynamic>> telegramConnect({
    String? apiId,
    String? apiHash,
  }) => _telegramCall('telegramConnect', {
    'apiId': apiId,
    'apiHash': apiHash,
  }, const Duration(seconds: 90));

  Future<Map<String, dynamic>> telegramSubmitPhone(String phone) =>
      _telegramCall('telegramSubmitPhone', {
        'phone': phone,
      }, const Duration(seconds: 90));

  Future<Map<String, dynamic>> telegramSubmitCode(String code) => _telegramCall(
    'telegramSubmitCode',
    {'code': code},
    const Duration(seconds: 90),
  );

  Future<Map<String, dynamic>> telegramSubmitPassword(String password) =>
      _telegramCall('telegramSubmitPassword', {
        'password': password,
      }, const Duration(seconds: 90));

  /// Resends the login code (v0.6.4): via Telegram's next delivery
  /// method when it offers one (e.g. SMS), otherwise by restarting
  /// the login with the same number. The reply carries the new
  /// codeType/codeNextType/codeTimeoutSec.
  Future<Map<String, dynamic>> telegramResendCode() =>
      _telegramCall('telegramResendCode', null, const Duration(seconds: 90));

  /// Cancels an unfinished login (wrong number) and returns to the
  /// phone-number step, keeping the saved api_id/api_hash.
  Future<Map<String, dynamic>> telegramRestartLogin() =>
      _telegramCall('telegramRestartLogin', null, const Duration(seconds: 90));

  Future<Map<String, dynamic>> telegramDisconnect() =>
      _telegramCall('telegramDisconnect');

  // Backup/restore can legitimately take a long time on a slow
  // connection; the flows show progress immediately instead.
  Future<Map<String, dynamic>> telegramBackupNow() =>
      _telegramCall('telegramBackupNow', null, const Duration(hours: 2));

  Future<Map<String, dynamic>> telegramDeleteBackup() =>
      _telegramCall('telegramDeleteBackup', null, const Duration(minutes: 5));

  Future<Map<String, dynamic>> telegramRestore(String phrase, String newPin) =>
      _telegramCall('telegramRestore', {
        'phrase': phrase,
        'newPin': newPin,
      }, const Duration(hours: 2));

  // ---- app disguise + intruder selfie (real vault only) ------------------
  // The native side refuses these in a decoy session; the UI also
  // hides them there, so the decoy reveals nothing.

  /// Returns (status, currentDisguiseId). status: ok | error
  Future<(String, String)> setDisguise(String id) async {
    final r = await _channel.invokeMapMethod<String, dynamic>('setDisguise', {
      'id': id,
    });
    return (
      r?['status'] as String? ?? 'error',
      r?['disguise'] as String? ?? 'aaral',
    );
  }

  /// Turning on asks for the CAMERA permission if needed; the switch
  /// only stays on when Android grants it.
  /// status: ok | permissionDenied | error
  Future<({String status, bool enabled, bool cameraPermission})>
  setIntruderSelfie(bool enabled) => _guardSystemUi(() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'setIntruderSelfie',
      {'enabled': enabled},
    );
    return (
      status: r?['status'] as String? ?? 'error',
      enabled: r?['enabled'] as bool? ?? false,
      cameraPermission: r?['cameraPermission'] as bool? ?? false,
    );
  });

  Future<List<IntruderAttempt>> listIntruderAttempts() async {
    final raw =
        await _channel.invokeListMethod<dynamic>('listIntruderAttempts') ?? [];
    return raw.map((e) {
      final m = Map<String, dynamic>.from(e as Map);
      return IntruderAttempt(
        id: m['id'] as String? ?? '',
        timestampMs: (m['timestampMs'] as num?)?.toInt() ?? 0,
      );
    }).toList();
  }

  /// Decrypted JPEG bytes for display only; never written to disk.
  Future<Uint8List?> intruderPhoto(String id) =>
      _channel.invokeMethod<Uint8List>('getIntruderPhoto', {'id': id});

  Future<bool> deleteIntruderAttempt(String id) async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'deleteIntruderAttempt',
      {'id': id},
    );
    return r?['status'] == 'ok';
  }

  Future<bool> deleteAllIntruderAttempts() async {
    final r = await _channel.invokeMapMethod<String, dynamic>(
      'deleteAllIntruderAttempts',
    );
    return r?['status'] == 'ok';
  }

  Future<bool> setGuideLanguage(String language) async =>
      await _channel.invokeMethod<bool>('setGuideLanguage', {
        'language': language,
      }) ??
      false;

  Future<void> markIntruderSeen() async {
    try {
      await _channel.invokeMethod<bool>('markIntruderSeen');
    } catch (_) {}
  }
}

// ---------------------------------------------------------------------------
// Formatting helpers (English digits / labels)
// ---------------------------------------------------------------------------

/// English digits everywhere (kept as a helper so a future language
/// option only has to change this one place).
String bnNum(Object value) => value.toString();

String formatSize(int bytes) {
  if (bytes < 1024) return '${bnNum(bytes)} B';
  if (bytes < 1024 * 1024) {
    return '${bnNum((bytes / 1024).toStringAsFixed(1))} KB';
  }
  if (bytes < 1024 * 1024 * 1024) {
    return '${bnNum((bytes / (1024 * 1024)).toStringAsFixed(1))} MB';
  }
  return '${bnNum((bytes / (1024 * 1024 * 1024)).toStringAsFixed(2))} GB';
}

const _bnMonths = [
  'Jan',
  'Feb',
  'Mar',
  'Apr',
  'May',
  'Jun',
  'Jul',
  'Aug',
  'Sep',
  'Oct',
  'Nov',
  'Dec',
];

String formatDate(int epochMs) {
  if (epochMs <= 0) return '—';
  final d = DateTime.fromMillisecondsSinceEpoch(epochMs);
  return '${_bnMonths[d.month - 1]} ${bnNum(d.day)}, ${bnNum(d.year)}';
}

String formatDateTime(int epochMs) {
  if (epochMs <= 0) return '—';
  final d = DateTime.fromMillisecondsSinceEpoch(epochMs);
  final hh = d.hour.toString().padLeft(2, '0');
  final mm = d.minute.toString().padLeft(2, '0');
  return '${formatDate(epochMs)} • $hh:$mm';
}

String formatDuration(int durationMs) {
  if (durationMs <= 0) return '';
  final totalSec = (durationMs / 1000).round();
  final h = totalSec ~/ 3600;
  final m = (totalSec % 3600) ~/ 60;
  final sec = totalSec % 60;
  final mm = h > 0 ? m.toString().padLeft(2, '0') : '$m';
  final ss = sec.toString().padLeft(2, '0');
  return h > 0 ? '$h:$mm:$ss' : '$mm:$ss';
}

// ---------------------------------------------------------------------------
// Connected-account labels (v0.6.1). Settings must say plainly WHICH
// account is connected — Telegram photo/name/@username/phone, Drive
// email — or exactly which login step is still unfinished. Entering
// api_id/api_hash alone is NOT connected, and the UI now says so.
// ---------------------------------------------------------------------------

/// Headline for the Telegram backup tile.
String telegramAccountHeadline({
  required bool configured,
  required bool connected,
  String? name,
}) {
  if (connected) {
    final clean = name?.trim();
    return (clean == null || clean.isEmpty)
        ? 'Telegram connected'
        : 'Connected as $clean';
  }
  if (configured) return 'Not connected — login not finished';
  return 'Not connected';
}

/// "@username • +8801..." detail line, or null when neither is known.
String? telegramAccountDetails({String? username, String? phone}) {
  final parts = <String>[];
  final user = username?.trim().replaceFirst(RegExp(r'^@'), '');
  if (user != null && user.isNotEmpty) parts.add('@$user');
  final number = phone?.trim();
  if (number != null && number.isNotEmpty) {
    parts.add(number.startsWith('+') ? number : '+$number');
  }
  return parts.isEmpty ? null : parts.join(' • ');
}

/// True when TDLib is waiting for a login step from the user.
bool telegramStageNeedsLogin(String? stage) =>
    stage == 'waitPhone' || stage == 'waitCode' || stage == 'waitPassword';

/// Plain-English live connection state for the Telegram section,
/// from the native auth stage. [stage] null means still checking.
/// [codeType]/[codePhone] (v0.6.4) say where the waiting login
/// code was actually sent.
String telegramStageMessage(
  String? stage, {
  String? error,
  String? name,
  String? codeType,
  String? codePhone,
}) {
  return switch (stage) {
    null || 'starting' || 'closed' => 'Checking Telegram connection…',
    'ready' =>
      (name == null || name.trim().isEmpty)
          ? 'Connection checked — Telegram is logged in.'
          : 'Connection checked — logged in as ${name.trim()}.',
    'waitPhone' =>
      'Login not finished: your api_id/api_hash are saved, but you '
          'still need to log in with your phone number.',
    'waitCode' =>
      'Login not finished: Telegram is waiting for the login code. '
          '${telegramCodeDeliveryMessage(type: codeType, phone: codePhone)} '
          'Tap Continue login to enter it or resend it.',
    'waitPassword' =>
      'Login not finished: Telegram is waiting for your '
          'two-step verification (2FA) password.',
    'notConfigured' =>
      'Not connected: no api_id/api_hash saved yet. Tap Connect '
          'Telegram to set it up.',
    'error' || 'timeout' =>
      (error == null || error.trim().isEmpty)
          ? 'Could not connect to Telegram. Check your '
                'api_id/api_hash and internet, then tap Retry or '
                'Continue login.'
          : 'Could not connect to Telegram: ${error.trim()}',
    _ =>
      'Could not check the Telegram connection. Tap Retry or '
          'Continue login.',
  };
}

// ---------------------------------------------------------------------------
// Telegram login code clarity (v0.6.4). The native side now reports
// TDLib's codeInfo: where the code was actually sent (type), the
// next delivery method Telegram offers (nextType), and how long
// before a resend is allowed (timeout). These pure helpers turn
// that into plain English; the dialogs below use them.
// ---------------------------------------------------------------------------

/// "45 seconds" / "2 minutes 5 seconds" / "1 hour 3 minutes".
String formatWaitDuration(int totalSeconds) {
  final s = totalSeconds < 0 ? 0 : totalSeconds;
  String unit(int n, String name) => '$n $name${n == 1 ? '' : 's'}';
  if (s < 60) return unit(s, 'second');
  if (s < 3600) {
    final m = s ~/ 60;
    final r = s % 60;
    return r == 0
        ? unit(m, 'minute')
        : '${unit(m, 'minute')} ${unit(r, 'second')}';
  }
  final h = s ~/ 3600;
  final m = (s % 3600) ~/ 60;
  return m == 0 ? unit(h, 'hour') : '${unit(h, 'hour')} ${unit(m, 'minute')}';
}

/// Where Telegram actually sent the login code, from codeInfo.
/// Never guesses: an unknown type says so and names every place
/// worth checking.
String telegramCodeDeliveryMessage({
  String? type,
  String? phone,
  int length = 0,
  String? extra,
}) {
  final number = phone?.trim();
  final forNumber = (number == null || number.isEmpty) ? '' : ' for $number';
  final digits = length > 0 ? '$length-digit ' : '';
  final detail = extra?.trim();
  return switch (type) {
    'telegramMessage' =>
      'Telegram sent a ${digits}login code$forNumber to the '
          'official "Telegram" chat inside your Telegram app — '
          'open Telegram and look for the chat named Telegram '
          'with a blue checkmark. It is not an SMS, so it will '
          'not appear in your Messages app.',
    'sms' =>
      'Telegram sent a ${digits}login code by SMS$forNumber. '
          'Check the Messages app on that number; it can take a '
          'minute to arrive.',
    'call' =>
      'Telegram is calling$forNumber and will read out a '
          '${digits}login code. Answer the call and listen.',
    'flashCall' =>
      'Telegram will make a short flash call$forNumber'
          '${detail == null || detail.isEmpty ? '' : ' from a number matching $detail'}. '
          'The login code is the digits of that calling number '
          'that Telegram asks for — do not answer, just note the '
          'number.',
    'missedCall' =>
      'Telegram will make a missed call$forNumber'
          '${detail == null || detail.isEmpty ? '' : ' from a number starting with $detail'}. '
          'The login code is the last $digits digits of that '
          'calling number — do not answer, just note the number.',
    'fragment' =>
      'Telegram sent a ${digits}login code$forNumber through '
          'Fragment'
          '${detail == null || detail.isEmpty ? '' : ' ($detail)'}. '
          'Open that page to see the code.',
    'firebase' =>
      'Telegram is verifying$forNumber through Google Firebase. '
          'The ${digits}login code should arrive by SMS or as a '
          'notification on that number.',
    'smsWord' =>
      'Telegram sent the login code by SMS$forNumber. It is a '
          'word'
          '${detail == null || detail.isEmpty ? '' : ' starting with "$detail"'}. '
          'Type the whole word.',
    'smsPhrase' =>
      'Telegram sent the login code by SMS$forNumber. It is a '
          'phrase'
          '${detail == null || detail.isEmpty ? '' : ' starting with "$detail"'}. '
          'Type the whole phrase.',
    _ =>
      'Telegram sent a login code$forNumber. Check the official '
          '"Telegram" chat in your Telegram app first, then SMS '
          'on that number.',
  };
}

/// Label for the resend button, naming the next delivery method
/// Telegram offers (null = no other method; resending restarts
/// the login with the same number).
String telegramResendLabel(String? nextType) => switch (nextType) {
  'sms' => 'Resend code via SMS',
  'call' => 'Resend code by phone call',
  'telegramMessage' => 'Resend code in Telegram app',
  'flashCall' => 'Resend code by flash call',
  'missedCall' => 'Resend code by missed call',
  'fragment' => 'Resend code via Fragment',
  'firebase' => 'Resend code',
  'smsWord' || 'smsPhrase' => 'Resend code via SMS',
  _ => 'Resend code',
};

/// Headline for the Google Drive backup tile.
String driveAccountHeadline({required bool connected, String? email}) {
  if (!connected) return 'Not connected';
  final clean = email?.trim();
  return (clean == null || clean.isEmpty)
      ? 'Google Drive connected'
      : 'Connected as $clean';
}

/// Avatar fallback letter when an account has no profile photo.
String accountInitial(String? name, String? username) {
  for (final source in [name, username]) {
    final clean = source?.trim().replaceFirst(RegExp(r'^@'), '');
    if (clean != null && clean.isNotEmpty) {
      return String.fromCharCode(clean.runes.first).toUpperCase();
    }
  }
  return '?';
}

/// Round Telegram profile photo (app-private cache file), falling
/// back to the account's first letter when there is no photo.
class TelegramAccountAvatar extends StatelessWidget {
  final String? photoPath;
  final String? name;
  final String? username;
  const TelegramAccountAvatar({
    super.key,
    this.photoPath,
    this.name,
    this.username,
  });

  @override
  Widget build(BuildContext context) {
    final path = photoPath;
    final hasPhoto = path != null && path.isNotEmpty && File(path).existsSync();
    return CircleAvatar(
      radius: 24,
      backgroundColor: _kSurface2,
      foregroundImage: hasPhoto ? FileImage(File(path)) : null,
      child: hasPhoto
          ? null
          : Text(
              accountInitial(name, username),
              style: const TextStyle(
                fontSize: 20,
                fontWeight: FontWeight.w700,
                color: _kAccent,
              ),
            ),
    );
  }
}

// ---------------------------------------------------------------------------
// Telegram login dialogs (v0.6.4). The code dialog says where the
// code was sent, counts down to when Telegram allows a resend,
// offers Resend (naming the next delivery method, e.g. SMS) and
// "Wrong number? Start over"; wrong/expired/flood errors appear
// inside the dialog instead of a snackbar behind it. The 2FA
// dialog shows the password hint and recovery-email pattern.
// Both pop with the native result map when the stage moves on,
// or null when cancelled. Callbacks are injected so widget tests
// can drive them without TDLib.
// ---------------------------------------------------------------------------

typedef TelegramLoginAction = Future<Map<String, dynamic>> Function(
  String value,
);
typedef TelegramLoginStep = Future<Map<String, dynamic>> Function();

Future<bool> _confirmStartOver(BuildContext context) async {
  final yes = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: const Text('Start over?'),
      content: const Text(
        'This cancels the unfinished Telegram login so you can '
        'enter a different phone number. Your saved api_id and '
        'api_hash stay saved, and nothing in your vault changes.',
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: const Text('Keep going'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, true),
          child: const Text('Start over'),
        ),
      ],
    ),
  );
  return yes ?? false;
}

class TelegramCodeDialog extends StatefulWidget {
  final Map<String, dynamic> info;
  final TelegramLoginAction onSubmitCode;
  final TelegramLoginStep onResend;
  final TelegramLoginStep onStartOver;
  const TelegramCodeDialog({
    super.key,
    required this.info,
    required this.onSubmitCode,
    required this.onResend,
    required this.onStartOver,
  });

  @override
  State<TelegramCodeDialog> createState() => _TelegramCodeDialogState();
}

class _TelegramCodeDialogState extends State<TelegramCodeDialog> {
  final _controller = TextEditingController();
  late Map<String, dynamic> _info;
  String? _error;
  String? _notice;
  bool _busy = false;
  int _remaining = 0;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _applyInfo(widget.info);
    _timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted && _remaining > 0) setState(() => _remaining--);
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  void _applyInfo(Map<String, dynamic> info) {
    _info = info;
    _remaining = (info['codeTimeoutSec'] as num?)?.toInt() ?? 0;
    if (_remaining < 0) _remaining = 0;
  }

  String? get _nextType => _info['codeNextType'] as String?;

  Future<void> _run(
    Future<Map<String, dynamic>> Function() action, {
    required bool isResend,
  }) async {
    setState(() {
      _busy = true;
      _error = null;
      if (!isResend) _notice = null;
    });
    final r = await action();
    if (!mounted) return;
    final status = r['status'] as String? ?? 'error';
    final error = (r['error'] as String?)?.trim();
    if (status != 'waitCode') {
      Navigator.pop(context, r);
      return;
    }
    setState(() {
      _busy = false;
      _applyInfo(r);
      _error = (error == null || error.isEmpty)
          ? (isResend
                ? null
                : 'That code was not accepted. Check the newest '
                      'code and try again.')
          : error;
      _notice = isResend && _error == null
          ? 'A new code was requested. '
                '${telegramCodeDeliveryMessage(type: r['codeType'] as String?, phone: r['codePhone'] as String?, length: (r['codeLength'] as num?)?.toInt() ?? 0, extra: r['codeExtra'] as String?)} '
                'Older codes no longer work.'
          : _notice;
      if (isResend) _controller.clear();
    });
  }

  Future<void> _submit() async {
    final code = _controller.text.trim();
    if (code.isEmpty) {
      setState(() => _error = 'Enter the login code first.');
      return;
    }
    await _run(() => widget.onSubmitCode(code), isResend: false);
  }

  Future<void> _startOver() async {
    if (!await _confirmStartOver(context) || !mounted) return;
    setState(() {
      _busy = true;
      _error = null;
      _notice = null;
    });
    final r = await widget.onStartOver();
    if (!mounted) return;
    final status = r['status'] as String? ?? 'error';
    if (status == 'waitPhone' || status == 'ok') {
      Navigator.pop(context, r);
      return;
    }
    setState(() {
      _busy = false;
      _applyInfo(r);
      final error = (r['error'] as String?)?.trim();
      _error = (error == null || error.isEmpty)
          ? 'Could not start over. Try again.'
          : error;
    });
  }

  @override
  Widget build(BuildContext context) {
    final delivery = telegramCodeDeliveryMessage(
      type: _info['codeType'] as String?,
      phone: _info['codePhone'] as String?,
      length: (_info['codeLength'] as num?)?.toInt() ?? 0,
      extra: _info['codeExtra'] as String?,
    );
    final canResend = !_busy && _remaining <= 0;
    return AlertDialog(
      title: const Text('Telegram login'),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(delivery),
            const SizedBox(height: 14),
            TextField(
              controller: _controller,
              enabled: !_busy,
              keyboardType: TextInputType.number,
              autocorrect: false,
              decoration: const InputDecoration(
                labelText: 'Login code',
                border: OutlineInputBorder(),
              ),
              onSubmitted: (_) {
                if (!_busy) _submit();
              },
            ),
            if (_error != null) ...[
              const SizedBox(height: 12),
              Text(
                _error!,
                style: const TextStyle(color: _kDanger, height: 1.35),
              ),
            ],
            if (_notice != null) ...[
              const SizedBox(height: 12),
              Text(
                _notice!,
                style: const TextStyle(color: _kAccent, height: 1.35),
              ),
            ],
            const SizedBox(height: 14),
            Text(
              _remaining > 0
                  ? 'Did not get the code? Telegram allows '
                        '${_nextType == null ? 'a new code' : 'the next code (${telegramResendLabel(_nextType).replaceFirst('Resend code', '').trim()})'} '
                        'in ${formatWaitDuration(_remaining)}.'
                  : _nextType == null
                  ? 'Did not get the code? Tap Resend code to '
                        'request a new one for the same number.'
                  : 'Did not get the code? You can request it '
                        'another way now.',
              style: const TextStyle(color: _kMuted, height: 1.35),
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 4,
              children: [
                OutlinedButton.icon(
                  onPressed: canResend
                      ? () => _run(widget.onResend, isResend: true)
                      : null,
                  icon: const Icon(Icons.refresh_rounded, size: 18),
                  label: Text(
                    _remaining > 0
                        ? 'Resend code in '
                              '${formatWaitDuration(_remaining)}'
                        : telegramResendLabel(_nextType),
                  ),
                ),
                TextButton(
                  onPressed: _busy ? null : _startOver,
                  child: const Text('Wrong number? Start over'),
                ),
              ],
            ),
            if (_busy) ...[
              const SizedBox(height: 14),
              const Row(
                children: [
                  SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  ),
                  SizedBox(width: 10),
                  Expanded(child: Text('Talking to Telegram...')),
                ],
              ),
            ],
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: _busy ? null : () => Navigator.pop(context),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: _busy ? null : _submit,
          child: const Text('Continue'),
        ),
      ],
    );
  }
}

class TelegramPasswordDialog extends StatefulWidget {
  final Map<String, dynamic> info;
  final TelegramLoginAction onSubmitPassword;
  final TelegramLoginStep onStartOver;
  const TelegramPasswordDialog({
    super.key,
    required this.info,
    required this.onSubmitPassword,
    required this.onStartOver,
  });

  @override
  State<TelegramPasswordDialog> createState() => _TelegramPasswordDialogState();
}

class _TelegramPasswordDialogState extends State<TelegramPasswordDialog> {
  final _controller = TextEditingController();
  String? _error;
  bool _busy = false;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    final password = _controller.text;
    if (password.isEmpty) {
      setState(() => _error = 'Enter your 2FA password first.');
      return;
    }
    setState(() {
      _busy = true;
      _error = null;
    });
    final r = await widget.onSubmitPassword(password);
    if (!mounted) return;
    final status = r['status'] as String? ?? 'error';
    if (status != 'waitPassword') {
      Navigator.pop(context, r);
      return;
    }
    setState(() {
      _busy = false;
      final error = (r['error'] as String?)?.trim();
      _error = (error == null || error.isEmpty)
          ? 'Wrong 2FA password. It is the two-step verification '
                'password of your Telegram account, not your '
                'Aaral PIN.'
          : error;
    });
  }

  Future<void> _startOver() async {
    if (!await _confirmStartOver(context) || !mounted) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    final r = await widget.onStartOver();
    if (!mounted) return;
    final status = r['status'] as String? ?? 'error';
    if (status == 'waitPhone' || status == 'ok') {
      Navigator.pop(context, r);
      return;
    }
    setState(() {
      _busy = false;
      final error = (r['error'] as String?)?.trim();
      _error = (error == null || error.isEmpty)
          ? 'Could not start over. Try again.'
          : error;
    });
  }

  @override
  Widget build(BuildContext context) {
    final hint = (widget.info['passwordHint'] as String?)?.trim();
    final recovery = (widget.info['passwordRecoveryPattern'] as String?)
        ?.trim();
    return AlertDialog(
      title: const Text('Telegram login'),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              'Your Telegram account has two-step verification. '
              'Enter its 2FA password — this is not your Aaral PIN.',
            ),
            if (hint != null && hint.isNotEmpty) ...[
              const SizedBox(height: 10),
              Text(
                'Password hint: $hint',
                style: const TextStyle(color: _kMuted, height: 1.35),
              ),
            ],
            if (recovery != null && recovery.isNotEmpty) ...[
              const SizedBox(height: 10),
              Text(
                'Forgot it? Telegram can email a recovery code '
                'to $recovery from the Telegram app\'s '
                'two-step verification settings.',
                style: const TextStyle(color: _kMuted, height: 1.35),
              ),
            ],
            const SizedBox(height: 14),
            TextField(
              controller: _controller,
              enabled: !_busy,
              obscureText: true,
              autocorrect: false,
              decoration: const InputDecoration(
                labelText: '2FA password',
                border: OutlineInputBorder(),
              ),
              onSubmitted: (_) {
                if (!_busy) _submit();
              },
            ),
            if (_error != null) ...[
              const SizedBox(height: 12),
              Text(
                _error!,
                style: const TextStyle(color: _kDanger, height: 1.35),
              ),
            ],
            const SizedBox(height: 8),
            TextButton(
              onPressed: _busy ? null : _startOver,
              child: const Text('Wrong account? Start over'),
            ),
            if (_busy) ...[
              const SizedBox(height: 10),
              const Row(
                children: [
                  SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  ),
                  SizedBox(width: 10),
                  Expanded(child: Text('Talking to Telegram...')),
                ],
              ),
            ],
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: _busy ? null : () => Navigator.pop(context),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: _busy ? null : _submit,
          child: const Text('Continue'),
        ),
      ],
    );
  }
}

/// Shows the code dialog wired to the native Telegram login.
Future<Map<String, dynamic>?> showTelegramCodeDialog(
  BuildContext context,
  VaultChannel vault,
  Map<String, dynamic> info,
) => showDialog<Map<String, dynamic>>(
  context: context,
  barrierDismissible: false,
  builder: (_) => TelegramCodeDialog(
    info: info,
    onSubmitCode: vault.telegramSubmitCode,
    onResend: vault.telegramResendCode,
    onStartOver: vault.telegramRestartLogin,
  ),
);

/// Shows the 2FA dialog wired to the native Telegram login.
Future<Map<String, dynamic>?> showTelegramPasswordDialog(
  BuildContext context,
  VaultChannel vault,
  Map<String, dynamic> info,
) => showDialog<Map<String, dynamic>>(
  context: context,
  barrierDismissible: false,
  // The 2FA password is a credential: screenshots stay blocked here
  // even when the Settings screenshot switch is off (v0.6.6).
  builder: (_) => SensitiveScreenGuard(
    child: TelegramPasswordDialog(
      info: info,
      onSubmitPassword: vault.telegramSubmitPassword,
      onStartOver: vault.telegramRestartLogin,
    ),
  ),
);

// ---------------------------------------------------------------------------
// Screenshot blocking (v0.6.2). Settings → "Block screenshots" is ON by
// default (the old always-FLAG_SECURE behaviour). Turning it OFF allows
// screenshots in the unlocked real vault only: the decoy vault always
// blocks (and never shows the switch), and PIN-entry / recovery-key
// screens always block. Those screens wrap themselves in
// [SensitiveScreenGuard]; PinPad does it internally, so every PIN
// screen is covered.
// ---------------------------------------------------------------------------

/// Warning shown before screenshot blocking is turned off. Cancel
/// leaves the switch ON.
const screenshotOffWarningText =
    'If you allow screenshots, anyone holding your unlocked phone — '
    'or another app that can capture the screen — could see and save '
    'your private photos, videos and documents as normal pictures '
    'outside the vault. Aaral may also become visible in the Recent '
    'Apps preview.\n\n'
    'PIN screens and the recovery key screen always stay blocked, '
    'even with this switch off.';

/// Step-by-step Telegram restore instructions (v0.6.2), shown before
/// a restore starts so the flow is findable and the replace warning
/// is impossible to miss. [connected] marks step 1 done;
/// [replacesExisting] is false on a fresh install (nothing to lose).
String telegramRestoreStepsText({
  required bool connected,
  required bool replacesExisting,
}) {
  final step1 = connected
      ? '1. Connect Telegram — done, your Telegram account is '
            'connected.'
      : '1. Connect Telegram: tap Continue below and log in to the '
            'Telegram account that holds your backup (your own '
            'api_id/api_hash, phone number, login code, and 2FA '
            'password if you have one).';
  final warning = replacesExisting
      ? 'Warning: restoring replaces the current vault — its PIN and '
            'every file locked in it — with the files from the '
            'backup. This cannot be undone. If the backup or the '
            'recovery key is wrong, nothing changes.'
      : 'The restored backup becomes your vault on this phone. If '
            'the backup or the recovery key is wrong, nothing '
            'changes.';
  return '$step1\n'
      '2. Tap "Restore from Telegram" in Settings → Telegram '
      'backup.\n'
      '3. Enter your 24-word recovery key, then set a PIN for this '
      'phone.\n'
      '4. Aaral downloads the latest complete backup from your '
      'private "Aaral Backup" channel and restores it.\n\n'
      '$warning';
}

/// The pre-restore instruction dialog. Returns true only when the
/// user taps the confirm button ([confirmLabel] is "Continue", or
/// "Connect Telegram" when login still has to happen first).
Future<bool> showTelegramRestoreStepsDialog(
  BuildContext context, {
  required bool connected,
  required bool replacesExisting,
}) async {
  final yes = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      icon: const Icon(
        Icons.cloud_download_outlined,
        color: _kAccent,
        size: 34,
      ),
      title: const Text('Restore from Telegram'),
      content: SingleChildScrollView(
        child: Text(
          telegramRestoreStepsText(
            connected: connected,
            replacesExisting: replacesExisting,
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, true),
          child: Text(connected ? 'Continue' : 'Connect Telegram'),
        ),
      ],
    ),
  );
  return yes ?? false;
}

/// Marks its subtree as a sensitive screen (PIN entry, recovery key):
/// while any guard is mounted, the native side keeps FLAG_SECURE on
/// even if the user turned screenshot blocking off. Guards nest by
/// counting; releasing is delayed briefly so a route pop animation
/// (or a PinPad remount on PIN reset) never flashes an unblocked
/// frame of the sensitive screen.
class SensitiveScreenGuard extends StatefulWidget {
  final Widget child;
  const SensitiveScreenGuard({super.key, required this.child});

  /// Test seam: replaces the native report. Null in production.
  static Future<void> Function(bool sensitive)? debugReporter;

  static int _depth = 0;
  static bool _reported = false;
  static Timer? _releaseTimer;

  static void _report(bool sensitive) {
    final reporter = debugReporter;
    if (reporter != null) {
      reporter(sensitive);
    } else {
      VaultChannel.reportSensitiveScreen(sensitive);
    }
  }

  static void _acquire() {
    _depth++;
    _releaseTimer?.cancel();
    _releaseTimer = null;
    if (!_reported) {
      _reported = true;
      _report(true);
    }
  }

  static void _release() {
    _depth--;
    if (_depth > 0) return;
    _releaseTimer?.cancel();
    _releaseTimer = Timer(const Duration(milliseconds: 450), () {
      _releaseTimer = null;
      if (_depth == 0 && _reported) {
        _reported = false;
        _report(false);
      }
    });
  }

  /// Test-only reset of the static guard state.
  static void debugReset() {
    _releaseTimer?.cancel();
    _releaseTimer = null;
    _depth = 0;
    _reported = false;
  }

  @override
  State<SensitiveScreenGuard> createState() => _SensitiveScreenGuardState();
}

class _SensitiveScreenGuardState extends State<SensitiveScreenGuard> {
  @override
  void initState() {
    super.initState();
    SensitiveScreenGuard._acquire();
  }

  @override
  void dispose() {
    SensitiveScreenGuard._release();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => widget.child;
}

// ---------------------------------------------------------------------------
// Lock / unlock animation overlay. Thumbnails fly into the vault lock
// (or out of it when unlocking), one per file as the native side
// reports real progress — the animation follows the actual work, it is
// not a decorative delay.
// ---------------------------------------------------------------------------

class LockTile {
  final Future<Uint8List?>? thumb;
  final IconData icon;
  const LockTile({this.thumb, this.icon = Icons.insert_drive_file_outlined});
}

/// Runs [task] (a lock or unlock batch) behind the animation overlay
/// and returns its result. The overlay stays up until the task —
/// including any Android delete popup — has finished.
Future<T> runWithLockAnimation<T>({
  required BuildContext context,
  required VaultChannel vault,
  required String op, // lock | unlock
  required List<LockTile> tiles,
  required Future<T> Function() task,

  /// Honest end-of-animation label + success flag, computed from the
  /// real result. The overlay must never claim "Unlocked"/"Locked"
  /// when the batch actually failed.
  (String, bool) Function(T result)? completion,
}) async {
  final completionNotifier = ValueNotifier<(String, bool)?>(null);
  showDialog<void>(
    context: context,
    barrierDismissible: false,
    builder: (_) => _LockAnimationOverlay(
      vault: vault,
      op: op,
      tiles: tiles,
      completion: completionNotifier,
    ),
  );
  try {
    final result = await task();
    if (completion != null) completionNotifier.value = completion(result);
    // Brief beat so the closing-lock moment is visible.
    await Future<void>.delayed(const Duration(milliseconds: 750));
    if (context.mounted) Navigator.of(context, rootNavigator: true).pop();
    return result;
  } catch (_) {
    if (context.mounted) Navigator.of(context, rootNavigator: true).pop();
    rethrow;
  }
}

class _LockAnimationOverlay extends StatefulWidget {
  final VaultChannel vault;
  final String op;
  final List<LockTile> tiles;
  final ValueNotifier<(String, bool)?> completion;
  const _LockAnimationOverlay({
    required this.vault,
    required this.op,
    required this.tiles,
    required this.completion,
  });

  @override
  State<_LockAnimationOverlay> createState() => _LockAnimationOverlayState();
}

class _LockAnimationOverlayState extends State<_LockAnimationOverlay> {
  StreamSubscription<LockProgress>? _sub;
  int _done = 0;
  int _total = 0;
  String _phase = '';
  (String, bool)? _completion;

  void _onCompletion() {
    if (!mounted) return;
    setState(() => _completion = widget.completion.value);
  }

  bool get _locking => widget.op == 'lock';

  @override
  void initState() {
    super.initState();
    _total = widget.tiles.length;
    widget.completion.addListener(_onCompletion);
    _sub = widget.vault.progress.where((e) => e.op == widget.op).listen((e) {
      if (!mounted) return;
      setState(() {
        _done = e.done;
        if (e.total > 0) _total = e.total;
        _phase = e.phase;
      });
    });
  }

  @override
  void dispose() {
    widget.completion.removeListener(_onCompletion);
    _sub?.cancel();
    super.dispose();
  }

  String get _label {
    // Once the real result is in, say exactly what happened — never
    // claim success for a batch that failed.
    if (_completion != null) return _completion!.$1;
    if (_total == 0) return _locking ? 'Preparing…' : 'Unlocking…';
    if (_locking && _phase == 'delete') {
      return 'Removing originals from your gallery / Files…';
    }
    if (_done >= _total) return 'Finishing…';
    return _locking
        ? 'Locking ${_done + 1} of $_total…'
        : 'Unlocking ${_done + 1} of $_total…';
  }

  @override
  Widget build(BuildContext context) {
    // Cap the flying tiles; the counter still shows the real numbers.
    final displayCount = math.min(math.max(_total, widget.tiles.length), 24);
    final flown = _total == 0
        ? 0
        : ((_done / _total) * displayCount).ceil().clamp(0, displayCount);
    final finished = _completion != null || (_total > 0 && _done >= _total);
    final succeeded = _completion?.$2 ?? false;
    return Dialog(
      backgroundColor: _kSurface,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            SizedBox(
              height: 250,
              child: LayoutBuilder(
                builder: (context, constraints) {
                  final w = constraints.maxWidth;
                  const lockY = 168.0;
                  final cols = displayCount <= 4
                      ? math.max(displayCount, 1)
                      : displayCount <= 9
                      ? 3
                      : displayCount <= 16
                      ? 4
                      : 6;
                  final tile = math.min(56.0, (w - 24) / cols - 8);
                  final rows = (displayCount / cols).ceil();
                  final gridW = cols * (tile + 8) - 8;
                  final gridH = rows * (tile + 8) - 8;
                  final startX = (w - gridW) / 2;
                  final startY = math.max(0.0, (150 - gridH) / 2);
                  return Stack(
                    clipBehavior: Clip.none,
                    children: [
                      // Vault lock, centre bottom.
                      Positioned(
                        left: w / 2 - 34,
                        top: lockY,
                        child: AnimatedScale(
                          scale: finished ? 1.12 : 1.0,
                          duration: const Duration(milliseconds: 350),
                          curve: Curves.easeOutBack,
                          child: Container(
                            width: 68,
                            height: 68,
                            decoration: BoxDecoration(
                              shape: BoxShape.circle,
                              gradient: const LinearGradient(
                                colors: [_kAccent, _kAccentDeep],
                                begin: Alignment.topLeft,
                                end: Alignment.bottomRight,
                              ),
                              boxShadow: [
                                BoxShadow(
                                  color: _kAccent.withValues(alpha: 0.35),
                                  blurRadius: 22,
                                  spreadRadius: 2,
                                ),
                              ],
                            ),
                            child: AnimatedSwitcher(
                              duration: const Duration(milliseconds: 300),
                              child: Icon(
                                _locking
                                    ? (succeeded
                                          ? Icons.lock_rounded
                                          : Icons.lock_open_rounded)
                                    : Icons.lock_open_rounded,
                                key: ValueKey(finished && _locking),
                                color: _kOnAccent,
                                size: 32,
                              ),
                            ),
                          ),
                        ),
                      ),
                      for (var i = 0; i < displayCount; i++)
                        _flyingTile(
                          i,
                          flown: i < flown,
                          gridLeft: startX + (i % cols) * (tile + 8),
                          gridTop: startY + (i ~/ cols) * (tile + 8),
                          tile: tile,
                          lockCenterX: w / 2,
                          lockCenterY: lockY + 34,
                        ),
                    ],
                  );
                },
              ),
            ),
            const SizedBox(height: 8),
            Text(
              _label,
              textAlign: TextAlign.center,
              style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 14),
            ClipRRect(
              borderRadius: BorderRadius.circular(8),
              child: LinearProgressIndicator(
                value: _total == 0 ? null : _done / _total,
                minHeight: 6,
                backgroundColor: _kSurface2,
                color: _kAccent,
              ),
            ),
            if (_total > displayCount && displayCount > 0) ...[
              const SizedBox(height: 8),
              Text(
                '$_done of $_total files',
                style: const TextStyle(color: _kMuted, fontSize: 12.5),
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _flyingTile(
    int index, {
    required bool flown,
    required double gridLeft,
    required double gridTop,
    required double tile,
    required double lockCenterX,
    required double lockCenterY,
  }) {
    // Locking: grid -> lock. Unlocking: lock -> grid.
    final inLock = _locking ? flown : !flown;
    final size = inLock ? 26.0 : tile;
    final left = inLock ? lockCenterX - size / 2 : gridLeft;
    final top = inLock ? lockCenterY - size / 2 : gridTop;
    final tileData = index < widget.tiles.length
        ? widget.tiles[index]
        : const LockTile();
    return AnimatedPositioned(
      duration: const Duration(milliseconds: 520),
      curve: Curves.easeInOutCubic,
      left: left,
      top: top,
      width: size,
      height: size,
      child: AnimatedOpacity(
        duration: const Duration(milliseconds: 520),
        opacity: inLock ? 0.0 : 1.0,
        child: ClipRRect(
          borderRadius: BorderRadius.circular(10),
          child: tileData.thumb == null
              ? Container(
                  color: _kSurface2,
                  child: Icon(tileData.icon, color: _kAccent, size: 24),
                )
              : FutureBuilder<Uint8List?>(
                  future: tileData.thumb,
                  builder: (context, snapshot) {
                    final bytes = snapshot.data;
                    if (bytes == null) {
                      return Container(
                        color: _kSurface2,
                        child: Icon(tileData.icon, color: _kAccent, size: 24),
                      );
                    }
                    return Image.memory(bytes, fit: BoxFit.cover);
                  },
                ),
        ),
      ),
    );
  }
}

void showSnack(
  BuildContext context,
  String message, {
  Duration duration = const Duration(seconds: 4),
}) {
  if (!context.mounted) return;
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message), duration: duration));
}

/// Shows a modal progress dialog while [task] runs, so a tap on
/// Connect / Back up now / Restore / Disconnect is never met with
/// silence (v0.6.3). Always closes, even on error.
Future<T> showProgressWhile<T>(
  BuildContext context,
  String message,
  Future<T> Function() task,
) async {
  showDialog<void>(
    context: context,
    barrierDismissible: false,
    builder: (context) => PopScope(
      canPop: false,
      child: AlertDialog(
        content: Row(
          children: [
            const CircularProgressIndicator(),
            const SizedBox(width: 18),
            Expanded(child: Text(message)),
          ],
        ),
      ),
    ),
  );
  try {
    return await task();
  } finally {
    if (context.mounted) {
      Navigator.of(context, rootNavigator: true).pop();
    }
  }
}

IconData itemTypeIcon(VaultItem item) {
  if (item.isPdf) return Icons.picture_as_pdf_outlined;
  if (item.isVideo) return Icons.movie_outlined;
  if (item.isAudio) return Icons.audiotrack_outlined;
  if (item.isImage) return Icons.image_outlined;
  return Icons.insert_drive_file_outlined;
}

String itemTypeLabel(VaultItem item) {
  if (item.isPdf) return 'PDF document';
  if (item.isImage) return 'Photo';
  if (item.isVideo) return 'Video';
  if (item.isAudio) return 'Audio';
  return item.extension.isEmpty ? 'File' : '${item.extension} file';
}

// ---------------------------------------------------------------------------
// Root: owns lock state, vault data, auto-lock, import flow.
// ---------------------------------------------------------------------------

enum _Screen { loading, setup, unlock, home }

class RootScreen extends StatefulWidget {
  const RootScreen({super.key});

  @override
  State<RootScreen> createState() => _RootScreenState();
}

class _RootScreenState extends State<RootScreen> with WidgetsBindingObserver {
  final _vault = VaultChannel();
  _Screen _screen = _Screen.loading;

  List<VaultItem> _items = [];
  List<Album> _albums = [];
  final Map<String, Future<Uint8List?>> _thumbCache = {};
  VaultSettings _settings = const VaultSettings(autoLockSec: 0, version: '');
  BiometricStatus _biometric = BiometricStatus.none;

  bool _busy = false;
  String? _setupFirstPin;
  String? _pinError;
  int _pinReset = 0;
  DateTime? _lockUntil;
  Timer? _lockTimer;

  bool _bioAutoTried = false;
  bool _recoveryPromptShown = false;
  DateTime? _pausedAt;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _init();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _lockTimer?.cancel();
    super.dispose();
  }

  Future<void> _init() async {
    try {
      final exists = await _vault.vaultExists();
      if (!mounted) return;
      setState(() => _screen = exists ? _Screen.unlock : _Screen.setup);
      if (exists) await _refreshBiometric(autoTry: true);
    } catch (_) {
      if (!mounted) return;
      setState(() => _screen = _Screen.setup);
    }
  }

  // ---- lifecycle / auto-lock ------------------------------------------------

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.paused) {
      if (_screen != _Screen.home || _vault.systemUiDepth > 0) {
        // System UI (picker/share/biometric) also pauses us — never lock then.
        _pausedAt = null;
        return;
      }
      if (_settings.autoLockSec <= 0) {
        _lockNow();
      } else {
        _pausedAt = DateTime.now();
      }
    } else if (state == AppLifecycleState.resumed) {
      final pausedAt = _pausedAt;
      _pausedAt = null;
      if (_screen == _Screen.home &&
          pausedAt != null &&
          _vault.systemUiDepth == 0 &&
          _settings.autoLockSec > 0 &&
          DateTime.now().difference(pausedAt).inSeconds >=
              _settings.autoLockSec) {
        _lockNow();
      } else if (_screen == _Screen.unlock) {
        // Returning to the unlock screen: offer fingerprint once.
        _maybeAutoBiometric();
      }
    }
  }

  Future<void> _lockNow() async {
    _thumbCache.clear();
    _items = [];
    _albums = [];
    _pinError = null;
    _setupFirstPin = null;
    _pausedAt = null;
    _bioAutoTried = false;
    _recoveryPromptShown = false;
    _pinReset++;
    if (mounted) {
      Navigator.of(context).popUntil((route) => route.isFirst);
      setState(() => _screen = _Screen.unlock);
    }
    try {
      await _vault.lock();
    } catch (_) {}
    await _refreshBiometric(autoTry: true);
  }

  // ---- biometric -------------------------------------------------------------

  Future<void> _refreshBiometric({bool autoTry = false}) async {
    try {
      final status = await _vault.biometricStatus();
      if (!mounted) return;
      setState(() => _biometric = status);
    } catch (_) {
      // Keep previous value; PIN always remains available.
    }
    if (autoTry) _maybeAutoBiometric();
  }

  void _maybeAutoBiometric() {
    if (_screen != _Screen.unlock ||
        !_biometric.enabled ||
        _biometric.decoyConfigured ||
        _bioAutoTried ||
        _busy) {
      // With a decoy vault configured, fingerprint is button-only: an
      // automatic prompt would hint that a fingerprint opens something
      // the decoy PIN does not.
      return;
    }
    final lifecycle = WidgetsBinding.instance.lifecycleState;
    if (lifecycle != null && lifecycle != AppLifecycleState.resumed) {
      // Locked while backgrounded: wait until the user returns.
      return;
    }
    _bioAutoTried = true;
    // Small delay so the unlock screen is visible before the prompt.
    Future.delayed(const Duration(milliseconds: 450), () {
      if (mounted && _screen == _Screen.unlock && !_busy) {
        _tryBiometricUnlock();
      }
    });
  }

  Future<void> _tryBiometricUnlock() async {
    if (_busy) return;
    setState(() => _busy = true);
    try {
      final status = await _vault.unlockBiometric();
      if (!mounted) return;
      switch (status) {
        case 'ok':
          _pinError = null;
          await _enterHome();
        case 'cancelled':
          // Stay on PIN silently; do not re-prompt.
          break;
        case 'invalidated':
          setState(() {
            _pinError =
                'Your fingerprint changed. For security, unlock with your PIN, '
                'then turn fingerprint unlock on again in Settings.';
            _pinReset++;
          });
          await _refreshBiometric();
        case 'unavailable':
          setState(() {
            _pinError =
                'Fingerprint is not available right now, enter your PIN';
            _pinReset++;
          });
          await _refreshBiometric();
        default:
          setState(() {
            _pinError = 'Fingerprint unlock failed, enter your PIN';
            _pinReset++;
          });
      }
    } catch (_) {
      if (mounted) {
        setState(() {
          _pinError = 'Fingerprint unlock failed, enter your PIN';
          _pinReset++;
        });
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  // ---- PIN flows ---------------------------------------------------------------

  Future<void> _onSetupPin(String pin) async {
    if (_setupFirstPin == null) {
      setState(() {
        _setupFirstPin = pin;
        _pinError = null;
        _pinReset++;
      });
      return;
    }
    if (pin != _setupFirstPin) {
      setState(() {
        _setupFirstPin = null;
        _pinError = 'PINs do not match, try again';
        _pinReset++;
      });
      return;
    }
    setState(() => _busy = true);
    try {
      final ok = await _vault.createVault(pin);
      if (!ok) throw StateError('createVault failed');
      _setupFirstPin = null;
      await _enterHome();
    } catch (_) {
      if (mounted) showSnack(context, 'Could not create the vault, try again');
      if (mounted) {
        setState(() {
          _setupFirstPin = null;
          _pinReset++;
        });
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _onUnlockPin(String pin) async {
    if (_lockUntil != null && DateTime.now().isBefore(_lockUntil!)) {
      setState(() => _pinReset++);
      return;
    }
    setState(() => _busy = true);
    try {
      final (status, untilMs, _) = await _vault.unlock(pin);
      if (!mounted) return;
      if (status == 'ok') {
        _pinError = null;
        _lockUntil = null;
        await _enterHome();
      } else if (status == 'locked') {
        _lockUntil = untilMs == null
            ? DateTime.now().add(const Duration(seconds: 30))
            : DateTime.fromMillisecondsSinceEpoch(untilMs);
        _startLockTimer();
        setState(() {
          _pinError = null;
          _pinReset++;
        });
      } else {
        setState(() {
          _pinError = 'Wrong PIN, try again';
          _pinReset++;
        });
      }
    } catch (_) {
      if (mounted) {
        showSnack(context, 'Something went wrong, try again');
        setState(() => _pinReset++);
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _startLockTimer() {
    _lockTimer?.cancel();
    _lockTimer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (!mounted) return;
      if (_lockUntil == null || DateTime.now().isAfter(_lockUntil!)) {
        _lockUntil = null;
        _lockTimer?.cancel();
      }
      setState(() {});
    });
  }

  // ---- data ----------------------------------------------------------------------

  Future<void> _enterHome() async {
    final items = await _vault.listItems();
    final albums = await _vault.listAlbums();
    VaultSettings settings = _settings;
    BiometricStatus biometric = _biometric;
    try {
      settings = await _vault.getSettings();
    } catch (_) {}
    try {
      biometric = await _vault.biometricStatus();
    } catch (_) {}
    if (!mounted) return;
    setState(() {
      _items = items;
      _albums = albums;
      _settings = settings;
      _biometric = biometric;
      _screen = _Screen.home;
    });
    _postUnlockPrompts(settings);
  }

  /// After entering home: first the intruder-attempt notice (real
  /// vault only — a decoy session must never hint at it), then the
  /// recovery-key setup offer. Sequential, so dialogs never stack.
  void _postUnlockPrompts(VaultSettings settings) {
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      if (!mounted || _screen != _Screen.home) return;
      if (!settings.decoy && settings.intruderNewCount > 0) {
        final n = settings.intruderNewCount;
        final view = await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            icon: const Icon(
              Icons.photo_camera_outlined,
              color: _kDanger,
              size: 34,
            ),
            title: const Text('Intruder attempts'),
            content: Text(
              'Someone entered the wrong PIN several times, so Aaral '
              'took ${n == 1 ? 'a photo' : '$n photos'} with the front '
              'camera. You can see ${n == 1 ? 'it' : 'them'} in '
              'Settings → Intruder attempts.',
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Later'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('View now'),
              ),
            ],
          ),
        );
        await _vault.markIntruderSeen();
        if (!mounted) return;
        if (view == true) {
          await Navigator.push<bool>(
            context,
            MaterialPageRoute(
              builder: (_) => IntruderAttemptsScreen(vault: _vault),
            ),
          );
          if (!mounted) return;
        }
        await _reloadSettingsAndBiometric();
        if (!mounted || _screen != _Screen.home) return;
      }
      _maybePromptRecoverySetup(settings);
    });
  }

  /// After opening the real vault without a recovery key, offer setup
  /// once per session. Settings keeps a warning until it is done.
  void _maybePromptRecoverySetup(VaultSettings settings) {
    if (settings.decoy || settings.hasRecovery || _recoveryPromptShown) {
      return;
    }
    _recoveryPromptShown = true;
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      if (!mounted || _screen != _Screen.home) return;
      final go = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(Icons.key_outlined, color: _kAccent, size: 34),
          title: const Text('Set up your recovery key'),
          content: const Text(
            'A 24-word recovery key lets you open the vault if you forget '
            'your PIN, and restore an encrypted backup on a new phone.\n\n'
            'Without it, a forgotten PIN means your files are lost forever.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Later'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Set up now'),
            ),
          ],
        ),
      );
      if (go == true && mounted) {
        final done = await Navigator.push<bool>(
          context,
          MaterialPageRoute(builder: (_) => RecoverySetupScreen(vault: _vault)),
        );
        if (done == true) await _reloadSettingsAndBiometric();
      }
    });
  }

  Future<void> _forgotPinFlow() async {
    final phrase = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => const PhraseEntryScreen(
          title: 'Forgot PIN',
          subtitle:
              'Enter your 24-word recovery key to open the vault. '
              'You will then set a new PIN.',
        ),
      ),
    );
    if (phrase == null || !mounted) return;
    setState(() => _busy = true);
    try {
      final (status, untilMs) = await _vault.recoverWithPhrase(phrase);
      if (!mounted) return;
      if (status == 'locked') {
        _lockUntil = untilMs == null
            ? DateTime.now().add(const Duration(seconds: 30))
            : DateTime.fromMillisecondsSinceEpoch(untilMs);
        _startLockTimer();
        setState(() => _pinReset++);
        showSnack(
          context,
          'Too many wrong attempts. Wait, then try again.',
          duration: const Duration(seconds: 6),
        );
        return;
      }
      if (status != 'ok') {
        showSnack(
          context,
          'That recovery key did not open the vault. Check the words '
          'and their order.',
          duration: const Duration(seconds: 6),
        );
        return;
      }
      // Vault is open via the phrase: force a fresh PIN before home.
      final done = await Navigator.push<bool>(
        context,
        MaterialPageRoute(
          builder: (_) => _TwoStepPinScreen(
            title: 'Set a new PIN',
            subtitle:
                'Your recovery key opened the vault. Choose a new '
                '6-digit PIN.',
            onDone: (pin) async {
              final st = await _vault.resetPinAfterRecovery(pin);
              return switch (st) {
                'ok' => null,
                'same' =>
                  'That PIN is already used by another vault on this '
                      'phone. Choose a different PIN.',
                _ => 'Could not set the PIN, try again.',
              };
            },
          ),
        ),
      );
      if (!mounted) return;
      if (done == true) {
        _pinError = null;
        _lockUntil = null;
        await _enterHome();
      } else {
        // Backed out without a new PIN: lock again for safety.
        await _lockNow();
      }
    } catch (_) {
      if (mounted) showSnack(context, 'Something went wrong, try again');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _restoreFromSetupFlow() async {
    final choice = await showModalBottomSheet<String>(
      context: context,
      builder: (context) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const Text(
                'Restore your vault',
                style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 6),
              const Text(
                'You will need your 24-word recovery key either way.',
                style: TextStyle(color: _kMuted),
              ),
              const SizedBox(height: 16),
              ListTile(
                leading: const Icon(Icons.cloud_download_outlined),
                title: const Text('Restore from Google Drive'),
                subtitle: const Text(
                  'Sign in to the Drive account holding your backup',
                ),
                onTap: () => Navigator.pop(context, 'drive'),
              ),
              ListTile(
                leading: const Icon(Icons.send_outlined),
                title: const Text('Restore from Telegram'),
                subtitle: const Text(
                  'Log in to the Telegram account holding your backup',
                ),
                onTap: () => Navigator.pop(context, 'telegram'),
              ),
              ListTile(
                leading: const Icon(Icons.folder_open_outlined),
                title: const Text('Restore from a backup file'),
                subtitle: const Text('Choose a .aaralbak file'),
                onTap: () => Navigator.pop(context, 'file'),
              ),
            ],
          ),
        ),
      ),
    );
    if (!mounted || choice == null) return;
    if (choice == 'file') {
      final ok = await restoreBackupFlow(
        context,
        _vault,
        replacesExisting: false,
      );
      if (ok && mounted) await _enterHome();
      return;
    }
    if (choice == 'telegram') {
      final st = await showProgressWhile(
        context,
        'Checking Telegram...',
        () => _vault.telegramStatus(),
      );
      final connected = st['connected'] == true;
      if (!mounted) return;
      final go = await showTelegramRestoreStepsDialog(
        context,
        connected: connected,
        replacesExisting: false,
      );
      if (!go || !mounted) return;
      await _restoreFromTelegramFirstRun();
      return;
    }
    // Drive: connect first (asks for the Client ID if setup is new),
    // then phrase + PIN, then download and restore.
    final settings = await _vault.getSettings();
    if (!mounted) return;
    if (!settings.driveConnected) {
      String? clientId;
      if (!settings.driveConfigured) {
        final controller = TextEditingController();
        final entered = await showDialog<String>(
          context: context,
          builder: (context) => AlertDialog(
            title: const Text('Connect Google Drive'),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'Paste the OAuth Client ID from your Google Cloud '
                  'setup (see the setup guide), then sign in.',
                ),
                const SizedBox(height: 14),
                TextField(
                  controller: controller,
                  autocorrect: false,
                  enableSuggestions: false,
                  decoration: const InputDecoration(
                    labelText: 'OAuth Client ID',
                    border: OutlineInputBorder(),
                  ),
                ),
              ],
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context),
                child: const Text('Cancel'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, controller.text.trim()),
                child: const Text('Continue'),
              ),
            ],
          ),
        );
        if (entered == null || entered.isEmpty || !mounted) return;
        clientId = entered;
      }
      showSnack(context, 'Opening Google sign-in...');
      final connect = await _vault.driveConnect(clientId: clientId);
      if (!mounted) return;
      if (connect.status != 'ok') {
        showSnack(
          context,
          connect.status == 'notConfigured'
              ? 'Google Drive is not set up yet. Follow the setup guide first.'
              : 'Could not connect Google Drive. Try again.',
          duration: const Duration(seconds: 6),
        );
        return;
      }
    }
    final phrase = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => const PhraseEntryScreen(
          title: 'Restore from Drive',
          subtitle:
              'Enter the 24-word recovery key for this backup. '
              'Without it the backup cannot be opened.',
        ),
      ),
    );
    if (phrase == null || !mounted) return;
    String? newPin;
    final pinDone = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => _TwoStepPinScreen(
          title: 'Set a PIN for this vault',
          subtitle: 'This PIN will open the restored vault on this phone.',
          onDone: (pin) async {
            newPin = pin;
            return null;
          },
        ),
      ),
    );
    if (pinDone != true || newPin == null || !mounted) return;
    final status = await showProgressWhile(
      context,
      'Downloading backup from Google Drive...',
      () => _vault.driveRestore(phrase, newPin!),
    );
    if (!mounted) return;
    if (status == 'ok') {
      await _enterHome();
    } else {
      showSnack(context, switch (status) {
        'noBackup' => 'No Aaral backup was found in this Drive account.',
        'wrongPhrase' =>
          'That recovery key does not open this backup. Nothing changed.',
        'corrupt' =>
          'The Drive backup is damaged or not an Aaral backup. '
              'Nothing changed.',
        _ => 'Restore failed. Nothing changed.',
      }, duration: const Duration(seconds: 6));
    }
  }

  /// First-run restore from Telegram: own api_id/api_hash, phone,
  /// code, 2FA if set, then recovery key + new PIN, then download.
  Future<void> _restoreFromTelegramFirstRun() async {
    Future<String?> ask(
      String title,
      String body,
      String label, {
      bool obscure = false,
      TextInputType keyboard = TextInputType.text,
      String initial = '',
      bool sensitive = false,
    }) {
      final controller = TextEditingController(text: initial);
      final dialog = AlertDialog(
        title: Text(title),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(body),
            const SizedBox(height: 14),
            TextField(
              controller: controller,
              obscureText: obscure,
              keyboardType: keyboard,
              autocorrect: false,
              decoration: InputDecoration(
                labelText: label,
                border: const OutlineInputBorder(),
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, controller.text.trim()),
            child: const Text('Continue'),
          ),
        ],
      );
      return showDialog<String>(
        context: context,
        // api_id/api_hash entry stays screenshot-blocked (v0.6.6).
        builder: (context) =>
            sensitive ? SensitiveScreenGuard(child: dialog) : dialog,
      );
    }

    final st = await showProgressWhile(
      context,
      'Checking Telegram...',
      () => _vault.telegramStatus(),
    );
    if (!mounted) return;
    Map<String, dynamic> r;
    if (st['configured'] != true) {
      final apiId = await ask(
        'Restore from Telegram',
        'Enter your own api_id from my.telegram.org (API '
            'development tools), then log in to the account holding '
            'your backup.',
        'api_id',
        keyboard: TextInputType.number,
        sensitive: true,
      );
      if (apiId == null || apiId.isEmpty || !mounted) return;
      final apiHash = await ask(
        'Restore from Telegram',
        'Now paste the api_hash from my.telegram.org.',
        'api_hash',
        obscure: true,
        sensitive: true,
      );
      if (apiHash == null || apiHash.isEmpty || !mounted) return;
      r = await showProgressWhile(
        context,
        'Connecting to Telegram...',
        () => _vault.telegramConnect(apiId: apiId, apiHash: apiHash),
      );
    } else {
      r = await showProgressWhile(
        context,
        'Connecting to Telegram...',
        () => _vault.telegramConnect(),
      );
    }
    if (!mounted) return;
    var lastPhone = '';
    while (mounted && r['status'] != 'ok') {
      final status = r['status'] as String? ?? 'error';
      if (status == 'waitPhone') {
        final phone = await ask(
          'Telegram login',
          'Enter your Telegram phone number in international format.',
          'Phone number',
          keyboard: TextInputType.phone,
          initial: lastPhone,
        );
        if (phone == null || phone.isEmpty || !mounted) return;
        lastPhone = phone;
        r = await showProgressWhile(
          context,
          'Talking to Telegram...',
          () => _vault.telegramSubmitPhone(phone),
        );
      } else if (status == 'waitCode') {
        // v0.6.4: says where the code went, Resend with
        // countdown, wrong-number start over, inline errors.
        lastPhone = (r['codePhone'] as String?) ?? lastPhone;
        final next = await showTelegramCodeDialog(context, _vault, r);
        if (next == null || !mounted) return;
        r = next;
        continue;
      } else if (status == 'waitPassword') {
        final next = await showTelegramPasswordDialog(context, _vault, r);
        if (next == null || !mounted) return;
        r = next;
        continue;
      } else {
        showSnack(
          context,
          (r['error'] as String?) ?? 'Could not connect Telegram. Try again.',
          duration: const Duration(seconds: 6),
        );
        return;
      }
      final error = r['error'] as String?;
      if (mounted && error != null && error.isNotEmpty) {
        showSnack(context, error, duration: const Duration(seconds: 6));
      }
    }
    if (!mounted) return;
    final phrase = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => const PhraseEntryScreen(
          title: 'Restore from Telegram',
          subtitle:
              'Enter the 24-word recovery key for this backup. '
              'Without it the backup cannot be opened.',
        ),
      ),
    );
    if (phrase == null || !mounted) return;
    String? newPin;
    final pinDone = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => _TwoStepPinScreen(
          title: 'Set a PIN for this vault',
          subtitle: 'This PIN will open the restored vault on this phone.',
          onDone: (pin) async {
            newPin = pin;
            return null;
          },
        ),
      ),
    );
    if (pinDone != true || newPin == null || !mounted) return;
    final result = await showProgressWhile(
      context,
      'Downloading backup from Telegram...',
      () => _vault.telegramRestore(phrase, newPin!),
    );
    if (!mounted) return;
    if (result['status'] == 'ok') {
      await _enterHome();
    } else {
      showSnack(context, switch (result['status']) {
        'noBackup' => 'No Aaral backup was found in this Telegram account.',
        'wrongPhrase' =>
          'That recovery key does not open this backup. Nothing changed.',
        'corrupt' =>
          'The Telegram backup is damaged or not an Aaral backup. '
              'Nothing changed.',
        _ => 'Restore failed. Nothing changed.',
      }, duration: const Duration(seconds: 6));
    }
  }

  Future<void> _reload() async {
    try {
      final items = await _vault.listItems();
      final albums = await _vault.listAlbums();
      if (!mounted) return;
      setState(() {
        _items = items;
        _albums = albums;
      });
    } catch (_) {}
  }

  Future<void> _reloadSettingsAndBiometric() async {
    try {
      final settings = await _vault.getSettings();
      if (mounted) setState(() => _settings = settings);
    } catch (_) {}
    await _refreshBiometric();
  }

  // ---- import ----------------------------------------------------------------------

  // ---- lock (import) flow ----------------------------------------------------
  // "Lock" = encrypt into the vault, verify the copy, then delete the
  // gallery original (Android consent dialog). Photos/videos go through
  // our own MediaStore picker so the originals are reliably deletable;
  // the system Photo Picker remains as fallback when the gallery
  // permission is declined.

  Future<void> _importFlow({String? albumId}) async {
    final kind = await showModalBottomSheet<String>(
      context: context,
      builder: (context) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const Text(
                'Lock into vault',
                style: TextStyle(fontSize: 19, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 6),
              const Text(
                'Locked files are encrypted in the vault and removed '
                'from the gallery / Files. Unlocking returns them to '
                'the same place.',
                style: TextStyle(color: _kMuted, fontSize: 14),
              ),
              const SizedBox(height: 18),
              _ImportOption(
                icon: Icons.photo_library_outlined,
                title: 'Lock photos & videos',
                subtitle: 'Pick from your gallery — originals are deleted',
                onTap: () => Navigator.pop(context, 'gallery'),
              ),
              const SizedBox(height: 12),
              _ImportOption(
                icon: Icons.folder_open_outlined,
                title: 'Lock file / PDF',
                subtitle: 'Documents or any other file — original is deleted',
                onTap: () => Navigator.pop(context, 'file'),
              ),
              const SizedBox(height: 12),
              _ImportOption(
                icon: Icons.image_search_outlined,
                title: 'Use system Photo Picker',
                subtitle:
                    'No gallery permission needed; you delete '
                    'originals yourself',
                onTap: () => Navigator.pop(context, 'photo'),
              ),
            ],
          ),
        ),
      ),
    );
    if (kind == null || !mounted) return;

    if (kind == 'gallery') {
      final result = await _galleryLockFlow(albumId: albumId);
      if (result != null) await _reportImport(result);
      return;
    }

    try {
      final result = await runWithLockAnimation<ImportResult>(
        context: context,
        vault: _vault,
        op: 'lock',
        tiles: const [],
        task: () => _vault.pickAndImport(kind: kind, albumId: albumId),
        completion: lockCompletion,
      );
      await _reportImport(result);
    } catch (_) {
      if (mounted) showSnack(context, 'Could not lock the file, try again');
    }
  }

  Future<void> _reportImport(ImportResult result) async {
    if (result.imported > 0) {
      await _reload();
      if (!mounted) return;
      final base = result.imported == 1
          ? '1 file locked in the vault.'
          : '${result.imported} files locked in the vault.';
      final extra = switch (result.deleteStatus) {
        'deleted' => ' Originals deleted from the gallery / Files.',
        'partial' =>
          ' Some originals are still in your gallery / file manager '
              '— please delete them yourself (including Trash).',
        'declined' =>
          ' The originals are still in your gallery / file manager '
              'because deletion was not allowed — please delete them '
              'yourself (including Trash).',
        'kept' =>
          ' You chose to keep the originals — they are still in your '
              'gallery / file manager.',
        'unsupported' =>
          ' The originals are still in your gallery / file manager '
              'and could not be deleted automatically — please delete '
              'them yourself (including Trash).',
        _ => '',
      };
      showSnack(context, '$base$extra', duration: const Duration(seconds: 6));
    }
    if (result.failed > 0 && mounted) {
      showSnack(
        context,
        '${result.failed} file(s) could not be locked — originals untouched',
      );
    }
  }

  /// Permission explanation -> system permission -> in-app picker.
  /// Returns the import result, or null if the user backed out / fell back.
  Future<ImportResult?> _galleryLockFlow({String? albumId}) async {
    var status = await _vault.galleryPermissionStatus();
    if (!mounted) return null;
    if (!status.images && !status.videos) {
      final choice = await showDialog<String>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(
            Icons.photo_library_outlined,
            color: _kAccent,
            size: 34,
          ),
          title: const Text('Gallery access needed'),
          content: const Text(
            'To lock photos and videos — and delete the originals from '
            'your gallery after the encrypted copy is verified — Aaral '
            'needs permission to see your gallery.\n\n'
            'Your files stay on this phone, encrypted. Android will '
            'ask before originals are deleted, unless you grant folder '
            'access or turn on auto-delete in Settings.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, 'picker'),
              child: const Text('Use Photo Picker'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, 'allow'),
              child: const Text('Allow access'),
            ),
          ],
        ),
      );
      if (!mounted) return null;
      if (choice == 'picker') {
        // Fallback path; report through the normal import reporting.
        try {
          final result = await _vault.pickAndImport(
            kind: 'photo',
            albumId: albumId,
          );
          return result;
        } catch (_) {
          if (mounted) {
            showSnack(context, 'Could not lock the file, try again');
          }
          return null;
        }
      }
      if (choice != 'allow') return null;
      status = await _vault.requestGalleryPermission();
      if (!mounted) return null;
      if (!status.images && !status.videos) {
        showSnack(
          context,
          'Gallery permission was not granted. You can still lock '
          'photos with the system Photo Picker.',
          duration: const Duration(seconds: 6),
        );
        return null;
      }
    }
    final result = await Navigator.push<ImportResult>(
      context,
      MaterialPageRoute(
        builder: (_) => GalleryPickerScreen(vault: _vault, albumId: albumId),
      ),
    );
    return result;
  }

  // ---- build -------------------------------------------------------------------------

  @override
  Widget build(BuildContext context) {
    switch (_screen) {
      case _Screen.loading:
        return const Scaffold(
          body: _GradientBackground(
            child: Center(child: CircularProgressIndicator()),
          ),
        );
      case _Screen.setup:
        return _SetupScreen(
          firstPinEntered: _setupFirstPin != null,
          errorText: _pinError,
          busy: _busy,
          pinReset: _pinReset,
          onPin: _onSetupPin,
          onRestore: _restoreFromSetupFlow,
        );
      case _Screen.unlock:
        final lockedSeconds = _lockUntil == null
            ? 0
            : _lockUntil!.difference(DateTime.now()).inSeconds;
        return _UnlockScreen(
          errorText: _pinError,
          busy: _busy,
          pinReset: _pinReset,
          lockedSeconds: lockedSeconds > 0 ? lockedSeconds : 0,
          fingerprintEnabled: _biometric.enabled,
          onPin: _onUnlockPin,
          onFingerprint: _tryBiometricUnlock,
          onForgotPin: _forgotPinFlow,
        );
      case _Screen.home:
        return HomeScreen(
          vault: _vault,
          items: _items,
          albums: _albums,
          thumbCache: _thumbCache,
          settings: _settings,
          biometric: _biometric,
          onLock: _lockNow,
          onReload: _reload,
          onImport: _importFlow,
          onSettingsChanged: _reloadSettingsAndBiometric,
        );
    }
  }
}

class _ImportOption extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  const _ImportOption({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: _kSurface2,
      borderRadius: BorderRadius.circular(18),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(18),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Container(
                width: 48,
                height: 48,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: _kAccent.withValues(alpha: 0.16),
                ),
                child: Icon(icon, color: _kAccent, size: 24),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: const TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      subtitle,
                      style: const TextStyle(color: _kMuted, fontSize: 13.5),
                    ),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right, color: _kMuted),
            ],
          ),
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// In-app gallery picker: real MediaStore items, multi-select, then "Lock"
// encrypts + verifies + deletes the gallery originals (consent dialog).
// ---------------------------------------------------------------------------

class GalleryPickerScreen extends StatefulWidget {
  final VaultChannel vault;
  final String? albumId;
  const GalleryPickerScreen({super.key, required this.vault, this.albumId});

  @override
  State<GalleryPickerScreen> createState() => _GalleryPickerScreenState();
}

class _GalleryPickerScreenState extends State<GalleryPickerScreen> {
  static const _pageSize = 300;
  final List<GalleryItem> _items = [];
  final Set<String> _selected = {};
  final Map<String, Future<Uint8List?>> _thumbCache = {};
  bool _loading = true;
  bool _loadingMore = false;
  bool _locking = false;
  bool _hasMore = true;
  String? _error;

  /// Photos and videos are picked from separate tabs, never mixed.
  bool _showVideos = false;

  @override
  void initState() {
    super.initState();
    _loadMore(first: true);
  }

  Future<void> _loadMore({bool first = false}) async {
    if (_loadingMore || (!_hasMore && !first)) return;
    setState(() {
      if (first) {
        _loading = true;
      } else {
        _loadingMore = true;
      }
    });
    try {
      final page = await widget.vault.listGalleryMedia(
        limit: _pageSize,
        offset: _items.length,
      );
      if (!mounted) return;
      setState(() {
        _items.addAll(page);
        _hasMore = page.length == _pageSize;
        _loading = false;
        _loadingMore = false;
        _error = null;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _loadingMore = false;
        _error =
            'Could not read your gallery. Check the permission '
            'in Android Settings and try again.';
      });
    }
  }

  void _toggle(GalleryItem item) {
    setState(() {
      if (!_selected.remove(item.uri)) _selected.add(item.uri);
    });
  }

  Future<void> _lockSelected() async {
    if (_selected.isEmpty || _locking) return;
    final count = _selected.length;
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.lock_outline_rounded, color: _kAccent, size: 34),
        title: Text(count == 1 ? 'Lock 1 item?' : 'Lock $count items?'),
        content: const Text(
          'Selected photos/videos will be encrypted into the vault. '
          'After each encrypted copy is verified, the originals are '
          'removed from your gallery.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Lock'),
          ),
        ],
      ),
    );
    if (yes != true || !mounted) return;
    setState(() => _locking = true);
    try {
      final selectedItems = _items
          .where((i) => _selected.contains(i.uri))
          .toList();
      final result = await runWithLockAnimation<ImportResult>(
        context: context,
        vault: widget.vault,
        op: 'lock',
        tiles: [
          for (final item in selectedItems)
            LockTile(
              thumb: _thumbCache.putIfAbsent(
                item.uri,
                () => widget.vault.galleryThumbnail(item.uri),
              ),
              icon: item.isVideo ? Icons.movie_outlined : Icons.photo_outlined,
            ),
        ],
        task: () =>
            widget.vault.lockMedia(_selected.toList(), albumId: widget.albumId),
        completion: lockCompletion,
      );
      if (!mounted) return;
      Navigator.pop(context, result);
    } catch (_) {
      if (!mounted) return;
      setState(() => _locking = false);
      showSnack(context, 'Locking failed — gallery originals untouched');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(
          _selected.isEmpty ? 'Select to lock' : '${_selected.length} selected',
        ),
        actions: [
          if (_selected.isNotEmpty)
            TextButton(
              onPressed: () => setState(_selected.clear),
              child: const Text('Clear'),
            ),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 10, 16, 6),
            child: SegmentedButton<bool>(
              segments: const [
                ButtonSegment(
                  value: false,
                  icon: Icon(Icons.photo_outlined),
                  label: Text('Photos'),
                ),
                ButtonSegment(
                  value: true,
                  icon: Icon(Icons.movie_outlined),
                  label: Text('Videos'),
                ),
              ],
              selected: {_showVideos},
              onSelectionChanged: (s) => setState(() => _showVideos = s.first),
            ),
          ),
          Expanded(
            child: Stack(
              children: [
                if (_loading)
                  const Center(child: CircularProgressIndicator())
                else if (_error != null)
                  _EmptyState(
                    icon: Icons.photo_library_outlined,
                    title: 'Gallery unavailable',
                    message: _error!,
                    actionLabel: 'Try again',
                    onAction: () => _loadMore(first: true),
                  )
                else if (_items.where((i) => i.isVideo == _showVideos).isEmpty)
                  _EmptyState(
                    icon: _showVideos
                        ? Icons.movie_outlined
                        : Icons.photo_outlined,
                    title: _showVideos ? 'No videos' : 'No photos',
                    message:
                        'Nothing here, or Aaral only has access to '
                        'selected items. Try Load more below if you '
                        'have a large gallery.',
                    actionLabel: _hasMore ? 'Load more' : null,
                    onAction: _hasMore ? () => _loadMore() : null,
                  )
                else
                  Builder(
                    builder: (context) {
                      final visible = _items
                          .where((i) => i.isVideo == _showVideos)
                          .toList();
                      return GridView.builder(
                        padding: const EdgeInsets.fromLTRB(4, 4, 4, 110),
                        gridDelegate:
                            const SliverGridDelegateWithFixedCrossAxisCount(
                              crossAxisCount: 3,
                              crossAxisSpacing: 4,
                              mainAxisSpacing: 4,
                            ),
                        itemCount: visible.length + (_hasMore ? 1 : 0),
                        itemBuilder: (context, i) {
                          if (i == visible.length) {
                            return Center(
                              child: _loadingMore
                                  ? const CircularProgressIndicator()
                                  : OutlinedButton(
                                      onPressed: () => _loadMore(),
                                      child: const Text('Load more'),
                                    ),
                            );
                          }
                          final item = visible[i];
                          final selected = _selected.contains(item.uri);
                          return _GalleryCell(
                            vault: widget.vault,
                            item: item,
                            selected: selected,
                            thumbCache: _thumbCache,
                            onTap: () => _toggle(item),
                          );
                        },
                      );
                    },
                  ),
              ],
            ),
          ),
        ],
      ),
      bottomNavigationBar: _selected.isEmpty
          ? null
          : SafeArea(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
                child: FilledButton.icon(
                  onPressed: _locking ? null : _lockSelected,
                  icon: const Icon(Icons.lock_rounded),
                  label: Text(
                    _selected.length == 1
                        ? 'Lock 1 item'
                        : 'Lock ${_selected.length} items',
                  ),
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 16),
                  ),
                ),
              ),
            ),
    );
  }
}

class _GalleryCell extends StatelessWidget {
  final VaultChannel vault;
  final GalleryItem item;
  final bool selected;
  final Map<String, Future<Uint8List?>> thumbCache;
  final VoidCallback onTap;

  const _GalleryCell({
    required this.vault,
    required this.item,
    required this.selected,
    required this.thumbCache,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final future = thumbCache.putIfAbsent(
      item.uri,
      () => vault.galleryThumbnail(item.uri),
    );
    return GestureDetector(
      onTap: onTap,
      child: Stack(
        fit: StackFit.expand,
        children: [
          Container(color: _kSurface),
          FutureBuilder<Uint8List?>(
            future: future,
            builder: (context, snapshot) {
              final bytes = snapshot.data;
              if (bytes == null) {
                return Center(
                  child: Icon(
                    item.isVideo ? Icons.movie_outlined : Icons.image_outlined,
                    color: _kMuted,
                    size: 30,
                  ),
                );
              }
              return Image.memory(
                bytes,
                fit: BoxFit.cover,
                gaplessPlayback: true,
              );
            },
          ),
          if (item.isVideo)
            Positioned(
              left: 6,
              bottom: 6,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                decoration: BoxDecoration(
                  color: Colors.black.withValues(alpha: 0.65),
                  borderRadius: BorderRadius.circular(7),
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const Icon(
                      Icons.play_arrow_rounded,
                      size: 13,
                      color: Colors.white,
                    ),
                    if (item.durationMs > 0) ...[
                      const SizedBox(width: 2),
                      Text(
                        formatDuration(item.durationMs),
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 11,
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
          if (selected) Container(color: _kAccent.withValues(alpha: 0.28)),
          Positioned(
            top: 6,
            right: 6,
            child: Container(
              width: 26,
              height: 26,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: selected
                    ? _kAccent
                    : Colors.black.withValues(alpha: 0.35),
                border: Border.all(
                  color: selected ? _kAccent : Colors.white70,
                  width: 1.4,
                ),
              ),
              child: selected
                  ? const Icon(Icons.check_rounded, size: 17, color: _kOnAccent)
                  : null,
            ),
          ),
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// PIN screens: gradient backdrop, logo mark, custom round keypad.
// ---------------------------------------------------------------------------

class _GradientBackground extends StatelessWidget {
  final Widget child;
  const _GradientBackground({required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [Color(0xFF131C33), _kBg, Color(0xFF090D17)],
          stops: [0, 0.55, 1],
        ),
      ),
      child: Stack(
        children: [
          // Soft golden glow behind the logo area.
          Positioned(
            top: -120,
            left: 0,
            right: 0,
            child: Center(
              child: Container(
                width: 340,
                height: 340,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: RadialGradient(
                    colors: [
                      _kAccent.withValues(alpha: 0.14),
                      _kAccent.withValues(alpha: 0),
                    ],
                  ),
                ),
              ),
            ),
          ),
          child,
        ],
      ),
    );
  }
}

/// The Aaral mark (v0.6.7): a blue glass shield holding a bold gold
/// "A" whose body holds a keyhole — the initial itself is the vault
/// door, behind a shield. Same artwork as the launcher icon, embedded
/// as base64 WebP (see logo_image.dart); the flat painter below is
/// only a fallback if decoding ever fails.
class _LogoMark extends StatelessWidget {
  final double size;
  const _LogoMark({this.size = 84});

  static final _bytes = base64Decode(kAaralLogoWebpBase64);

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(size * 0.24);
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: const Color(0xFF05082B),
        borderRadius: radius,
        border: Border.all(
          color: const Color(0xFF22D3EE).withValues(alpha: 0.35),
        ),
        boxShadow: [
          BoxShadow(
            color: const Color(0xFF0EA5E9).withValues(alpha: 0.28),
            blurRadius: 24,
            spreadRadius: 1,
            offset: const Offset(0, 8),
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: radius,
        child: Image.memory(
          _bytes,
          width: size,
          height: size,
          fit: BoxFit.cover,
          filterQuality: FilterQuality.medium,
          errorBuilder: (context, error, stackTrace) =>
              CustomPaint(painter: _AaralMarkPainter()),
        ),
      ),
    );
  }
}

/// Flat fallback for [_LogoMark]: blue shield, gold "A", keyhole.
class _AaralMarkPainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final s = size.width / 108;
    Offset p(double x, double y) => Offset(x * s, y * s);

    Path shield(double inset) {
      final l = 29 + inset, r = 79 - inset, t = 25 + inset * 1.2;
      final b = 85.5 - inset * 1.2;
      return Path()
        ..moveTo(p(54, t).dx, p(54, t).dy)
        ..cubicTo(p(62, t + 5).dx, p(62, t + 5).dy, p(71, t + 8).dx,
            p(71, t + 8).dy, p(r, t + 10.5).dx, p(r, t + 10.5).dy)
        ..lineTo(p(r, 56).dx, p(r, 56).dy)
        ..cubicTo(p(r, 69).dx, p(r, 69).dy, p(68.5, 79).dx, p(68.5, 79).dy,
            p(54, b).dx, p(54, b).dy)
        ..cubicTo(p(39.5, 79).dx, p(39.5, 79).dy, p(l, 69).dx, p(l, 69).dy,
            p(l, 56).dx, p(l, 56).dy)
        ..lineTo(p(l, t + 10.5).dx, p(l, t + 10.5).dy)
        ..cubicTo(p(37, t + 8).dx, p(37, t + 8).dy, p(46, t + 5).dx,
            p(46, t + 5).dy, p(54, t).dx, p(54, t).dy)
        ..close();
    }

    canvas.drawPath(
      shield(0),
      Paint()..color = const Color(0xFF0B2A5E),
    );
    canvas.drawPath(
      shield(0),
      Paint()
        ..color = const Color(0xFF22D3EE)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.4 * s,
    );
    canvas.drawPath(
      shield(4.5),
      Paint()..color = const Color(0xFF0E3572),
    );

    // Gold A.
    final a = Path()
      ..moveTo(p(46.5, 43).dx, p(46.5, 43).dy)
      ..lineTo(p(61.5, 43).dx, p(61.5, 43).dy)
      ..lineTo(p(70, 68).dx, p(70, 68).dy)
      ..lineTo(p(60.5, 68).dx, p(60.5, 68).dy)
      ..lineTo(p(58.2, 61.5).dx, p(58.2, 61.5).dy)
      ..lineTo(p(49.8, 61.5).dx, p(49.8, 61.5).dy)
      ..lineTo(p(47.5, 68).dx, p(47.5, 68).dy)
      ..lineTo(p(38, 68).dx, p(38, 68).dy)
      ..close();
    canvas.drawPath(a, Paint()..color = const Color(0xFFE8B95C));

    // Keyhole cut into the A.
    final navy = Paint()..color = const Color(0xFF0B2A5E);
    canvas.drawCircle(p(54, 49.6), 2.7 * s, navy);
    final stem = Path()
      ..moveTo(p(52.7, 51.2).dx, p(52.7, 51.2).dy)
      ..lineTo(p(55.3, 51.2).dx, p(55.3, 51.2).dy)
      ..lineTo(p(56, 58.6).dx, p(56, 58.6).dy)
      ..lineTo(p(52, 58.6).dx, p(52, 58.6).dy)
      ..close();
    canvas.drawPath(stem, navy);
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

class _BrandHeader extends StatelessWidget {
  final String tagline;
  const _BrandHeader({required this.tagline});

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        const _LogoMark(),
        const SizedBox(height: 18),
        const Text(
          'Aaral',
          style: TextStyle(
            fontSize: 36,
            fontWeight: FontWeight.w800,
            letterSpacing: 1,
          ),
        ),
        const SizedBox(height: 6),
        Text(
          tagline,
          textAlign: TextAlign.center,
          style: const TextStyle(color: _kMuted, fontSize: 14.5, height: 1.4),
        ),
      ],
    );
  }
}

class _SetupScreen extends StatelessWidget {
  final bool firstPinEntered;
  final String? errorText;
  final bool busy;
  final int pinReset;
  final ValueChanged<String> onPin;
  final VoidCallback onRestore;

  const _SetupScreen({
    required this.firstPinEntered,
    required this.errorText,
    required this.busy,
    required this.pinReset,
    required this.onPin,
    required this.onRestore,
  });

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 36, 24, 24),
            child: Column(
              children: [
                const _BrandHeader(
                  tagline:
                      'Your private photos and documents, protected with real '
                      'encryption.\nNo account, no ads, '
                      'no internet needed.',
                ),
                const SizedBox(height: 24),
                Container(
                  padding: const EdgeInsets.all(16),
                  decoration: BoxDecoration(
                    color: _kAccent.withValues(alpha: 0.09),
                    borderRadius: BorderRadius.circular(18),
                    border: Border.all(
                      color: _kAccent.withValues(alpha: 0.45),
                      width: 0.9,
                    ),
                  ),
                  child: const Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Icon(
                        Icons.warning_amber_rounded,
                        color: _kAccent,
                        size: 22,
                      ),
                      SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'After creating the vault you will set up a 24-word '
                          'recovery key. Keep it written down somewhere safe: '
                          'if you forget both your PIN and the recovery key, '
                          'your files cannot be recovered.',
                          style: TextStyle(fontSize: 14, height: 1.45),
                        ),
                      ),
                    ],
                  ),
                ),
                PinPad(
                  key: ValueKey('setup-$pinReset'),
                  title: firstPinEntered
                      ? 'Enter the PIN again to confirm'
                      : 'Create a 6-digit PIN',
                  errorText: errorText,
                  enabled: !busy,
                  busy: busy,
                  onComplete: onPin,
                ),
                TextButton.icon(
                  onPressed: busy ? null : onRestore,
                  icon: const Icon(Icons.restore_outlined, size: 19),
                  label: const Text('Restore from encrypted backup'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _UnlockScreen extends StatelessWidget {
  final String? errorText;
  final bool busy;
  final int pinReset;
  final int lockedSeconds;
  final bool fingerprintEnabled;
  final ValueChanged<String> onPin;
  final VoidCallback onFingerprint;
  final VoidCallback onForgotPin;

  const _UnlockScreen({
    required this.errorText,
    required this.busy,
    required this.pinReset,
    required this.lockedSeconds,
    required this.fingerprintEnabled,
    required this.onPin,
    required this.onFingerprint,
    required this.onForgotPin,
  });

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 44, 24, 24),
            child: Column(
              children: [
                const _BrandHeader(
                  tagline: 'Your private vault — encrypted, offline',
                ),
                if (lockedSeconds > 0) ...[
                  const SizedBox(height: 22),
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 16,
                      vertical: 13,
                    ),
                    decoration: BoxDecoration(
                      color: _kDanger.withValues(alpha: 0.1),
                      borderRadius: BorderRadius.circular(16),
                      border: Border.all(
                        color: _kDanger.withValues(alpha: 0.45),
                        width: 0.9,
                      ),
                    ),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        const Icon(
                          Icons.timer_outlined,
                          color: _kDanger,
                          size: 20,
                        ),
                        const SizedBox(width: 10),
                        Flexible(
                          child: Text(
                            'Too many wrong PIN attempts. '
                            'Try again in ${bnNum(lockedSeconds)} seconds.',
                            style: const TextStyle(
                              color: _kDanger,
                              fontSize: 14,
                              height: 1.4,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
                PinPad(
                  key: ValueKey('unlock-$pinReset'),
                  title: 'Enter PIN to unlock',
                  errorText: errorText,
                  enabled: !busy && lockedSeconds <= 0,
                  busy: busy,
                  onComplete: onPin,
                  onFingerprint:
                      fingerprintEnabled && lockedSeconds <= 0 && !busy
                      ? onFingerprint
                      : null,
                  showFingerprintSlot: fingerprintEnabled,
                ),
                if (fingerprintEnabled)
                  const Text(
                    'You can also unlock with your fingerprint',
                    style: TextStyle(color: _kMuted, fontSize: 13),
                  ),
                const SizedBox(height: 6),
                TextButton(
                  onPressed: busy ? null : onForgotPin,
                  child: const Text('Forgot PIN?'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Six-digit PIN pad with animated dots, shake on error, round keys.
/// Calls [onComplete] once 6 digits are entered. The parent recreates it
/// (via a changing key) to clear the entry.
class PinPad extends StatefulWidget {
  final String title;
  final String? errorText;
  final bool enabled;
  final bool busy;
  final ValueChanged<String> onComplete;
  final VoidCallback? onFingerprint;
  final bool showFingerprintSlot;

  const PinPad({
    super.key,
    required this.title,
    required this.onComplete,
    this.errorText,
    this.enabled = true,
    this.busy = false,
    this.onFingerprint,
    this.showFingerprintSlot = false,
  });

  @override
  State<PinPad> createState() => _PinPadState();
}

class _PinPadState extends State<PinPad> with SingleTickerProviderStateMixin {
  String _entered = '';
  late final AnimationController _shake;

  @override
  void initState() {
    super.initState();
    _shake = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 460),
    );
    if (widget.errorText != null) _shake.forward();
  }

  @override
  void didUpdateWidget(PinPad oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.errorText != null && widget.errorText != oldWidget.errorText) {
      _shake.forward(from: 0);
    }
  }

  @override
  void dispose() {
    _shake.dispose();
    super.dispose();
  }

  void _tap(String digit) {
    if (!widget.enabled || _entered.length >= 6) return;
    setState(() => _entered += digit);
    if (_entered.length == 6) {
      final pin = _entered;
      // Let the sixth dot render before the (slow) KDF work starts.
      Future.delayed(const Duration(milliseconds: 140), () {
        if (mounted) widget.onComplete(pin);
      });
    }
  }

  void _backspace() {
    if (!widget.enabled || _entered.isEmpty) return;
    setState(() => _entered = _entered.substring(0, _entered.length - 1));
  }

  @override
  Widget build(BuildContext context) {
    final hasError = widget.errorText != null;
    // PIN entry always blocks screenshots, even when the Settings
    // switch is off (v0.6.2).
    return SensitiveScreenGuard(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const SizedBox(height: 28),
          Text(
            widget.title,
            style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: 20),
          AnimatedBuilder(
            animation: _shake,
            builder: (context, child) {
              final t = _shake.value;
              final dx = math.sin(t * math.pi * 4) * 11 * (1 - t);
              return Transform.translate(offset: Offset(dx, 0), child: child);
            },
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: List.generate(6, (i) {
                final filled = i < _entered.length;
                return AnimatedContainer(
                  duration: const Duration(milliseconds: 180),
                  curve: Curves.easeOutBack,
                  margin: const EdgeInsets.symmetric(horizontal: 8),
                  width: filled ? 17 : 14,
                  height: filled ? 17 : 14,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: filled
                        ? (hasError ? _kDanger : _kAccent)
                        : Colors.transparent,
                    border: Border.all(
                      color: hasError
                          ? _kDanger
                          : (filled ? _kAccent : _kMuted),
                      width: 1.6,
                    ),
                    boxShadow: filled && !hasError
                        ? [
                            BoxShadow(
                              color: _kAccent.withValues(alpha: 0.45),
                              blurRadius: 10,
                            ),
                          ]
                        : null,
                  ),
                );
              }),
            ),
          ),
          SizedBox(
            height: 44,
            child: Center(
              child: widget.busy
                  ? const SizedBox(
                      width: 20,
                      height: 20,
                      child: CircularProgressIndicator(strokeWidth: 2.4),
                    )
                  : widget.errorText == null
                  ? null
                  : Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 12),
                      child: Text(
                        widget.errorText!,
                        textAlign: TextAlign.center,
                        style: const TextStyle(
                          color: _kDanger,
                          fontSize: 13.5,
                          height: 1.35,
                        ),
                      ),
                    ),
            ),
          ),
          for (final row in const [
            ['1', '2', '3'],
            ['4', '5', '6'],
            ['7', '8', '9'],
          ])
            Padding(
              padding: const EdgeInsets.only(bottom: 14),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  for (final d in row) ...[
                    _PinKey(
                      label: bnNum(d),
                      enabled: widget.enabled,
                      onTap: () => _tap(d),
                    ),
                    if (d != row.last) const SizedBox(width: 22),
                  ],
                ],
              ),
            ),
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              if (widget.showFingerprintSlot)
                _PinKey(
                  icon: Icons.fingerprint_rounded,
                  iconColor: _kAccent,
                  enabled: widget.onFingerprint != null,
                  onTap: widget.onFingerprint,
                )
              else
                const SizedBox(width: 74, height: 74),
              const SizedBox(width: 22),
              _PinKey(
                label: bnNum('0'),
                enabled: widget.enabled,
                onTap: () => _tap('0'),
              ),
              const SizedBox(width: 22),
              _PinKey(
                icon: Icons.backspace_outlined,
                enabled: widget.enabled && _entered.isNotEmpty,
                onTap: _backspace,
              ),
            ],
          ),
          const SizedBox(height: 18),
        ],
      ),
    );
  }
}

class _PinKey extends StatefulWidget {
  final String? label;
  final IconData? icon;
  final Color? iconColor;
  final bool enabled;
  final VoidCallback? onTap;

  const _PinKey({
    this.label,
    this.icon,
    this.iconColor,
    required this.enabled,
    required this.onTap,
  });

  @override
  State<_PinKey> createState() => _PinKeyState();
}

class _PinKeyState extends State<_PinKey> {
  bool _pressed = false;

  @override
  Widget build(BuildContext context) {
    final active = widget.enabled && widget.onTap != null;
    final fg = active ? _kText : _kMuted.withValues(alpha: 0.45);
    return AnimatedScale(
      scale: _pressed && active ? 0.9 : 1,
      duration: const Duration(milliseconds: 110),
      curve: Curves.easeOut,
      child: Material(
        color: _kSurface.withValues(alpha: 0.75),
        shape: CircleBorder(
          side: BorderSide(
            color: _pressed && active ? _kAccent : _kBorder,
            width: 0.9,
          ),
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          customBorder: const CircleBorder(),
          splashColor: _kAccent.withValues(alpha: 0.22),
          highlightColor: _kAccent.withValues(alpha: 0.1),
          onTap: active ? widget.onTap : null,
          onTapDown: (_) => setState(() => _pressed = true),
          onTapUp: (_) => setState(() => _pressed = false),
          onTapCancel: () => setState(() => _pressed = false),
          child: SizedBox(
            width: 74,
            height: 74,
            child: Center(
              child: widget.icon != null
                  ? Icon(
                      widget.icon,
                      size: 30,
                      color: active ? (widget.iconColor ?? fg) : fg,
                    )
                  : Text(
                      widget.label ?? '',
                      style: TextStyle(
                        fontSize: 27,
                        fontWeight: FontWeight.w600,
                        color: fg,
                      ),
                    ),
            ),
          ),
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Home: bottom navigation with Vault / Albums / Settings tabs.
// ---------------------------------------------------------------------------

typedef ImportCallback = Future<void> Function({String? albumId});

class HomeScreen extends StatefulWidget {
  final VaultChannel vault;
  final List<VaultItem> items;
  final List<Album> albums;
  final Map<String, Future<Uint8List?>> thumbCache;
  final VaultSettings settings;
  final BiometricStatus biometric;
  final VoidCallback onLock;
  final Future<void> Function() onReload;
  final ImportCallback onImport;
  final Future<void> Function() onSettingsChanged;

  const HomeScreen({
    super.key,
    required this.vault,
    required this.items,
    required this.albums,
    required this.thumbCache,
    required this.settings,
    required this.biometric,
    required this.onLock,
    required this.onReload,
    required this.onImport,
    required this.onSettingsChanged,
  });

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tab = 0;

  /// Tabs (Photos/Videos/Documents) whose grid currently has a
  /// multi-selection, reported by each ItemGrid (v0.6.6 back
  /// behaviour). [_clearSelectionSignal] tells every grid to drop
  /// its selection.
  final Set<int> _selectingTabs = {};
  final ValueNotifier<int> _clearSelectionSignal = ValueNotifier<int>(0);

  @override
  void dispose() {
    _clearSelectionSignal.dispose();
    super.dispose();
  }

  void _onSelectingChanged(int tab, bool selecting) {
    if (!mounted) return;
    setState(() {
      if (selecting) {
        _selectingTabs.add(tab);
      } else {
        _selectingTabs.remove(tab);
      }
    });
  }

  Future<void> _createAlbum() async {
    final album = await createAlbumFlow(context, widget.vault);
    if (album != null) await widget.onReload();
  }

  @override
  Widget build(BuildContext context) {
    // Back behaviour (v0.6.6): first clear any multi-selection, then
    // return to the Photos tab, and only then exit the app. Viewer
    // and dialog routes keep their own back handling.
    return PopScope(
      canPop: _selectingTabs.isEmpty && _tab == 0,
      onPopInvokedWithResult: (didPop, result) {
        if (didPop) return;
        if (_selectingTabs.isNotEmpty) {
          _clearSelectionSignal.value++;
        } else if (_tab != 0) {
          setState(() => _tab = 0);
        }
      },
      child: Scaffold(
        appBar: AppBar(
          title: const Row(
            mainAxisSize: MainAxisSize.min,
            children: [_LogoMark(size: 34), SizedBox(width: 11), Text('Aaral')],
          ),
          actions: [
            Padding(
              padding: const EdgeInsets.only(right: 14),
              child: Material(
                color: _kSurface,
                shape: const CircleBorder(
                  side: BorderSide(color: _kBorder, width: 0.8),
                ),
                clipBehavior: Clip.antiAlias,
                child: IconButton(
                  tooltip: 'Lock now',
                  icon: const Icon(Icons.lock_outline_rounded, size: 21),
                  color: _kAccent,
                  onPressed: widget.onLock,
                ),
              ),
            ),
          ],
        ),
        body: IndexedStack(
          index: _tab,
          children: [
            for (final (index, category) in VaultCategory.values.indexed)
              _VaultTab(
                vault: widget.vault,
                category: category,
                items: widget.items
                    .where((i) => i.category == category)
                    .toList(),
                totalCount: widget.items.length,
                albums: widget.albums,
                thumbCache: widget.thumbCache,
                onReload: widget.onReload,
                onImport: () => widget.onImport(),
                clearSelectionSignal: _clearSelectionSignal,
                onSelectingChanged: (selecting) =>
                    _onSelectingChanged(index, selecting),
              ),
            _AlbumsTab(
              vault: widget.vault,
              items: widget.items,
              albums: widget.albums,
              thumbCache: widget.thumbCache,
              onReload: widget.onReload,
              onImport: widget.onImport,
              onCreateAlbum: _createAlbum,
            ),
            _SettingsTab(
              vault: widget.vault,
              settings: widget.settings,
              biometric: widget.biometric,
              onSettingsChanged: widget.onSettingsChanged,
              onReload: widget.onReload,
              onLock: widget.onLock,
            ),
          ],
        ),
        floatingActionButton: switch (_tab) {
          0 || 1 || 2 => FloatingActionButton.extended(
            onPressed: () => widget.onImport(),
            icon: const Icon(Icons.add_rounded),
            label: const Text(
              'Lock',
              style: TextStyle(fontWeight: FontWeight.w700),
            ),
          ),
          3 => FloatingActionButton.extended(
            onPressed: _createAlbum,
            icon: const Icon(Icons.create_new_folder_outlined),
            label: const Text(
              'New album',
              style: TextStyle(fontWeight: FontWeight.w700),
            ),
          ),
          _ => null,
        },
        bottomNavigationBar: NavigationBar(
          selectedIndex: _tab,
          onDestinationSelected: (i) => setState(() => _tab = i),
          destinations: [
            for (final category in VaultCategory.values)
              NavigationDestination(
                icon: Icon(category.icon),
                selectedIcon: Icon(category.selectedIcon),
                label: category.label,
              ),
            const NavigationDestination(
              icon: Icon(Icons.photo_library_outlined),
              selectedIcon: Icon(Icons.photo_library_rounded),
              label: 'Albums',
            ),
            const NavigationDestination(
              icon: Icon(Icons.settings_outlined),
              selectedIcon: Icon(Icons.settings_rounded),
              label: 'Settings',
            ),
          ],
        ),
      ),
    );
  }
}

// ---- Vault tab ---------------------------------------------------------------

class _VaultTab extends StatefulWidget {
  final VaultChannel vault;
  final VaultCategory category;

  /// Only this category's items — photos, videos and documents are
  /// never mixed in one grid.
  final List<VaultItem> items;
  final int totalCount;
  final List<Album> albums;
  final Map<String, Future<Uint8List?>> thumbCache;
  final Future<void> Function() onReload;
  final VoidCallback onImport;

  /// Home back-behaviour plumbing (v0.6.6), forwarded to ItemGrid.
  final ValueNotifier<int>? clearSelectionSignal;
  final ValueChanged<bool>? onSelectingChanged;

  const _VaultTab({
    required this.vault,
    required this.category,
    required this.items,
    required this.totalCount,
    required this.albums,
    required this.thumbCache,
    required this.onReload,
    required this.onImport,
    this.clearSelectionSignal,
    this.onSelectingChanged,
  });

  @override
  State<_VaultTab> createState() => _VaultTabState();
}

class _VaultTabState extends State<_VaultTab> {
  final _search = TextEditingController();
  String _query = '';

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final query = _query.trim().toLowerCase();
    final filtered = query.isEmpty
        ? widget.items
        : widget.items
              .where((i) => i.name.toLowerCase().contains(query))
              .toList();

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 10, 16, 0),
          child: Container(
            padding: const EdgeInsets.all(18),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(20),
              gradient: const LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [Color(0xFF1E2A47), _kSurface],
              ),
              border: Border.all(color: _kBorder, width: 0.7),
            ),
            child: Row(
              children: [
                Container(
                  width: 50,
                  height: 50,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: _kAccent.withValues(alpha: 0.16),
                  ),
                  child: const Icon(
                    Icons.shield_outlined,
                    color: _kAccent,
                    size: 26,
                  ),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        widget.category.label,
                        style: const TextStyle(
                          fontSize: 17,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                      const SizedBox(height: 3),
                      Text(
                        '${bnNum(widget.items.length)} '
                        '${widget.category.label.toLowerCase()} • '
                        '${bnNum(widget.totalCount)} files in vault • '
                        'all encrypted',
                        style: const TextStyle(color: _kMuted, fontSize: 13.5),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 4),
          child: TextField(
            controller: _search,
            onChanged: (v) => setState(() => _query = v),
            decoration: InputDecoration(
              hintText: 'Search ${widget.category.label.toLowerCase()}...',
              prefixIcon: const Icon(Icons.search_rounded),
              suffixIcon: _query.isEmpty
                  ? null
                  : IconButton(
                      icon: const Icon(Icons.clear_rounded),
                      onPressed: () {
                        _search.clear();
                        setState(() => _query = '');
                      },
                    ),
            ),
          ),
        ),
        Expanded(
          child: widget.items.isEmpty
              ? _EmptyState(
                  icon: widget.category.icon,
                  title: 'No ${widget.category.label.toLowerCase()} yet',
                  message: switch (widget.category) {
                    VaultCategory.photos =>
                      'Locked photos live here, encrypted and out of '
                          'your gallery.',
                    VaultCategory.videos =>
                      'Locked videos live here. You can watch them '
                          'inside the vault.',
                    VaultCategory.documents =>
                      'Locked PDFs and other files live here, '
                          'encrypted on this phone only.',
                  },
                  actionLabel: 'Lock a file',
                  onAction: widget.onImport,
                )
              : filtered.isEmpty
              ? _EmptyState(
                  icon: Icons.search_off_rounded,
                  title: 'Nothing found',
                  message:
                      'No ${widget.category.label.toLowerCase()} with '
                      'this name.',
                )
              : ItemGrid(
                  vault: widget.vault,
                  items: filtered,
                  albums: widget.albums,
                  thumbCache: widget.thumbCache,
                  onChanged: widget.onReload,
                  clearSelectionSignal: widget.clearSelectionSignal,
                  onSelectingChanged: widget.onSelectingChanged,
                ),
        ),
      ],
    );
  }
}

class _EmptyState extends StatelessWidget {
  final IconData icon;
  final String title;
  final String message;
  final String? actionLabel;
  final VoidCallback? onAction;

  const _EmptyState({
    required this.icon,
    required this.title,
    required this.message,
    this.actionLabel,
    this.onAction,
  });

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(36),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 92,
              height: 92,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: _kSurface,
                border: Border.all(color: _kBorder, width: 0.8),
              ),
              child: Icon(icon, size: 42, color: _kAccent),
            ),
            const SizedBox(height: 20),
            Text(
              title,
              style: const TextStyle(fontSize: 19, fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 8),
            Text(
              message,
              textAlign: TextAlign.center,
              style: const TextStyle(
                color: _kMuted,
                fontSize: 14.5,
                height: 1.5,
              ),
            ),
            if (actionLabel != null && onAction != null) ...[
              const SizedBox(height: 22),
              FilledButton.icon(
                onPressed: onAction,
                icon: const Icon(Icons.add_rounded),
                label: Text(actionLabel!),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

// ---- Albums tab ----------------------------------------------------------------

const _albumGradients = <List<Color>>[
  [Color(0xFF3A2C14), Color(0xFF1D2740)],
  [Color(0xFF14302B), Color(0xFF1D2740)],
  [Color(0xFF2C1E3F), Color(0xFF1D2740)],
  [Color(0xFF3F1E2A), Color(0xFF1D2740)],
  [Color(0xFF1E3350), Color(0xFF1D2740)],
  [Color(0xFF33301A), Color(0xFF1D2740)],
];

class _AlbumsTab extends StatelessWidget {
  final VaultChannel vault;
  final List<VaultItem> items;
  final List<Album> albums;
  final Map<String, Future<Uint8List?>> thumbCache;
  final Future<void> Function() onReload;
  final ImportCallback onImport;
  final VoidCallback onCreateAlbum;

  const _AlbumsTab({
    required this.vault,
    required this.items,
    required this.albums,
    required this.thumbCache,
    required this.onReload,
    required this.onImport,
    required this.onCreateAlbum,
  });

  Future<void> _albumMenu(BuildContext context, Album album) async {
    final action = await showModalBottomSheet<String>(
      context: context,
      builder: (context) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.only(bottom: 12),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              ListTile(
                title: Text(
                  album.name,
                  style: const TextStyle(fontWeight: FontWeight.w700),
                ),
                subtitle: Text('${bnNum(album.count)} files'),
              ),
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.lock_open_rounded),
                title: const Text('Unlock all back to gallery'),
                onTap: () => Navigator.pop(context, 'unlockAll'),
              ),
              ListTile(
                leading: const Icon(Icons.drive_file_rename_outline),
                title: const Text('Rename'),
                onTap: () => Navigator.pop(context, 'rename'),
              ),
              ListTile(
                leading: const Icon(Icons.delete_outline, color: _kDanger),
                title: const Text(
                  'Delete album',
                  style: TextStyle(color: _kDanger),
                ),
                onTap: () => Navigator.pop(context, 'delete'),
              ),
            ],
          ),
        ),
      ),
    );
    if (action == null || !context.mounted) return;
    if (action == 'unlockAll') {
      final albumItems = items.where((i) => i.albumId == album.id).toList();
      if (albumItems.isEmpty) {
        showSnack(context, 'This album is empty');
      } else {
        await unlockItemsFlow(context, vault, albumItems, thumbCache, onReload);
      }
    } else if (action == 'rename') {
      await renameAlbumFlow(context, vault, album, onReload);
    } else if (action == 'delete') {
      await deleteAlbumFlow(context, vault, album, onReload);
    }
  }

  @override
  Widget build(BuildContext context) {
    if (albums.isEmpty) {
      return _EmptyState(
        icon: Icons.photo_library_outlined,
        title: 'No albums yet',
        message:
            'Create albums to organize your files — family, '
            'documents, work files.',
        actionLabel: 'Create an album',
        onAction: onCreateAlbum,
      );
    }
    return GridView.builder(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 96),
      gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
        crossAxisCount: 2,
        crossAxisSpacing: 14,
        mainAxisSpacing: 14,
        childAspectRatio: 0.92,
      ),
      itemCount: albums.length,
      itemBuilder: (context, i) {
        final album = albums[i];
        final gradient =
            _albumGradients[album.id.hashCode.abs() % _albumGradients.length];
        return Material(
          color: Colors.transparent,
          child: InkWell(
            borderRadius: BorderRadius.circular(20),
            onTap: () async {
              await Navigator.push<void>(
                context,
                MaterialPageRoute(
                  builder: (_) => AlbumDetailScreen(
                    vault: vault,
                    album: album,
                    albums: albums,
                    thumbCache: thumbCache,
                    onChanged: onReload,
                    onImport: onImport,
                  ),
                ),
              );
              await onReload();
            },
            onLongPress: () => _albumMenu(context, album),
            child: Ink(
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(20),
                gradient: LinearGradient(
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                  colors: gradient,
                ),
                border: Border.all(color: _kBorder, width: 0.7),
              ),
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Container(
                          width: 52,
                          height: 52,
                          decoration: BoxDecoration(
                            borderRadius: BorderRadius.circular(16),
                            color: _kAccent.withValues(alpha: 0.16),
                          ),
                          child: const Icon(
                            Icons.folder_rounded,
                            color: _kAccent,
                            size: 28,
                          ),
                        ),
                        const Spacer(),
                        IconButton(
                          icon: const Icon(
                            Icons.more_vert_rounded,
                            color: _kMuted,
                          ),
                          tooltip: 'Album options',
                          onPressed: () => _albumMenu(context, album),
                        ),
                      ],
                    ),
                    const Spacer(),
                    Text(
                      album.name,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 16.5,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const SizedBox(height: 5),
                    Text(
                      '${bnNum(album.count)} files',
                      style: const TextStyle(color: _kMuted, fontSize: 13.5),
                    ),
                  ],
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}

// ---- Settings tab ---------------------------------------------------------------

/// Live Telegram connection check shown inside the Telegram backup
/// section (only when api_id/api_hash are saved). Settings opening
/// asks TDLib for the real auth stage, so the user can see whether
/// they are actually logged in, waiting for a code, or stuck —
/// instead of guessing from a bare "Connect Telegram" tile. When
/// the live state differs from the saved settings (login finished
/// elsewhere, session revoked, account name learned), settings are
/// reloaded once so the account tile above catches up.
class _TelegramStatusRow extends StatefulWidget {
  final VaultChannel vault;
  final bool configured;
  final bool connected;
  final String? accountName;
  final VoidCallback onContinueLogin;
  final Future<void> Function() onSettingsChanged;
  const _TelegramStatusRow({
    super.key,
    required this.vault,
    required this.configured,
    required this.connected,
    required this.accountName,
    required this.onContinueLogin,
    required this.onSettingsChanged,
  });

  @override
  State<_TelegramStatusRow> createState() => _TelegramStatusRowState();
}

class _TelegramStatusRowState extends State<_TelegramStatusRow> {
  String? _stage; // null = still checking
  String? _error;
  String? _name;
  String? _codeType;
  String? _codePhone;

  @override
  void initState() {
    super.initState();
    _check();
  }

  int _checkRun = 0;

  /// Polls the (now non-blocking) native status until the auth
  /// stage settles. Bounded: after ~24 s it stops and shows a
  /// plain error with Retry + Continue login, instead of
  /// "Checking..." forever (v0.6.3).
  Future<void> _check() async {
    final run = ++_checkRun;
    setState(() {
      _stage = null;
      _error = null;
    });
    Map<String, dynamic> r = const {'status': 'starting', 'stage': 'starting'};
    final deadline = DateTime.now().add(const Duration(seconds: 24));
    while (true) {
      r = await widget.vault.telegramStatus();
      if (!mounted || run != _checkRun) return;
      final st =
          (r['stage'] as String?) ??
          (r['status'] == 'ok' ? 'ready' : r['status'] as String?);
      final settled = st != null && st != 'starting' && st != 'closed';
      if (settled || DateTime.now().isAfter(deadline)) {
        if (!settled) {
          r = const {
            'status': 'error',
            'stage': 'timeout',
            'error':
                'Telegram did not respond in time. Check your '
                'internet connection, then tap Retry or Continue '
                'login.',
          };
        }
        break;
      }
      await Future<void>.delayed(const Duration(seconds: 2));
      if (!mounted || run != _checkRun) return;
    }
    if (!mounted || run != _checkRun) return;
    final stage =
        (r['stage'] as String?) ??
        (r['status'] == 'ok' ? 'ready' : r['status'] as String?);
    setState(() {
      _stage = stage;
      _error = r['error'] as String?;
      _name = r['accountName'] as String?;
      _codeType = r['codeType'] as String?;
      _codePhone = r['codePhone'] as String?;
    });
    // Reload settings once if reality moved on (connected flag or
    // account identity), so the tile shows the true account. The
    // parent keys this row by those values, so after the reload it
    // re-checks once and then matches — no loop.
    final liveConnected = r['connected'] as bool?;
    final liveConfigured = r['configured'] as bool?;
    if ((liveConnected != null && liveConnected != widget.connected) ||
        (liveConfigured != null && liveConfigured != widget.configured) ||
        (_name != null && _name != widget.accountName)) {
      await widget.onSettingsChanged();
    }
  }

  @override
  Widget build(BuildContext context) {
    final stage = _stage;
    final needsLogin = telegramStageNeedsLogin(stage);
    final isError = stage == 'error' || stage == 'timeout';
    final ready = stage == 'ready';
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 4, 16, 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.only(top: 2),
                child: stage == null
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Icon(
                        ready
                            ? Icons.check_circle_rounded
                            : Icons.info_outline_rounded,
                        size: 18,
                        color: ready ? _kAccent : _kDanger,
                      ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  telegramStageMessage(
                    stage,
                    error: _error,
                    name: _name,
                    codeType: _codeType,
                    codePhone: _codePhone,
                  ),
                  style: const TextStyle(color: _kMuted, height: 1.35),
                ),
              ),
            ],
          ),
          // Continue login is always reachable once the check
          // settles or fails — it never waits for the check.
          if (needsLogin || isError)
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                if (isError)
                  TextButton(onPressed: _check, child: const Text('Retry')),
                TextButton(
                  onPressed: widget.onContinueLogin,
                  child: const Text('Continue login'),
                ),
              ],
            ),
        ],
      ),
    );
  }
}

class _SettingsTab extends StatelessWidget {
  final VaultChannel vault;
  final VaultSettings settings;
  final BiometricStatus biometric;
  final Future<void> Function() onSettingsChanged;
  final Future<void> Function() onReload;
  final VoidCallback onLock;

  const _SettingsTab({
    required this.vault,
    required this.settings,
    required this.biometric,
    required this.onSettingsChanged,
    required this.onReload,
    required this.onLock,
  });

  static const _autoLockOptions = <(int, String)>[
    (0, 'Immediately'),
    (30, '30 seconds'),
    (60, '1 minute'),
    (300, '5 minutes'),
  ];

  Future<void> _setAutoLock(BuildContext context, int sec) async {
    try {
      final ok = await vault.setAutoLock(sec);
      if (!context.mounted) return;
      if (ok) {
        await onSettingsChanged();
        if (context.mounted) showSnack(context, 'Auto-lock time updated');
      } else {
        showSnack(context, 'Could not change it, try again');
      }
    } catch (_) {
      if (context.mounted) showSnack(context, 'Could not change it, try again');
    }
  }

  Future<void> _toggleBiometric(BuildContext context, bool enable) async {
    try {
      if (enable) {
        final status = await vault.enableBiometric();
        if (!context.mounted) return;
        switch (status) {
          case 'ok':
            showSnack(context, 'Fingerprint unlock is on');
          case 'cancelled':
            break;
          case 'unavailable':
            showSnack(
              context,
              'Fingerprint is not available on this phone right now',
            );
          default:
            showSnack(context, 'Could not turn it on, try again');
        }
      } else {
        final ok = await vault.disableBiometric();
        if (!context.mounted) return;
        showSnack(
          context,
          ok ? 'Fingerprint unlock is off' : 'Could not turn it off, try again',
        );
      }
    } catch (_) {
      if (context.mounted) showSnack(context, 'Something went wrong');
    }
    await onSettingsChanged();
  }

  /// "Block screenshots" switch (v0.6.2, real vault only — the tile
  /// is hidden in the decoy). Turning it OFF needs the warning
  /// dialog first; Cancel leaves it ON. Applies immediately.
  Future<void> _toggleBlockScreenshots(BuildContext context, bool block) async {
    if (!block) {
      final yes = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(
            Icons.screenshot_monitor_outlined,
            color: _kDanger,
            size: 34,
          ),
          title: const Text('Allow screenshots?'),
          content: const Text(screenshotOffWarningText),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Allow screenshots'),
            ),
          ],
        ),
      );
      if (yes != true || !context.mounted) return;
    }
    await vault.setBlockScreenshots(block);
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      block
          ? 'Screenshots are blocked again.'
          : 'Screenshots are now allowed in the vault. PIN and '
                'recovery key screens stay blocked.',
      duration: const Duration(seconds: 6),
    );
  }

  Future<void> _toggleAutoDelete(BuildContext context, bool enable) async {
    if (!enable) {
      await vault.setAutoDeleteOriginals(false);
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(
          context,
          'Auto-delete is off — Android will ask before originals '
          'are deleted.',
          duration: const Duration(seconds: 6),
        );
      }
      return;
    }
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.folder_open_outlined, color: _kAccent, size: 34),
        title: const Text('Auto-delete originals (no popup)'),
        content: const Text(
          'With this on, locking removes the originals from your '
          'gallery automatically — no "Allow delete?" popup every '
          'time. Originals are only deleted after the encrypted copy '
          'in the vault is verified.\n\n'
          'Android requires the powerful "All files access" '
          'permission for this. On the next screen, allow Aaral to '
          'manage all files. Aaral only uses it to delete originals '
          'you lock. A gentler option is Folder access below, which '
          'needs no such permission. You can turn this off here at '
          'any time.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Continue'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final result = await vault.setAutoDeleteOriginals(true);
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      result.allFilesAccess
          ? 'Auto-delete is on — locking will remove originals '
                'without the popup.'
          : 'All files access was not granted, so Android will '
                'still ask before deleting originals.',
      duration: const Duration(seconds: 6),
    );
  }

  Future<void> _addFolderFlow(BuildContext context) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.folder_open_outlined, color: _kAccent, size: 34),
        title: const Text('Folder access (no popup)'),
        content: const Text(
          'Grant Aaral access to a folder once — for example DCIM, '
          'Pictures or Movies — and locking files from that folder '
          'will remove the originals automatically, with no '
          '"Allow delete?" popup and no All files access.\n\n'
          'Originals are only deleted after the encrypted copy in '
          'the vault is verified. You can remove a folder here at '
          'any time.\n\n'
          'Note: Android does not allow granting the Download '
          'folder this way, so files locked from Download will '
          'still ask for permission.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Choose folder'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final result = await vault.pickFolderAccess();
    await onSettingsChanged();
    if (!context.mounted) return;
    switch (result.status) {
      case 'ok':
        showSnack(
          context,
          'Folder access granted for ${result.label ?? 'the folder'} — '
          'locking from there needs no popup now.',
          duration: const Duration(seconds: 6),
        );
      case 'cancelled':
        break;
      default:
        showSnack(context, 'Could not grant folder access, try again.');
    }
  }

  Future<void> _removeFolderFlow(
    BuildContext context,
    String uri,
    String label,
  ) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Remove access to $label?'),
        content: const Text(
          'Locking files from this folder will ask for permission '
          'again. Files already in the vault are not affected.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Remove'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    await vault.removeFolderAccess(uri);
    await onSettingsChanged();
    if (context.mounted) showSnack(context, 'Folder access removed.');
  }

  String _driveStatusMessage(String status) => switch (status) {
    'notConfigured' =>
      'Google Drive is not set up yet. Follow the setup guide, '
          'then enter the OAuth Client ID here.',
    'cancelled' => 'Cancelled.',
    'needsSignIn' => 'Google sign-in is needed again. Tap Connect.',
    'busy' => 'Another Drive operation is already running.',
    'noRecovery' =>
      'Set up your recovery key first — the Drive backup can '
          'only be opened with it.',
    'noBackup' => 'No Aaral backup was found in this Drive account.',
    'locked' => 'Unlock the vault first.',
    'wrongPhrase' =>
      'That recovery key does not open this backup. Nothing changed.',
    'samePin' =>
      'That PIN is already used by another vault on this phone. '
          'Restore again with a different PIN.',
    'corrupt' =>
      'The Drive backup is not a valid Aaral backup, or it is '
          'damaged. Nothing changed.',
    _ => 'Something went wrong with Google Drive. Try again.',
  };

  Future<bool> _driveConnectFlow(BuildContext context) async {
    String? clientId;
    if (!settings.driveConfigured) {
      final controller = TextEditingController();
      final entered = await showDialog<String>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(Icons.cloud_outlined, color: _kAccent, size: 34),
          title: const Text('Connect Google Drive'),
          content: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'Drive sync keeps an encrypted backup in your own '
                'Google Drive. It can only be opened with your '
                '24-word recovery key — Google cannot read it.\n\n'
                'First, complete the one-time Google Cloud setup '
                '(see the setup guide), then paste the OAuth '
                'Client ID here.',
              ),
              const SizedBox(height: 14),
              TextField(
                controller: controller,
                autocorrect: false,
                enableSuggestions: false,
                decoration: const InputDecoration(
                  labelText: 'OAuth Client ID',
                  hintText: '1234567890-abc....apps.googleusercontent.com',
                  border: OutlineInputBorder(),
                ),
              ),
            ],
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, controller.text.trim()),
              child: const Text('Continue'),
            ),
          ],
        ),
      );
      if (entered == null || entered.isEmpty || !context.mounted) {
        return false;
      }
      clientId = entered;
    }
    showSnack(context, 'Opening Google sign-in...');
    final connect = await vault.driveConnect(clientId: clientId);
    await onSettingsChanged();
    if (!context.mounted) return connect.status == 'ok';
    showSnack(
      context,
      connect.status == 'ok'
          ? (connect.email == null
                ? 'Google Drive connected. Your encrypted backup '
                      'will sync automatically after you lock, '
                      'unlock or delete files.'
                : 'Google Drive connected as ${connect.email}. '
                      'Your encrypted backup will sync '
                      'automatically after you lock, unlock or '
                      'delete files.')
          : _driveStatusMessage(connect.status),
      duration: const Duration(seconds: 7),
    );
    return connect.status == 'ok';
  }

  /// Details for the connected Drive tile (v0.6.6): which account,
  /// when it last backed up, and how automatic backup behaves.
  Future<void> _driveAccountDetailsFlow(BuildContext context) async {
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.cloud_done_outlined, color: _kAccent, size: 34),
        title: const Text('Google Drive connected'),
        content: Text(
          'Account: ${settings.driveEmail ?? 'not known yet'}\n'
          '${settings.driveLastBackupMs > 0 ? 'Last backup: ${formatDateTime(settings.driveLastBackupMs)}' : 'No backup uploaded yet.'}\n\n'
          'The encrypted backup syncs automatically after you '
          'lock, unlock or delete files. Only your 24-word '
          'recovery key can open it — Google cannot read it.',
        ),
        actions: [
          FilledButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('OK'),
          ),
        ],
      ),
    );
  }

  Future<void> _driveBackupFlow(BuildContext context) async {
    if (!settings.hasRecovery) {
      showSnack(
        context,
        _driveStatusMessage('noRecovery'),
        duration: const Duration(seconds: 6),
      );
      return;
    }
    final status = await showProgressWhile(
      context,
      'Backing up to Google Drive...',
      () => vault.driveBackupNow(),
    );
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      status == 'ok'
          ? 'Encrypted backup saved to your Google Drive.'
          : _driveStatusMessage(status),
      duration: const Duration(seconds: 6),
    );
  }

  /// Restore entry point (v0.6.6): always reachable from the Drive
  /// backup section, connected or not — like Telegram restore. When
  /// Drive is not connected, tapping explains the steps, runs the
  /// connect/sign-in flow, then continues to the recovery key.
  Future<void> _driveRestoreFlow(BuildContext context) async {
    if (!settings.driveConnected) {
      final go = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          icon: const Icon(
            Icons.cloud_download_outlined,
            color: _kAccent,
            size: 34,
          ),
          title: const Text('Restore from Drive'),
          content: const Text(
            '1. Connect Google Drive: tap Continue below and sign '
            'in to the Google account that holds your backup.\n'
            '2. Enter your 24-word recovery key, then set a PIN '
            'for this phone.\n'
            '3. Aaral downloads the backup from your Drive and '
            'restores it.\n\n'
            'Warning: restoring replaces the current vault — its '
            'PIN and every file locked in it — with the files from '
            'the backup. This cannot be undone. If the backup or '
            'the recovery key is wrong, nothing changes.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Connect Drive'),
            ),
          ],
        ),
      );
      if (go != true || !context.mounted) return;
      final connected = await _driveConnectFlow(context);
      if (!connected || !context.mounted) return;
    }
    if (!context.mounted) return;
    final phrase = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => const PhraseEntryScreen(
          title: 'Restore from Drive',
          subtitle:
              'Enter the 24-word recovery key for this backup. '
              'Without it the backup cannot be opened.',
        ),
      ),
    );
    if (phrase == null || !context.mounted) return;
    String? newPin;
    final pinDone = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => _TwoStepPinScreen(
          title: 'Set a PIN for this vault',
          subtitle: 'This PIN will open the restored vault on this phone.',
          onDone: (pin) async {
            newPin = pin;
            return null;
          },
        ),
      ),
    );
    if (pinDone != true || newPin == null || !context.mounted) return;
    final confirm = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(
          Icons.warning_amber_rounded,
          color: _kDanger,
          size: 34,
        ),
        title: const Text('Replace this vault?'),
        content: const Text(
          'Restoring from Drive replaces the current vault — its '
          'PIN and every file locked in it — with the backup. '
          'This cannot be undone.\n\n'
          'If the backup or recovery key is wrong, nothing changes.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Restore'),
          ),
        ],
      ),
    );
    if (confirm != true || !context.mounted) return;
    final status = await showProgressWhile(
      context,
      'Downloading backup from Google Drive...',
      () => vault.driveRestore(phrase, newPin!),
    );
    if (!context.mounted) return;
    if (status == 'ok') {
      await onReload();
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(
          context,
          'Backup restored from Drive. This is now your vault.',
        );
      }
    } else {
      showSnack(
        context,
        _driveStatusMessage(status),
        duration: const Duration(seconds: 6),
      );
    }
  }

  Future<void> _driveDeleteFlow(BuildContext context) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.cloud_off_outlined, color: _kDanger, size: 34),
        title: const Text('Delete cloud backup?'),
        content: const Text(
          'The encrypted backup in your Google Drive will be '
          'permanently deleted. Files in the vault on this phone '
          'are not affected, and a new backup will be created the '
          'next time the vault changes (unless you disconnect).',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final status = await showProgressWhile(
      context,
      'Deleting Drive backup...',
      () => vault.driveDeleteBackup(),
    );
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      status == 'ok' ? 'Cloud backup deleted.' : _driveStatusMessage(status),
      duration: const Duration(seconds: 6),
    );
  }

  Future<void> _driveDisconnectFlow(BuildContext context) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Disconnect Google Drive?'),
        content: const Text(
          'Automatic backup will stop. The encrypted backup '
          'already in your Drive stays there until you delete it '
          'with "Delete cloud backup" or from Google Drive.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Disconnect'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final status = await showProgressWhile(
      context,
      'Disconnecting Google Drive...',
      () => vault.driveDisconnect(),
    );
    await onSettingsChanged();
    if (context.mounted) {
      showSnack(
        context,
        status == 'ok'
            ? 'Google Drive disconnected.'
            : _driveStatusMessage(status),
      );
    }
  }

  // ---- Telegram backup flows (optional, beside Drive) --------------------
  // Login: the user's own api_id/api_hash from my.telegram.org, then
  // phone number, code, and 2FA password if the account has one.
  // Honest warning shown before connecting: the backup is encrypted
  // and Telegram cannot read it, but losing the Telegram account
  // loses this copy.

  String _telegramStatusMessage(Map<String, dynamic> r) {
    final status = r['status'] as String? ?? 'error';
    final error = r['error'] as String?;
    return switch (status) {
      'badCredentials' =>
        'That api_id/api_hash does not look right. Check them at '
            'my.telegram.org and try again.',
      'notConfigured' =>
        'Telegram is not set up yet. Enter your api_id and api_hash '
            'from my.telegram.org first.',
      'notConnected' =>
        'Telegram is not connected. Connect it in Settings first.',
      'noRecovery' =>
        'Set up your recovery key first — the Telegram backup can '
            'only be opened with it.',
      'noBackup' => 'No Aaral backup was found in your Telegram account.',
      'locked' => 'Unlock the vault first, then try again.',
      'wrongPhrase' =>
        'That recovery key does not open this backup. Nothing changed.',
      'corrupt' =>
        'The Telegram backup is damaged or not an Aaral backup. '
            'Nothing changed.',
      'samePin' => 'Choose a PIN different from the decoy PIN.',
      _ => error ?? 'Something went wrong with Telegram. Try again.',
    };
  }

  Future<String?> _telegramTextDialog(
    BuildContext context, {
    required String title,
    required String body,
    required String label,
    String hint = '',
    bool obscure = false,
    TextInputType keyboard = TextInputType.text,
    String initial = '',
    bool sensitive = false,
  }) {
    final controller = TextEditingController(text: initial);
    return showDialog<String>(
      context: context,
      // api_id/api_hash entry is screenshot-blocked even when the
      // Settings screenshot switch is off (v0.6.6).
      builder: (context) => sensitive
          ? SensitiveScreenGuard(
              child: _telegramInputDialog(
                context,
                controller,
                title,
                body,
                label,
                hint,
                obscure,
                keyboard,
              ),
            )
          : _telegramInputDialog(
              context,
              controller,
              title,
              body,
              label,
              hint,
              obscure,
              keyboard,
            ),
    );
  }

  Widget _telegramInputDialog(
    BuildContext context,
    TextEditingController controller,
    String title,
    String body,
    String label,
    String hint,
    bool obscure,
    TextInputType keyboard,
  ) {
    return AlertDialog(
      title: Text(title),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(body),
          const SizedBox(height: 16),
          TextField(
            controller: controller,
            obscureText: obscure,
            keyboardType: keyboard,
            autocorrect: false,
            decoration: InputDecoration(
              labelText: label,
              hintText: hint,
              border: const OutlineInputBorder(),
            ),
          ),
        ],
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, controller.text.trim()),
          child: const Text('Continue'),
        ),
      ],
    );
  }

  /// Returns true when Telegram is connected at the end (so the
  /// restore flow can continue straight to the recovery key).
  Future<bool> _telegramConnectFlow(BuildContext context) async {
    // Opens immediately (v0.6.3): no status check is awaited
    // first, so Continue login can never sit silently behind a
    // stuck "Checking..." — the saved settings say whether
    // api_id/api_hash exist, and the native connect re-checks.
    Map<String, dynamic> r;
    if (!settings.telegramConfigured) {
      final apiId = await _telegramTextDialog(
        context,
        title: 'Connect Telegram',
        body:
            'Telegram backup keeps the same encrypted backup in a '
            'private channel in your own Telegram account. Telegram '
            'cannot read it — only your recovery key can open it. '
            'But if you lose the Telegram account, this backup is '
            'lost with it.\n\n'
            'First, enter your own api_id and api_hash from '
            'my.telegram.org (API development tools). They stay on '
            'this phone, encrypted.',
        label: 'api_id',
        hint: 'e.g. 12345678',
        keyboard: TextInputType.number,
        sensitive: true,
      );
      if (apiId == null || apiId.isEmpty || !context.mounted) return false;
      final apiHash = await _telegramTextDialog(
        context,
        title: 'Connect Telegram',
        body: 'Now paste the api_hash from my.telegram.org.',
        label: 'api_hash',
        obscure: true,
        sensitive: true,
      );
      if (apiHash == null || apiHash.isEmpty || !context.mounted) return false;
      r = await showProgressWhile(
        context,
        'Connecting to Telegram...',
        () => vault.telegramConnect(apiId: apiId, apiHash: apiHash),
      );
      if (!context.mounted) return false;
    } else {
      r = await showProgressWhile(
        context,
        'Connecting to Telegram...',
        () => vault.telegramConnect(),
      );
      if (!context.mounted) return false;
      if (r['status'] == 'notConfigured') {
        // Settings said configured but the native side has no
        // credentials: say so and offer entry instead of a
        // dead end.
        showSnack(
          context,
          'No saved api_id/api_hash was found. Enter them again.',
          duration: const Duration(seconds: 6),
        );
        await onSettingsChanged();
        return false;
      }
    }
    // Walk the login stages until ready or cancelled.
    var lastPhone = '';
    while (true) {
      final status = r['status'] as String? ?? 'error';
      if (status == 'ok') {
        await onSettingsChanged();
        if (context.mounted) {
          final details = telegramAccountDetails(
            username: r['accountUsername'] as String?,
            phone: r['accountPhone'] as String?,
          );
          final name = (r['accountName'] as String?)?.trim();
          final who = (name == null || name.isEmpty)
              ? 'Telegram connected.'
              : 'Connected as $name'
                    '${details == null ? '' : ' ($details)'}.';
          showSnack(
            context,
            '$who Your encrypted backup will sync to your '
            'private Aaral Backup channel.',
            duration: const Duration(seconds: 7),
          );
        }
        return true;
      }
      if (status == 'waitPhone') {
        final phone = await _telegramTextDialog(
          context,
          title: 'Telegram login',
          body:
              'Enter your Telegram phone number in international '
              'format. Telegram will send a login code.',
          label: 'Phone number',
          hint: '+8801XXXXXXXXX',
          keyboard: TextInputType.phone,
          initial: lastPhone,
        );
        if (phone == null || phone.isEmpty || !context.mounted) {
          await onSettingsChanged();
          return false;
        }
        lastPhone = phone;
        r = await showProgressWhile(
          context,
          'Talking to Telegram...',
          () => vault.telegramSubmitPhone(phone),
        );
      } else if (status == 'waitCode') {
        // v0.6.4: says where the code went, Resend with
        // countdown, wrong-number start over, inline errors.
        lastPhone = (r['codePhone'] as String?) ?? lastPhone;
        final next = await showTelegramCodeDialog(context, vault, r);
        if (next == null || !context.mounted) {
          await onSettingsChanged();
          return false;
        }
        r = next;
        continue;
      } else if (status == 'waitPassword') {
        final next = await showTelegramPasswordDialog(context, vault, r);
        if (next == null || !context.mounted) {
          await onSettingsChanged();
          return false;
        }
        r = next;
        continue;
      } else {
        await onSettingsChanged();
        if (context.mounted) {
          showSnack(
            context,
            _telegramStatusMessage(r),
            duration: const Duration(seconds: 6),
          );
        }
        return false;
      }
      if (!context.mounted) return false;
      // A stage that did not move means the input was rejected;
      // the native side carries the reason in 'error'.
      final error = r['error'] as String?;
      if (error != null && error.isNotEmpty) {
        showSnack(context, error, duration: const Duration(seconds: 6));
      }
    }
  }

  /// Details for the connected Telegram tile (v0.6.6): which
  /// account, when it last backed up, and where the backup lives.
  Future<void> _telegramAccountDetailsFlow(BuildContext context) async {
    final details = telegramAccountDetails(
      username: settings.telegramAccountUsername,
      phone: settings.telegramAccountPhone,
    );
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.send_rounded, color: _kAccent, size: 34),
        title: const Text('Telegram connected'),
        content: Text(
          'Account: ${settings.telegramAccountName ?? 'Telegram account'}'
          '${details == null ? '' : ' ($details)'}\n'
          '${settings.telegramLastBackupMs > 0 ? 'Last backup: ${formatDateTime(settings.telegramLastBackupMs)}' : 'No backup uploaded yet.'}\n\n'
          'The encrypted backup syncs automatically to your '
          'private Aaral Backup channel after you lock, unlock '
          'or delete files. Only your 24-word recovery key can '
          'open it — Telegram cannot read it.',
        ),
        actions: [
          FilledButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('OK'),
          ),
        ],
      ),
    );
  }

  Future<void> _telegramBackupFlow(BuildContext context) async {
    if (!settings.hasRecovery) {
      showSnack(
        context,
        _telegramStatusMessage(const {'status': 'noRecovery'}),
        duration: const Duration(seconds: 6),
      );
      return;
    }
    final r = await showProgressWhile(
      context,
      'Backing up to Telegram...',
      () => vault.telegramBackupNow(),
    );
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      r['status'] == 'ok'
          ? 'Encrypted backup saved to your Telegram channel.'
          : _telegramStatusMessage(r),
      duration: const Duration(seconds: 6),
    );
  }

  /// Restore entry point (v0.6.2): always reachable from the
  /// Telegram backup section, connected or not. Shows the steps
  /// first; when Telegram is not connected yet, confirming goes
  /// through the connect/login flow and then continues to the
  /// recovery key. Restore logic itself is unchanged (latest
  /// complete set, recovery key required, atomic replace).
  Future<void> _telegramRestoreFlow(BuildContext context) async {
    // Steps dialog opens immediately from the saved settings
    // (v0.6.3); the native restore still refuses plainly if
    // Telegram is not actually connected.
    final connected = settings.telegramConnected;
    final go = await showTelegramRestoreStepsDialog(
      context,
      connected: connected,
      replacesExisting: true,
    );
    if (!go || !context.mounted) return;
    if (!connected) {
      final ok = await _telegramConnectFlow(context);
      if (!ok || !context.mounted) return;
    }
    final phrase = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => const PhraseEntryScreen(
          title: 'Restore from Telegram',
          subtitle:
              'Enter the 24-word recovery key for this backup. '
              'Without it the backup cannot be opened.',
        ),
      ),
    );
    if (phrase == null || !context.mounted) return;
    String? newPin;
    final pinDone = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => _TwoStepPinScreen(
          title: 'Set a PIN for this vault',
          subtitle: 'This PIN will open the restored vault on this phone.',
          onDone: (pin) async {
            newPin = pin;
            return null;
          },
        ),
      ),
    );
    if (pinDone != true || newPin == null || !context.mounted) return;
    final confirm = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(
          Icons.warning_amber_rounded,
          color: _kDanger,
          size: 34,
        ),
        title: const Text('Replace this vault?'),
        content: const Text(
          'Restoring from Telegram replaces the current vault — its '
          'PIN and every file locked in it — with the backup. '
          'This cannot be undone.\n\n'
          'If the backup or recovery key is wrong, nothing changes.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Restore'),
          ),
        ],
      ),
    );
    if (confirm != true || !context.mounted) return;
    final r = await showProgressWhile(
      context,
      'Downloading backup from Telegram...',
      () => vault.telegramRestore(phrase, newPin!),
    );
    if (!context.mounted) return;
    if (r['status'] == 'ok') {
      await onReload();
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(
          context,
          'Backup restored from Telegram. This is now your vault.',
        );
      }
    } else {
      showSnack(
        context,
        _telegramStatusMessage(r),
        duration: const Duration(seconds: 6),
      );
    }
  }

  Future<void> _telegramDeleteFlow(BuildContext context) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.cloud_off_outlined, color: _kDanger, size: 34),
        title: const Text('Delete cloud backup?'),
        content: const Text(
          'The encrypted backup in your private Aaral Backup '
          'Telegram channel will be permanently deleted. Files in '
          'the vault on this phone are not affected, and a new '
          'backup will be created the next time the vault changes '
          '(unless you disconnect).',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final r = await showProgressWhile(
      context,
      'Deleting Telegram backup...',
      () => vault.telegramDeleteBackup(),
    );
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      r['status'] == 'ok'
          ? 'Telegram backup deleted.'
          : _telegramStatusMessage(r),
      duration: const Duration(seconds: 6),
    );
  }

  Future<void> _telegramDisconnectFlow(BuildContext context) async {
    final wasConnected = settings.telegramConnected;
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(
          wasConnected ? 'Disconnect Telegram?' : 'Remove api_id/api_hash?',
        ),
        content: Text(
          wasConnected
              ? 'Aaral will log out of Telegram and automatic '
                    'backup will stop. The encrypted backup already '
                    'in your Aaral Backup channel stays there until '
                    'you delete it with "Delete cloud backup" or '
                    'from Telegram itself.'
              : 'Telegram login was not finished, so nothing is '
                    'connected. Removing the saved api_id/api_hash '
                    'lets you start again from the beginning.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(wasConnected ? 'Disconnect' : 'Remove'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final r = await showProgressWhile(
      context,
      wasConnected ? 'Disconnecting Telegram...' : 'Removing...',
      () => vault.telegramDisconnect(),
    );
    await onSettingsChanged();
    if (context.mounted) {
      showSnack(
        context,
        r['status'] == 'ok'
            ? (wasConnected
                  ? 'Telegram disconnected.'
                  : 'Telegram api_id/api_hash removed.')
            : _telegramStatusMessage(r),
        duration: const Duration(seconds: 6),
      );
    }
  }

  Future<void> _recoveryKeyFlow(BuildContext context) async {
    if (settings.hasRecovery) {
      final pin = await Navigator.push<String>(
        context,
        MaterialPageRoute(
          builder: (_) => const _SinglePinScreen(
            title: 'Verify your PIN',
            subtitle:
                'Replacing the recovery key: the new 24 words will '
                'open this vault from now on. Backups made before '
                'the change still open with the OLD 24 words — keep '
                'them until a fresh backup is made. If Drive or '
                'Telegram backup is connected, a fresh backup with '
                'the new key is scheduled automatically. Enter your '
                'PIN to continue.',
          ),
        ),
      );
      if (pin == null || !context.mounted) return;
      final ok = await vault.verifyRealPin(pin);
      if (!context.mounted) return;
      if (!ok) {
        showSnack(context, 'Wrong PIN — recovery key was not replaced.');
        return;
      }
    }
    if (!context.mounted) return;
    final done = await Navigator.push<bool>(
      context,
      MaterialPageRoute(builder: (_) => RecoverySetupScreen(vault: vault)),
    );
    if (done == true) {
      await onSettingsChanged();
      if (context.mounted) {
        // The native side schedules a fresh Drive/Telegram backup
        // (new recovery slot) whenever one is connected; older
        // backups still need the old words (v0.6.6).
        final cloud = settings.driveConnected || settings.telegramConnected;
        showSnack(
          context,
          cloud
              ? 'Recovery key is set up. Keep the new words safe. '
                    'A fresh cloud backup with the new key is '
                    'scheduled; older backups still open with the '
                    'old words.'
              : 'Recovery key is set up. Keep the words safe. '
                    'Older backups still open with the old words.',
          duration: const Duration(seconds: 8),
        );
      }
    }
  }

  Future<void> _exportBackupFlow(BuildContext context) async {
    if (!settings.hasRecovery) {
      showSnack(
        context,
        'Set up your recovery key first — a backup can only be '
        'opened with it.',
        duration: const Duration(seconds: 6),
      );
      return;
    }
    try {
      final status = await vault.exportBackup();
      if (!context.mounted) return;
      switch (status) {
        case 'ok':
          showSnack(
            context,
            'Encrypted backup saved. Keep it with your recovery key.',
            duration: const Duration(seconds: 6),
          );
        case 'cancelled':
          break;
        case 'noRecovery':
          showSnack(context, 'Set up your recovery key first.');
        default:
          showSnack(context, 'Could not save the backup, try again.');
      }
    } catch (_) {
      if (context.mounted) {
        showSnack(context, 'Could not save the backup, try again.');
      }
    }
  }

  Future<void> _importBackupFlow(BuildContext context) async {
    final ok = await restoreBackupFlow(context, vault, replacesExisting: true);
    if (ok) {
      await onReload();
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(context, 'Backup restored. This is now your vault.');
      }
    }
  }

  Future<void> _decoyFlow(BuildContext context) async {
    if (settings.decoyConfigured) {
      final confirm = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: const Text('Remove decoy vault?'),
          content: const Text(
            'The decoy vault and everything locked inside it will be '
            'permanently deleted. Your real vault is not affected.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Remove'),
            ),
          ],
        ),
      );
      if (confirm != true || !context.mounted) return;
      final pin = await Navigator.push<String>(
        context,
        MaterialPageRoute(
          builder: (_) => const _SinglePinScreen(
            title: 'Enter your real PIN',
            subtitle: 'Confirm it is you before removing the decoy vault.',
          ),
        ),
      );
      if (pin == null || !context.mounted) return;
      final status = await vault.removeDecoy(pin);
      if (!context.mounted) return;
      if (status == 'ok') {
        await onSettingsChanged();
        if (context.mounted) showSnack(context, 'Decoy vault removed.');
      } else {
        showSnack(context, 'Wrong PIN — decoy vault was not removed.');
      }
      return;
    }
    final done = await Navigator.push<bool>(
      context,
      MaterialPageRoute(builder: (_) => DecoySetupScreen(vault: vault)),
    );
    if (done == true) {
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(
          context,
          'Decoy vault is on. Lock the app and try the decoy PIN.',
          duration: const Duration(seconds: 6),
        );
      }
    }
  }

  // ---- app disguise + intruder selfie (real vault only) -------------------
  Future<void> _disguiseFlow(BuildContext context) async {
    final current = settings.disguise;
    final picked = await showDialog<String>(
      context: context,
      builder: (context) => SimpleDialog(
        title: const Text('App disguise'),
        children: [
          const Padding(
            padding: EdgeInsets.fromLTRB(24, 0, 24, 8),
            child: Text(
              'Choose how Aaral appears on your home screen and in '
              'the app drawer. The app itself does not change.',
              style: TextStyle(color: _kMuted, fontSize: 13.5, height: 1.45),
            ),
          ),
          for (final (id, label) in disguiseOptions)
            SimpleDialogOption(
              onPressed: () => Navigator.pop(context, id),
              child: Row(
                children: [
                  Icon(
                    id == current
                        ? Icons.radio_button_checked_rounded
                        : Icons.radio_button_off_rounded,
                    color: id == current ? _kAccent : _kMuted,
                    size: 22,
                  ),
                  const SizedBox(width: 12),
                  Text(
                    label,
                    style: const TextStyle(
                      fontSize: 15.5,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  if (id == current) ...[
                    const SizedBox(width: 8),
                    const Text(
                      '(current)',
                      style: TextStyle(color: _kMuted, fontSize: 13),
                    ),
                  ],
                ],
              ),
            ),
        ],
      ),
    );
    if (picked == null || picked == current || !context.mounted) return;
    final label = disguiseLabel(picked);
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(
          Icons.theater_comedy_outlined,
          color: _kAccent,
          size: 34,
        ),
        title: Text('Show as $label?'),
        content: Text(
          'Aaral will appear on your home screen and in the app '
          'drawer as "$label" with a plain $label icon.\n\n'
          'Your existing home-screen shortcut may disappear — you '
          'can add the new "$label" icon again from the app '
          'drawer. Remember the new name so you can find the app.\n\n'
          'To change it back, open the app, unlock the real vault, '
          'and go to Settings → App disguise.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Change'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    try {
      final (status, now) = await vault.setDisguise(picked);
      await onSettingsChanged();
      if (!context.mounted) return;
      showSnack(
        context,
        status == 'ok'
            ? 'Done — Aaral now appears as "${disguiseLabel(now)}". '
                  'If the home-screen icon vanished, add it again '
                  'from the app drawer.'
            : 'Could not change the disguise, try again',
        duration: const Duration(seconds: 7),
      );
    } catch (_) {
      if (context.mounted) {
        showSnack(context, 'Could not change the disguise, try again');
      }
    }
  }

  Future<void> _toggleIntruder(BuildContext context, bool enable) async {
    if (!enable) {
      await vault.setIntruderSelfie(false);
      await onSettingsChanged();
      if (context.mounted) {
        showSnack(
          context,
          'Intruder selfie is off. Photos already saved stay in '
          'Intruder attempts until you delete them.',
          duration: const Duration(seconds: 6),
        );
      }
      return;
    }
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(
          Icons.photo_camera_outlined,
          color: _kAccent,
          size: 34,
        ),
        title: const Text('Intruder selfie'),
        content: const Text(
          'From the 3rd wrong PIN in a row, Aaral will take a photo '
          'with the front camera on every further wrong PIN, so you '
          'can see who tried to open your vault.\n\n'
          'Photos are encrypted on this phone and can only be seen '
          'inside the real vault, under Settings → Intruder '
          'attempts. They are never sent anywhere.\n\n'
          'Honest limit: Android may show its camera indicator (a '
          'green dot) while a photo is taken, so this is discreet, '
          'not completely secret. In the dark the photo may also be '
          'too dark to recognise anyone.\n\n'
          'Android will now ask for camera permission.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Continue'),
          ),
        ],
      ),
    );
    if (yes != true || !context.mounted) return;
    final result = await vault.setIntruderSelfie(true);
    await onSettingsChanged();
    if (!context.mounted) return;
    showSnack(
      context,
      result.enabled
          ? 'Intruder selfie is on — it starts at the 3rd wrong PIN '
                'in a row.'
          : 'Camera permission was not granted, so intruder selfie '
                'stays off.',
      duration: const Duration(seconds: 6),
    );
  }

  Future<void> _userGuideFlow(BuildContext context) async {
    await Navigator.push<void>(
      context,
      MaterialPageRoute(
        builder: (_) => UserGuideScreen(
          initialLanguage: settings.guideLanguage,
          onLanguageChanged: (language) async {
            await vault.setGuideLanguage(language);
            await onSettingsChanged();
          },
        ),
      ),
    );
  }

  Future<void> _intruderAttemptsFlow(BuildContext context) async {
    await Navigator.push<bool>(
      context,
      MaterialPageRoute(builder: (_) => IntruderAttemptsScreen(vault: vault)),
    );
    await onSettingsChanged();
  }

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 32),
      children: [
        _SettingsSection(
          title: 'Security',
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
              child: Row(
                children: [
                  const Icon(Icons.timer_outlined, color: _kAccent, size: 22),
                  const SizedBox(width: 12),
                  const Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Auto-lock',
                          style: TextStyle(
                            fontSize: 15.5,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        SizedBox(height: 2),
                        Text(
                          'How soon the vault locks after you leave the app',
                          style: TextStyle(color: _kMuted, fontSize: 13),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
              child: Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final (sec, label) in _autoLockOptions)
                    ChoiceChip(
                      label: Text(label),
                      selected: settings.autoLockSec == sec,
                      onSelected: (_) => _setAutoLock(context, sec),
                    ),
                ],
              ),
            ),
            const Divider(height: 1, indent: 16, endIndent: 16),
            ListTile(
              leading: const Icon(Icons.pin_outlined),
              title: const Text('Change PIN'),
              subtitle: const Text('Verify your old PIN, then set a new one'),
              trailing: const Icon(Icons.chevron_right, color: _kMuted),
              onTap: () async {
                final changed = await Navigator.push<bool>(
                  context,
                  MaterialPageRoute(
                    builder: (_) => ChangePinScreen(vault: vault),
                  ),
                );
                if (changed == true && context.mounted) {
                  showSnack(context, 'PIN changed');
                }
              },
            ),
            if (biometric.available && !settings.decoy) ...[
              const Divider(height: 1, indent: 16, endIndent: 16),
              SwitchListTile(
                secondary: const Icon(Icons.fingerprint_rounded),
                title: const Text('Fingerprint unlock'),
                subtitle: Text(
                  biometric.enabled
                      ? 'On — unlock with your fingerprint instead of the PIN'
                      : 'Off — turn on to unlock without the PIN',
                ),
                value: biometric.enabled,
                onChanged: (v) => _toggleBiometric(context, v),
              ),
            ],
            if (!settings.decoy) ...[
              const Divider(height: 1, indent: 16, endIndent: 16),
              SwitchListTile(
                secondary: const Icon(Icons.screenshot_monitor_outlined),
                title: const Text('Block screenshots'),
                subtitle: Text(
                  settings.blockScreenshots
                      ? 'On — screenshots, screen recording and the '
                            'Recent Apps preview are blocked'
                      : 'Off — screenshots are allowed in the vault. '
                            'PIN and recovery key screens always stay '
                            'blocked.',
                ),
                value: settings.blockScreenshots,
                onChanged: (v) => _toggleBlockScreenshots(context, v),
              ),
            ],
            if (settings.autoDeleteSupported) ...[
              const Divider(height: 1, indent: 16, endIndent: 16),
              SwitchListTile(
                secondary: const Icon(Icons.auto_delete_outlined),
                title: const Text('Auto-delete originals (no popup)'),
                subtitle: Text(
                  settings.autoDeleteOriginals && settings.allFilesAccess
                      ? 'On — locking removes gallery originals '
                            'automatically, no popup'
                      : settings.autoDeleteOriginals
                      ? 'Waiting for All files access — tap to allow it '
                            'in Android Settings'
                      : 'Off — Android asks "Allow delete?" every time '
                            'you lock files',
                ),
                value: settings.autoDeleteOriginals && settings.allFilesAccess,
                onChanged: (v) => _toggleAutoDelete(context, v),
              ),
            ],
            const Divider(height: 1, indent: 16, endIndent: 16),
            ListTile(
              leading: const Icon(Icons.folder_open_outlined),
              title: const Text('Folder access (no popup)'),
              subtitle: Text(
                settings.folderAccess.isEmpty
                    ? 'Grant DCIM, Pictures or Movies once — locking '
                          'from there then needs no "Allow delete?" '
                          'popup. Download cannot be granted this way.'
                    : 'Granted: '
                          '${settings.folderAccess.map((f) => f.$2).join(', ')}. '
                          'Locking from these folders needs no popup.',
              ),
              trailing: const Icon(Icons.add_rounded, color: _kMuted),
              onTap: () => _addFolderFlow(context),
            ),
            for (final (uri, label) in settings.folderAccess)
              ListTile(
                leading: const Icon(Icons.folder_rounded, color: _kAccent),
                title: Text(label),
                subtitle: const Text('Tap to remove this access'),
                trailing: const Icon(Icons.close_rounded, color: _kMuted),
                onTap: () => _removeFolderFlow(context, uri, label),
              ),
            const Divider(height: 1, indent: 16, endIndent: 16),
            ListTile(
              leading: const Icon(Icons.lock_outline_rounded),
              title: const Text('Lock now'),
              trailing: const Icon(Icons.chevron_right, color: _kMuted),
              onTap: onLock,
            ),
          ],
        ),
        if (!settings.decoy) ...[
          const SizedBox(height: 18),
          _SettingsSection(
            title: 'Recovery & backup',
            children: [
              ListTile(
                leading: Icon(
                  settings.hasRecovery
                      ? Icons.key_rounded
                      : Icons.key_off_outlined,
                  color: settings.hasRecovery ? _kAccent : _kDanger,
                ),
                title: const Text('Recovery key'),
                subtitle: Text(
                  settings.hasRecovery
                      ? 'Set up — your 24 words can open the vault and '
                            'restore backups. Tap to replace it.'
                      : 'Not set up — if you forget your PIN, your files '
                            'are lost forever.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _recoveryKeyFlow(context),
              ),
              const Divider(height: 1, indent: 16, endIndent: 16),
              ListTile(
                leading: const Icon(Icons.backup_outlined),
                title: const Text('Export encrypted backup'),
                subtitle: const Text(
                  'Save a .aaralbak file. It can only be opened with '
                  'your recovery key.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _exportBackupFlow(context),
              ),
              const Divider(height: 1, indent: 16, endIndent: 16),
              ListTile(
                leading: const Icon(Icons.restore_outlined),
                title: const Text('Restore from backup'),
                subtitle: const Text(
                  'Replace this vault with an encrypted backup file.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _importBackupFlow(context),
              ),
            ],
          ),
          const SizedBox(height: 18),
          _SettingsSection(
            title: 'Google Drive backup',
            children: [
              ListTile(
                leading: Icon(
                  settings.driveConnected
                      ? Icons.cloud_done_outlined
                      : Icons.cloud_outlined,
                  color: settings.driveConnected ? _kAccent : null,
                ),
                title: Text(
                  driveAccountHeadline(
                    connected: settings.driveConnected,
                    email: settings.driveEmail,
                  ),
                ),
                subtitle: Text(
                  settings.driveConnected
                      ? (settings.driveEmail == null
                                ? 'Tap here to show which Google '
                                      'account is connected. '
                                : '') +
                            (settings.driveLastBackupMs > 0
                                ? 'Encrypted backup syncs '
                                      'automatically. Last backup: '
                                      '${formatDate(settings.driveLastBackupMs)}.'
                                : 'Encrypted backup will sync '
                                      'automatically after you lock, '
                                      'unlock or delete files.')
                      : 'Tap to connect Google Drive. Keep an '
                            'encrypted backup in your own Drive. '
                            'Only your recovery key can open it — '
                            'Google cannot read it.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                // Connected but email not learned yet (connected
                // before v0.6.1): tapping re-checks the account.
                // Connected with a known email: tapping shows the
                // account details — never a silent dead tile
                // (v0.6.6).
                onTap: settings.driveConnected && settings.driveEmail != null
                    ? () => _driveAccountDetailsFlow(context)
                    : () => _driveConnectFlow(context),
              ),
              if (settings.driveConnected) ...[
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.cloud_upload_outlined),
                  title: const Text('Back up now'),
                  subtitle: const Text(
                    'Upload the encrypted backup to Drive right away',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _driveBackupFlow(context),
                ),
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.cloud_off_outlined),
                  title: const Text('Delete cloud backup'),
                  subtitle: const Text(
                    'Permanently delete the backup from your Drive',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _driveDeleteFlow(context),
                ),
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.link_off_rounded),
                  title: const Text('Disconnect'),
                  subtitle: const Text('Stop automatic Drive backup'),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _driveDisconnectFlow(context),
                ),
              ],
              // Restore is always visible here (v0.6.6) — connected
              // or not, like Telegram restore. When Drive is not
              // connected, tapping explains the steps and goes
              // through connect/sign-in first.
              const Divider(height: 1, indent: 16, endIndent: 16),
              ListTile(
                leading: const Icon(
                  Icons.cloud_download_outlined,
                  color: _kAccent,
                ),
                title: const Text(
                  'Restore from Drive',
                  style: TextStyle(fontWeight: FontWeight.w700),
                ),
                subtitle: Text(
                  settings.driveConnected
                      ? 'Replace this vault with the Drive backup '
                            '(recovery key required)'
                      : 'Connect Google Drive to restore your '
                            'backup — tap to connect first, then '
                            'enter your recovery key',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _driveRestoreFlow(context),
              ),
            ],
          ),
          const SizedBox(height: 18),
          _SettingsSection(
            title: 'Telegram backup',
            children: [
              ListTile(
                leading: settings.telegramConnected
                    ? TelegramAccountAvatar(
                        photoPath: settings.telegramAccountPhotoPath,
                        name: settings.telegramAccountName,
                        username: settings.telegramAccountUsername,
                      )
                    : Icon(
                        settings.telegramConfigured
                            ? Icons.send_rounded
                            : Icons.send_outlined,
                        color: settings.telegramConfigured ? _kDanger : null,
                      ),
                title: Text(
                  telegramAccountHeadline(
                    configured: settings.telegramConfigured,
                    connected: settings.telegramConnected,
                    name: settings.telegramAccountName,
                  ),
                ),
                subtitle: Text(
                  settings.telegramConnected
                      ? [
                          telegramAccountDetails(
                            username: settings.telegramAccountUsername,
                            phone: settings.telegramAccountPhone,
                          ),
                          settings.telegramLastBackupMs > 0
                              ? 'Encrypted backup syncs '
                                    'automatically to your '
                                    'private Aaral Backup '
                                    'channel. Last backup: '
                                    '${formatDate(settings.telegramLastBackupMs)}.'
                              : 'Encrypted backup will sync '
                                    'automatically to your '
                                    'private Aaral Backup '
                                    'channel after you lock, '
                                    'unlock or delete files.',
                        ].whereType<String>().join('\n')
                      : settings.telegramConfigured
                      ? 'Your api_id/api_hash are saved, but '
                            'Telegram login is not finished yet — '
                            'no account is connected. Tap Continue '
                            'login below to finish.'
                      : 'Tap to connect Telegram. Keep an '
                            'encrypted backup in your own Telegram '
                            'account instead of, or as well as, '
                            'Google Drive. Telegram cannot read '
                            'it — only your recovery key can open '
                            'it. But if you lose the Telegram '
                            'account, this backup is lost with it.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                // Connected: tapping shows the account details —
                // never a silent dead tile (v0.6.6).
                onTap: settings.telegramConnected
                    ? () => _telegramAccountDetailsFlow(context)
                    : () => _telegramConnectFlow(context),
              ),
              if (settings.telegramConfigured)
                _TelegramStatusRow(
                  // Re-check when the saved state changes (login
                  // finished, account learned, disconnected).
                  key: ValueKey(
                    'tg-${settings.telegramConfigured}-'
                    '${settings.telegramConnected}-'
                    '${settings.telegramAccountName}',
                  ),
                  vault: vault,
                  configured: settings.telegramConfigured,
                  connected: settings.telegramConnected,
                  accountName: settings.telegramAccountName,
                  onContinueLogin: () => _telegramConnectFlow(context),
                  onSettingsChanged: onSettingsChanged,
                ),
              // Restore is always visible here (v0.6.2) — connected
              // or not — so it can actually be found. When Telegram
              // is not connected, tapping explains the steps and
              // goes through the connect/login flow first.
              const Divider(height: 1, indent: 16, endIndent: 16),
              ListTile(
                leading: const Icon(
                  Icons.cloud_download_outlined,
                  color: _kAccent,
                ),
                title: const Text(
                  'Restore from Telegram',
                  style: TextStyle(fontWeight: FontWeight.w700),
                ),
                subtitle: Text(
                  settings.telegramConnected
                      ? 'Replace this vault with your Telegram '
                            'backup (recovery key required) — tap '
                            'for the steps'
                      : 'Connect Telegram to restore your backup — '
                            'tap to connect first, then enter your '
                            'recovery key',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _telegramRestoreFlow(context),
              ),
              if (settings.telegramConfigured &&
                  !settings.telegramConnected) ...[
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.login_rounded, color: _kAccent),
                  title: const Text('Continue login'),
                  subtitle: const Text(
                    'Finish logging in with your phone number, '
                    'the code Telegram sends, and your 2FA '
                    'password if you have one',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _telegramConnectFlow(context),
                ),
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.link_off_rounded),
                  title: const Text('Remove api_id/api_hash'),
                  subtitle: const Text(
                    'Forget the saved credentials and start over',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _telegramDisconnectFlow(context),
                ),
              ],
              if (settings.telegramConnected) ...[
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.cloud_upload_outlined),
                  title: const Text('Back up now'),
                  subtitle: const Text(
                    'Upload the encrypted backup to Telegram right away',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _telegramBackupFlow(context),
                ),
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.cloud_off_outlined),
                  title: const Text('Delete cloud backup'),
                  subtitle: const Text(
                    'Permanently delete the backup from your '
                    'Aaral Backup channel',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _telegramDeleteFlow(context),
                ),
                const Divider(height: 1, indent: 16, endIndent: 16),
                ListTile(
                  leading: const Icon(Icons.link_off_rounded),
                  title: const Text('Disconnect'),
                  subtitle: const Text(
                    'Log out of Telegram and stop automatic backup',
                  ),
                  trailing: const Icon(Icons.chevron_right, color: _kMuted),
                  onTap: () => _telegramDisconnectFlow(context),
                ),
              ],
            ],
          ),
          const SizedBox(height: 18),
          _SettingsSection(
            title: 'Decoy vault',
            children: [
              ListTile(
                leading: const Icon(Icons.visibility_off_outlined),
                title: Text(
                  settings.decoyConfigured
                      ? 'Decoy vault is on'
                      : 'Set up decoy vault',
                ),
                subtitle: Text(
                  settings.decoyConfigured
                      ? 'A second PIN opens a separate, empty-looking '
                            'vault. Tap to remove it.'
                      : 'A second PIN opens a separate vault with its '
                            'own files — for when someone makes you unlock '
                            'the app.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _decoyFlow(context),
              ),
            ],
          ),
          const SizedBox(height: 18),
          _SettingsSection(
            title: 'Disguise & intruder selfie',
            children: [
              ListTile(
                leading: const Icon(Icons.theater_comedy_outlined),
                title: const Text('App disguise'),
                subtitle: Text(
                  settings.disguise == 'aaral'
                      ? 'Shown as Aaral. Tap to make it look like '
                            'Calculator, Notes or Weather instead.'
                      : 'Shown as ${disguiseLabel(settings.disguise)} '
                            'on the home screen. Tap to change it back.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _disguiseFlow(context),
              ),
              const Divider(height: 1, indent: 16, endIndent: 16),
              SwitchListTile(
                secondary: const Icon(Icons.photo_camera_outlined),
                title: const Text('Intruder selfie'),
                subtitle: Text(
                  settings.intruderEnabled && settings.cameraPermission
                      ? 'On — from the 3rd wrong PIN in a row, the '
                            'front camera takes a photo. Android may '
                            'show a camera indicator (green dot).'
                      : settings.intruderEnabled
                      ? 'Waiting for camera permission — tap to allow '
                            'it, or it stays off.'
                      : 'Off — turn on to photograph whoever keeps '
                            'entering the wrong PIN.',
                ),
                value: settings.intruderEnabled && settings.cameraPermission,
                onChanged: (v) => _toggleIntruder(context, v),
              ),
              const Divider(height: 1, indent: 16, endIndent: 16),
              ListTile(
                leading: Icon(
                  Icons.no_photography_outlined,
                  color: settings.intruderNewCount > 0 ? _kDanger : null,
                ),
                title: const Text('Intruder attempts'),
                subtitle: Text(
                  settings.intruderCount == 0
                      ? 'No intruder photos saved yet'
                      : '${settings.intruderCount} '
                            '${settings.intruderCount == 1 ? 'photo' : 'photos'} '
                            'saved'
                            '${settings.intruderNewCount > 0 ? ' — ${settings.intruderNewCount} new' : ''}. '
                            'Tap to view.',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _intruderAttemptsFlow(context),
              ),
            ],
          ),
        ],
        const SizedBox(height: 18),
        _SettingsSection(
          title: 'Security notes',
          children: [
            Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  _NoteRow(
                    icon: Icons.key_outlined,
                    text: settings.decoy
                        ? 'If you forget your PIN the vault cannot be '
                              'opened and files cannot be recovered.'
                        : settings.hasRecovery
                        ? 'Your recovery key can open the vault and '
                              'restore backups. Anyone who has the 24 '
                              'words has your files — keep them offline '
                              'and safe. If you lose both the PIN and '
                              'the words, recovery is impossible.'
                        : 'No recovery key yet — if you forget your PIN '
                              'the vault cannot be opened and files '
                              'cannot be recovered. Set one up above.',
                  ),
                  SizedBox(height: 12),
                  _NoteRow(
                    icon: Icons.wifi_off_rounded,
                    text: settings.decoy
                        ? 'All encryption happens on this device. '
                              'Your files are encrypted before they '
                              'are stored in the vault.'
                        : 'Offline core, optional Drive sync: the '
                              'vault works fully without a network and '
                              'all encryption happens on this device. '
                              'Only if you connect Google Drive does '
                              'anything leave the phone — the encrypted '
                              'backup, to your own Drive, readable only '
                              'with your recovery key. No ads, no '
                              'analytics, no trackers.',
                  ),
                  SizedBox(height: 12),
                  _NoteRow(
                    icon: Icons.fingerprint_rounded,
                    text:
                        'If your fingerprints change (added/removed), fingerprint unlock '
                        'turns off for security; '
                        'unlock with your PIN and turn it on again.',
                  ),
                ],
              ),
            ),
          ],
        ),
        const SizedBox(height: 18),
        _SettingsSection(
          title: 'About',
          children: [
            // The guide explains the decoy vault and recovery key,
            // so it is shown only in the real vault — a decoy
            // session must not reveal either feature.
            if (!settings.decoy) ...[
              ListTile(
                leading: const Icon(Icons.menu_book_outlined),
                title: const Text('User Guide'),
                subtitle: const Text(
                  'How to use Aaral, step by step — বাংলা / English',
                ),
                trailing: const Icon(Icons.chevron_right, color: _kMuted),
                onTap: () => _userGuideFlow(context),
              ),
              const Divider(height: 1, indent: 16, endIndent: 16),
            ],
            ListTile(
              leading: const _LogoMark(size: 38),
              title: const Text('Aaral'),
              subtitle: Text(
                '${settings.version.isEmpty ? 'Version —' : 'Version ${bnNum(settings.version)}'}'
                '\nDeveloped by AH Rasel',
              ),
            ),
          ],
        ),
      ],
    );
  }
}

class _SettingsSection extends StatelessWidget {
  final String title;
  final List<Widget> children;
  const _SettingsSection({required this.title, required this.children});

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(4, 0, 4, 10),
          child: Text(
            title,
            style: const TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w700,
              color: _kAccent,
              letterSpacing: 0.4,
            ),
          ),
        ),
        Card(
          clipBehavior: Clip.antiAlias,
          child: Column(children: children),
        ),
      ],
    );
  }
}

class _NoteRow extends StatelessWidget {
  final IconData icon;
  final String text;
  const _NoteRow({required this.icon, required this.text});

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, color: _kAccent, size: 20),
        const SizedBox(width: 12),
        Expanded(
          child: Text(
            text,
            style: const TextStyle(fontSize: 14, height: 1.5, color: _kText),
          ),
        ),
      ],
    );
  }
}

// ---------------------------------------------------------------------------
// Intruder attempts (real vault only): photos taken after repeated
// wrong PINs, decrypted in memory for display, never written to disk.
// ---------------------------------------------------------------------------

class IntruderAttemptsScreen extends StatefulWidget {
  final VaultChannel vault;
  const IntruderAttemptsScreen({super.key, required this.vault});

  @override
  State<IntruderAttemptsScreen> createState() => _IntruderAttemptsScreenState();
}

class _IntruderAttemptsScreenState extends State<IntruderAttemptsScreen> {
  List<IntruderAttempt>? _attempts;
  bool _error = false;
  final Map<String, Future<Uint8List?>> _photoCache = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final attempts = await widget.vault.listIntruderAttempts();
      // Opening this list counts as seeing the new photos.
      await widget.vault.markIntruderSeen();
      if (!mounted) return;
      setState(() {
        _attempts = attempts;
        _error = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _error = true);
    }
  }

  Future<Uint8List?> _photo(String id) =>
      _photoCache.putIfAbsent(id, () => widget.vault.intruderPhoto(id));

  Future<void> _deleteOne(IntruderAttempt attempt) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Delete this photo?'),
        content: Text(
          'The intruder photo from ${formatDateTime(attempt.timestampMs)} '
          'will be permanently deleted.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (yes != true) return;
    final ok = await widget.vault.deleteIntruderAttempt(attempt.id);
    _photoCache.remove(attempt.id);
    await _load();
    if (mounted) {
      showSnack(context, ok ? 'Photo deleted' : 'Could not delete it');
    }
  }

  Future<void> _deleteAll() async {
    final count = _attempts?.length ?? 0;
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Delete all intruder photos?'),
        content: Text(
          'All $count saved ${count == 1 ? 'photo' : 'photos'} will be '
          'permanently deleted. This cannot be undone.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete all'),
          ),
        ],
      ),
    );
    if (yes != true) return;
    final ok = await widget.vault.deleteAllIntruderAttempts();
    _photoCache.clear();
    await _load();
    if (mounted) {
      showSnack(
        context,
        ok ? 'All intruder photos deleted' : 'Could not delete them',
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final attempts = _attempts;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Intruder attempts'),
        actions: [
          if (attempts != null && attempts.isNotEmpty)
            IconButton(
              icon: const Icon(Icons.delete_sweep_outlined),
              tooltip: 'Delete all',
              onPressed: _deleteAll,
            ),
        ],
      ),
      body: _error
          ? _message(
              Icons.error_outline_rounded,
              'Could not load intruder photos',
              'Something went wrong reading the encrypted photos. '
                  'Lock and unlock the vault, then try again.',
            )
          : attempts == null
          ? const Center(child: CircularProgressIndicator())
          : attempts.isEmpty
          ? _message(
              Icons.no_photography_outlined,
              'No intruder photos yet',
              'When intruder selfie is on, a photo is taken from the '
                  '3rd wrong PIN in a row and saved here, encrypted.\n\n'
                  'Android may show its camera indicator (a green dot) '
                  'while a photo is taken, so this is discreet, not '
                  'completely secret.',
            )
          : ListView(
              padding: const EdgeInsets.fromLTRB(16, 14, 16, 32),
              children: [
                const Text(
                  'Taken with the front camera after repeated wrong '
                  'PINs. Photos are stored encrypted on this phone '
                  'and shown only here, inside the real vault.',
                  style: TextStyle(
                    color: _kMuted,
                    fontSize: 13.5,
                    height: 1.45,
                  ),
                ),
                const SizedBox(height: 16),
                for (final attempt in attempts) ...[
                  Card(
                    clipBehavior: Clip.antiAlias,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        FutureBuilder<Uint8List?>(
                          future: _photo(attempt.id),
                          builder: (context, snapshot) {
                            final bytes = snapshot.data;
                            if (snapshot.connectionState !=
                                ConnectionState.done) {
                              return const SizedBox(
                                height: 220,
                                child: Center(
                                  child: CircularProgressIndicator(),
                                ),
                              );
                            }
                            if (bytes == null || bytes.isEmpty) {
                              return const SizedBox(
                                height: 160,
                                child: Center(
                                  child: Text(
                                    'This photo could not be decrypted',
                                    style: TextStyle(color: _kMuted),
                                  ),
                                ),
                              );
                            }
                            return Image.memory(
                              bytes,
                              height: 260,
                              fit: BoxFit.cover,
                              gaplessPlayback: true,
                            );
                          },
                        ),
                        ListTile(
                          leading: const Icon(
                            Icons.photo_camera_outlined,
                            color: _kDanger,
                          ),
                          title: Text(formatDateTime(attempt.timestampMs)),
                          subtitle: const Text('Wrong PIN attempt'),
                          trailing: IconButton(
                            icon: const Icon(Icons.delete_outline_rounded),
                            tooltip: 'Delete this photo',
                            onPressed: () => _deleteOne(attempt),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 14),
                ],
              ],
            ),
    );
  }

  Widget _message(IconData icon, String title, String body) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 52, color: _kMuted),
            const SizedBox(height: 16),
            Text(
              title,
              textAlign: TextAlign.center,
              style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 8),
            Text(
              body,
              textAlign: TextAlign.center,
              style: const TextStyle(color: _kMuted, fontSize: 14, height: 1.5),
            ),
          ],
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Item grid + cards (shared by vault tab and album detail).
// ---------------------------------------------------------------------------

class ItemGrid extends StatefulWidget {
  final VaultChannel vault;
  final List<VaultItem> items;
  final List<Album> albums;
  final Map<String, Future<Uint8List?>> thumbCache;
  final Future<void> Function() onChanged;

  /// Home back behaviour (v0.6.6): when this signal ticks, drop the
  /// multi-selection; [onSelectingChanged] reports whether a
  /// selection exists so Home knows back must clear it first.
  final ValueNotifier<int>? clearSelectionSignal;
  final ValueChanged<bool>? onSelectingChanged;

  const ItemGrid({
    super.key,
    required this.vault,
    required this.items,
    required this.albums,
    required this.thumbCache,
    required this.onChanged,
    this.clearSelectionSignal,
    this.onSelectingChanged,
  });

  @override
  State<ItemGrid> createState() => _ItemGridState();
}

class _ItemGridState extends State<ItemGrid> {
  final Set<String> _selected = {};
  bool _reportedSelecting = false;

  bool get _selecting => _selected.isNotEmpty;

  @override
  void initState() {
    super.initState();
    widget.clearSelectionSignal?.addListener(_clearSelection);
  }

  @override
  void didUpdateWidget(ItemGrid oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.clearSelectionSignal != widget.clearSelectionSignal) {
      oldWidget.clearSelectionSignal?.removeListener(_clearSelection);
      widget.clearSelectionSignal?.addListener(_clearSelection);
    }
  }

  @override
  void dispose() {
    widget.clearSelectionSignal?.removeListener(_clearSelection);
    super.dispose();
  }

  void _clearSelection() {
    if (_selected.isEmpty) return;
    setState(_selected.clear);
    _reportSelecting();
  }

  void _reportSelecting() {
    if (_selecting == _reportedSelecting) return;
    _reportedSelecting = _selecting;
    widget.onSelectingChanged?.call(_selecting);
  }

  Future<void> _open(VaultItem item) async {
    final changed = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => viewerFor(
          vault: widget.vault,
          item: item,
          siblings: widget.items,
          albums: widget.albums,
          onChanged: widget.onChanged,
        ),
      ),
    );
    if (changed == true) await widget.onChanged();
  }

  void _toggle(VaultItem item) {
    setState(() {
      if (!_selected.remove(item.id)) _selected.add(item.id);
    });
    _reportSelecting();
  }

  List<VaultItem> get _selectedItems =>
      widget.items.where((i) => _selected.contains(i.id)).toList();

  Future<void> _unlockSelected() async {
    final items = _selectedItems;
    final ok = await unlockItemsFlow(
      context,
      widget.vault,
      items,
      widget.thumbCache,
      widget.onChanged,
    );
    if (ok && mounted) {
      setState(_selected.clear);
      _reportSelecting();
    }
  }

  Future<void> _deleteSelected() async {
    final items = _selectedItems;
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Delete ${items.length} files?'),
        content: const Text(
          'They will be permanently deleted from the vault. '
          'There is no way to bring them back.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(
              backgroundColor: _kDanger,
              foregroundColor: const Color(0xFF2A0E0C),
            ),
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (yes != true || !mounted) return;
    var deleted = 0;
    for (final item in items) {
      try {
        if (await widget.vault.deleteItem(item.id)) {
          widget.thumbCache.remove(item.id);
          deleted++;
        }
      } catch (_) {}
    }
    if (!mounted) return;
    setState(_selected.clear);
    _reportSelecting();
    await widget.onChanged();
    if (mounted) showSnack(context, '$deleted file(s) deleted');
  }

  @override
  Widget build(BuildContext context) {
    // Drop selections for items that no longer exist (unlocked/deleted).
    _selected.removeWhere((id) => !widget.items.any((i) => i.id == id));
    if (_selecting != _reportedSelecting) {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (mounted) _reportSelecting();
      });
    }
    return Column(
      children: [
        if (_selecting)
          Container(
            margin: const EdgeInsets.fromLTRB(16, 8, 16, 2),
            padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
            decoration: BoxDecoration(
              color: _kSurface2,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: _kBorder, width: 0.7),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    '${_selected.length} selected',
                    style: const TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
                TextButton.icon(
                  onPressed: _unlockSelected,
                  icon: const Icon(Icons.lock_open_rounded, size: 19),
                  label: const Text('Unlock'),
                ),
                IconButton(
                  tooltip: 'Delete selected',
                  icon: const Icon(Icons.delete_outline, color: _kDanger),
                  onPressed: _deleteSelected,
                ),
                IconButton(
                  tooltip: 'Clear selection',
                  icon: const Icon(Icons.close_rounded, color: _kMuted),
                  onPressed: _clearSelection,
                ),
              ],
            ),
          ),
        Expanded(
          child: GridView.builder(
            padding: const EdgeInsets.fromLTRB(16, 10, 16, 96),
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 3,
              crossAxisSpacing: 10,
              mainAxisSpacing: 10,
              childAspectRatio: 0.82,
            ),
            itemCount: widget.items.length,
            itemBuilder: (context, i) {
              final item = widget.items[i];
              final selected = _selected.contains(item.id);
              return _ItemCard(
                vault: widget.vault,
                item: item,
                thumbCache: widget.thumbCache,
                selected: selected,
                onTap: () => _selecting ? _toggle(item) : _open(item),
                onLongPress: () => _toggle(item),
                onMenu: () => itemMenuSheet(
                  context,
                  vault: widget.vault,
                  item: item,
                  albums: widget.albums,
                  thumbCache: widget.thumbCache,
                  onChanged: widget.onChanged,
                  onOpen: () => _open(item),
                ),
              );
            },
          ),
        ),
      ],
    );
  }
}

class _ItemCard extends StatelessWidget {
  final VaultChannel vault;
  final VaultItem item;
  final Map<String, Future<Uint8List?>> thumbCache;
  final bool selected;
  final VoidCallback onTap;
  final VoidCallback onLongPress;
  final VoidCallback onMenu;

  const _ItemCard({
    required this.vault,
    required this.item,
    required this.thumbCache,
    required this.selected,
    required this.onTap,
    required this.onLongPress,
    required this.onMenu,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(18),
        border: Border.all(
          color: selected ? _kAccent : _kBorder,
          width: selected ? 2.2 : 0.7,
        ),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withValues(alpha: 0.3),
            blurRadius: 10,
            offset: const Offset(0, 4),
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(18),
        child: Stack(
          fit: StackFit.expand,
          children: [
            ThumbView(vault: vault, item: item, thumbCache: thumbCache),
            // Bottom gradient + name.
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: Container(
                padding: const EdgeInsets.fromLTRB(9, 22, 9, 8),
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: [
                      Colors.transparent,
                      Colors.black.withValues(alpha: 0.78),
                    ],
                  ),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      item.name,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w600,
                        color: Colors.white,
                      ),
                    ),
                    Text(
                      formatSize(item.size),
                      style: TextStyle(
                        fontSize: 10.5,
                        color: Colors.white.withValues(alpha: 0.75),
                      ),
                    ),
                  ],
                ),
              ),
            ),
            if (!item.isImage)
              Positioned(
                top: 8,
                left: 8,
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 7,
                    vertical: 3,
                  ),
                  decoration: BoxDecoration(
                    color: item.isPdf
                        ? const Color(0xFFB3382E).withValues(alpha: 0.92)
                        : Colors.black.withValues(alpha: 0.55),
                    borderRadius: BorderRadius.circular(8),
                  ),
                  child: Text(
                    item.isPdf
                        ? (item.pageCount > 0
                              ? 'PDF • ${item.pageCount}p'
                              : 'PDF')
                        : (item.extension.isEmpty
                              ? itemTypeLabel(item)
                              : item.extension),
                    style: const TextStyle(
                      fontSize: 10,
                      fontWeight: FontWeight.w800,
                      color: Colors.white,
                      letterSpacing: 0.5,
                    ),
                  ),
                ),
              ),
            if (item.isVideo || item.isAudio)
              Center(
                child: Container(
                  width: 44,
                  height: 44,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: Colors.black.withValues(alpha: 0.5),
                    border: Border.all(color: Colors.white54, width: 1),
                  ),
                  child: Icon(
                    item.isVideo
                        ? Icons.play_arrow_rounded
                        : Icons.music_note_rounded,
                    color: Colors.white,
                    size: 26,
                  ),
                ),
              ),
            if ((item.isVideo || item.isAudio) && item.durationMs > 0)
              Positioned(
                right: 8,
                bottom: 44,
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 6,
                    vertical: 2,
                  ),
                  decoration: BoxDecoration(
                    color: Colors.black.withValues(alpha: 0.65),
                    borderRadius: BorderRadius.circular(7),
                  ),
                  child: Text(
                    formatDuration(item.durationMs),
                    style: const TextStyle(color: Colors.white, fontSize: 11),
                  ),
                ),
              ),
            if (selected) Container(color: _kAccent.withValues(alpha: 0.25)),
            Positioned.fill(
              child: Material(
                color: Colors.transparent,
                child: InkWell(
                  onTap: onTap,
                  onLongPress: onLongPress,
                  splashColor: _kAccent.withValues(alpha: 0.18),
                ),
              ),
            ),
            if (selected)
              const Positioned(
                top: 8,
                left: 8,
                child: CircleAvatar(
                  radius: 13,
                  backgroundColor: _kAccent,
                  child: Icon(Icons.check_rounded, size: 17, color: _kOnAccent),
                ),
              ),
            Positioned(
              top: 2,
              right: 2,
              child: Material(
                color: Colors.black.withValues(alpha: 0.35),
                shape: const CircleBorder(),
                clipBehavior: Clip.antiAlias,
                child: IconButton(
                  icon: const Icon(
                    Icons.more_vert_rounded,
                    size: 19,
                    color: Colors.white,
                  ),
                  tooltip: 'Options',
                  visualDensity: VisualDensity.compact,
                  onPressed: onMenu,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class ThumbView extends StatelessWidget {
  final VaultChannel vault;
  final VaultItem item;
  final Map<String, Future<Uint8List?>> thumbCache;

  const ThumbView({
    super.key,
    required this.vault,
    required this.item,
    required this.thumbCache,
  });

  Widget _placeholder() {
    return Container(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [_kSurface2, _kSurface],
        ),
      ),
      child: Center(child: Icon(itemTypeIcon(item), size: 40, color: _kAccent)),
    );
  }

  @override
  Widget build(BuildContext context) {
    if (!item.hasThumb) return _placeholder();
    final future = thumbCache.putIfAbsent(
      item.id,
      () => vault.thumbnail(item.id),
    );
    return FutureBuilder<Uint8List?>(
      future: future,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return Container(
            color: _kSurface,
            child: const Center(
              child: SizedBox(
                width: 22,
                height: 22,
                child: CircularProgressIndicator(strokeWidth: 2),
              ),
            ),
          );
        }
        final bytes = snapshot.data;
        if (bytes == null || snapshot.hasError) return _placeholder();
        return Image.memory(
          bytes,
          fit: BoxFit.cover,
          gaplessPlayback: true,
          errorBuilder: (context, error, stackTrace) => _placeholder(),
        );
      },
    );
  }
}

// ---- Album detail ---------------------------------------------------------------

class AlbumDetailScreen extends StatefulWidget {
  final VaultChannel vault;
  final Album album;
  final List<Album> albums;
  final Map<String, Future<Uint8List?>> thumbCache;
  final Future<void> Function() onChanged;
  final ImportCallback onImport;

  const AlbumDetailScreen({
    super.key,
    required this.vault,
    required this.album,
    required this.albums,
    required this.thumbCache,
    required this.onChanged,
    required this.onImport,
  });

  @override
  State<AlbumDetailScreen> createState() => _AlbumDetailScreenState();
}

class _AlbumDetailScreenState extends State<AlbumDetailScreen> {
  List<VaultItem>? _items;
  List<Album> _albums = [];
  final _search = TextEditingController();
  String _query = '';

  /// Albums keep photos, videos and documents in separate sections too.
  VaultCategory _category = VaultCategory.photos;
  bool _categoryChosen = false;

  @override
  void initState() {
    super.initState();
    _albums = widget.albums;
    _load();
  }

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final items = await widget.vault.listItems();
      final albums = await widget.vault.listAlbums();
      if (!mounted) return;
      final mine = items.where((i) => i.albumId == widget.album.id).toList();
      setState(() {
        _items = mine;
        _albums = albums;
        if (!_categoryChosen) {
          // Open on the first section that actually has files.
          for (final c in VaultCategory.values) {
            if (mine.any((i) => i.category == c)) {
              _category = c;
              break;
            }
          }
          _categoryChosen = true;
        }
      });
    } catch (_) {
      if (mounted) setState(() => _items = []);
    }
  }

  Future<void> _changed() async {
    await _load();
    await widget.onChanged();
  }

  @override
  Widget build(BuildContext context) {
    final items = _items;
    final query = _query.trim().toLowerCase();
    final inCategory = items?.where((i) => i.category == _category).toList();
    final filtered = inCategory == null
        ? null
        : (query.isEmpty
              ? inCategory
              : inCategory
                    .where((i) => i.name.toLowerCase().contains(query))
                    .toList());
    return Scaffold(
      appBar: AppBar(title: Text(widget.album.name)),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 10, 16, 2),
            child: SegmentedButton<VaultCategory>(
              segments: [
                for (final c in VaultCategory.values)
                  ButtonSegment(
                    value: c,
                    icon: Icon(c.icon, size: 18),
                    label: Text(
                      items == null
                          ? c.label
                          : '${c.label} (${items.where((i) => i.category == c).length})',
                    ),
                  ),
              ],
              selected: {_category},
              onSelectionChanged: (s) => setState(() {
                _category = s.first;
                _categoryChosen = true;
              }),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 4),
            child: TextField(
              controller: _search,
              onChanged: (v) => setState(() => _query = v),
              decoration: InputDecoration(
                hintText:
                    'Search ${_category.label.toLowerCase()} in this album...',
                prefixIcon: const Icon(Icons.search_rounded),
                suffixIcon: _query.isEmpty
                    ? null
                    : IconButton(
                        icon: const Icon(Icons.clear_rounded),
                        onPressed: () {
                          _search.clear();
                          setState(() => _query = '');
                        },
                      ),
              ),
            ),
          ),
          Expanded(
            child: filtered == null
                ? const Center(child: CircularProgressIndicator())
                : filtered.isEmpty
                ? _EmptyState(
                    icon: Icons.folder_open_outlined,
                    title: query.isEmpty
                        ? 'No ${_category.label.toLowerCase()} in this album'
                        : 'Nothing found',
                    message: query.isEmpty
                        ? 'Lock files directly into this album, or move '
                              'files here from the vault. Photos, videos '
                              'and documents stay in their own sections.'
                        : 'No ${_category.label.toLowerCase()} with this '
                              'name in this album.',
                    actionLabel: query.isEmpty ? 'Add to this album' : null,
                    onAction: query.isEmpty
                        ? () async {
                            await widget.onImport(albumId: widget.album.id);
                            await _load();
                          }
                        : null,
                  )
                : ItemGrid(
                    vault: widget.vault,
                    items: filtered,
                    albums: _albums,
                    thumbCache: widget.thumbCache,
                    onChanged: _changed,
                  ),
          ),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () async {
          await widget.onImport(albumId: widget.album.id);
          await _load();
        },
        icon: const Icon(Icons.add_rounded),
        label: const Text('Add', style: TextStyle(fontWeight: FontWeight.w700)),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Shared item / album action flows (dialogs + channel calls + snackbars).
// ---------------------------------------------------------------------------

Future<void> itemMenuSheet(
  BuildContext context, {
  required VaultChannel vault,
  required VaultItem item,
  required List<Album> albums,
  required Map<String, Future<Uint8List?>> thumbCache,
  required Future<void> Function() onChanged,
  required VoidCallback onOpen,
}) async {
  final action = await showModalBottomSheet<String>(
    context: context,
    builder: (context) => SafeArea(
      child: Padding(
        padding: const EdgeInsets.only(bottom: 12),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: Icon(itemTypeIcon(item)),
              title: Text(
                item.name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
              subtitle: Text(
                '${itemTypeLabel(item)} • ${formatSize(item.size)} • '
                '${formatDate(item.addedAt)}',
              ),
            ),
            const Divider(height: 1),
            ListTile(
              leading: const Icon(Icons.open_in_new_rounded),
              title: const Text('Open'),
              onTap: () => Navigator.pop(context, 'open'),
            ),
            ListTile(
              leading: const Icon(Icons.lock_open_rounded),
              title: const Text('Unlock back to original place'),
              subtitle: const Text('Decrypts it and removes it from the vault'),
              onTap: () => Navigator.pop(context, 'unlock'),
            ),
            ListTile(
              leading: const Icon(Icons.drive_file_rename_outline),
              title: const Text('Rename'),
              onTap: () => Navigator.pop(context, 'rename'),
            ),
            ListTile(
              leading: const Icon(Icons.drive_file_move_outline),
              title: const Text('Move to album'),
              onTap: () => Navigator.pop(context, 'move'),
            ),
            ListTile(
              leading: const Icon(Icons.download_outlined),
              title: const Text('Export a copy'),
              onTap: () => Navigator.pop(context, 'export'),
            ),
            ListTile(
              leading: const Icon(Icons.share_outlined),
              title: const Text('Share'),
              onTap: () => Navigator.pop(context, 'share'),
            ),
            ListTile(
              leading: const Icon(Icons.delete_outline, color: _kDanger),
              title: const Text('Delete', style: TextStyle(color: _kDanger)),
              onTap: () => Navigator.pop(context, 'delete'),
            ),
          ],
        ),
      ),
    ),
  );
  if (action == null || !context.mounted) return;
  switch (action) {
    case 'open':
      onOpen();
    case 'unlock':
      await unlockItemsFlow(context, vault, [item], thumbCache, onChanged);
    case 'rename':
      await renameItemFlow(context, vault, item, onChanged);
    case 'move':
      await moveItemFlow(context, vault, item, albums, onChanged);
    case 'export':
      await exportItemFlow(context, vault, item);
    case 'share':
      await shareItemFlow(context, vault, item);
    case 'delete':
      await deleteItemFlow(context, vault, item, thumbCache, onChanged);
  }
}

/// Warning shown before a file leaves the vault as plaintext.
Future<bool> confirmPlaintext(
  BuildContext context, {
  required VaultItem item,
  required String actionLabel,
}) async {
  final yes = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      icon: const Icon(Icons.warning_amber_rounded, color: _kAccent, size: 34),
      title: Text('$actionLabel?'),
      content: Text(
        '“${item.name}” will leave the vault as a plain (unencrypted) file — '
        'anyone with the phone, and any app, will be able to open it. '
        'Continue only if you are sure.',
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, true),
          child: Text(actionLabel),
        ),
      ],
    ),
  );
  return yes == true;
}

/// "Unlock": decrypt back to Pictures/Aaral (media) or Download/Aaral
/// (files), verify the written copy, then remove the vault copy.
Future<bool> unlockItemsFlow(
  BuildContext context,
  VaultChannel vault,
  List<VaultItem> items,
  Map<String, Future<Uint8List?>>? thumbCache,
  Future<void> Function()? onChanged,
) async {
  if (items.isEmpty) return false;
  final single = items.length == 1;
  final yes = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      icon: const Icon(Icons.lock_open_rounded, color: _kAccent, size: 34),
      title: Text(
        single ? 'Unlock back to its place?' : 'Unlock ${items.length} files?',
      ),
      content: Text(
        single
            ? '“${items.first.name}” will be decrypted back to the '
                  'folder it was locked from and removed from the '
                  'vault. If that folder is no longer reachable it '
                  'goes to Pictures/Aaral or Download/Aaral instead.\n\n'
                  'Outside the vault it becomes visible to anyone with '
                  'the phone and to other apps.'
            : 'These ${items.length} files will be decrypted back to '
                  'the folders they were locked from and removed from '
                  'the vault. Any whose original folder is no longer '
                  'reachable go to Pictures/Aaral or Download/Aaral '
                  'instead.\n\n'
                  'Outside the vault they become visible to anyone with '
                  'the phone and to other apps.',
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, true),
          child: const Text('Unlock'),
        ),
      ],
    ),
  );
  if (yes != true || !context.mounted) return false;

  final legacyOk = await vault.requestLegacyWritePermission();
  if (!context.mounted) return false;
  if (!legacyOk) {
    showSnack(
      context,
      'Storage permission is needed to write back to the gallery',
    );
    return false;
  }

  try {
    final result = await runWithLockAnimation<UnlockResult>(
      context: context,
      vault: vault,
      op: 'unlock',
      tiles: [
        for (final item in items)
          LockTile(
            thumb: item.hasThumb
                ? (thumbCache?.putIfAbsent(
                        item.id,
                        () => vault.thumbnail(item.id),
                      ) ??
                      vault.thumbnail(item.id))
                : null,
            icon: item.isVideo
                ? Icons.movie_outlined
                : item.isImage
                ? Icons.photo_outlined
                : Icons.description_outlined,
          ),
      ],
      task: () => vault.unlockItems(items.map((i) => i.id).toList()),
      completion: (r) => r.unlocked > 0
          ? (
              r.failed > 0
                  ? '${r.unlocked} unlocked, ${r.failed} could not be unlocked'
                  : 'Unlocked',
              true,
            )
          : ('Could not unlock', false),
    );
    if (result.unlocked > 0) {
      for (final item in items) {
        thumbCache?.remove(item.id);
      }
      await onChanged?.call();
      if (context.mounted) {
        final where = result.destination != null
            ? ' (${result.destination})'
            : '';
        final fallbackNote = result.fallback > 0
            ? ' ${result.fallback} file(s) could not return to the '
                  'original folder and went to Pictures/Aaral or '
                  'Download/Aaral instead.'
            : '';
        showSnack(
          context,
          (result.unlocked == 1
                  ? 'Unlocked back to its original place$where'
                  : '${result.unlocked} files unlocked back to their '
                        'original places') +
              fallbackNote +
              (result.failed > 0
                  ? ' ${result.failed} file(s) could not be unlocked'
                        '${result.reason != null ? ' because ${result.reason}' : ''}'
                        ' — still safe in the vault.'
                  : ''),
          duration: const Duration(seconds: 8),
        );
      }
    }
    if (result.failed > 0 && result.unlocked == 0 && context.mounted) {
      showSnack(
        context,
        '${result.failed} file(s) could not be unlocked'
        '${result.reason != null ? ' because ${result.reason}' : ''}'
        ' — still safe in the vault',
        duration: const Duration(seconds: 8),
      );
    }
    return result.unlocked > 0;
  } catch (_) {
    if (context.mounted) {
      showSnack(context, 'Unlock failed — files are still safe in the vault');
    }
    return false;
  }
}

Future<void> exportItemFlow(
  BuildContext context,
  VaultChannel vault,
  VaultItem item,
) async {
  if (!await confirmPlaintext(context, item: item, actionLabel: 'Export')) {
    return;
  }
  if (!context.mounted) return;
  try {
    final status = await vault.exportItem(item.id);
    if (!context.mounted) return;
    switch (status) {
      case 'ok':
        showSnack(
          context,
          'Exported — the copy outside the vault is a plain file',
        );
      case 'cancelled':
        break;
      default:
        showSnack(context, 'Export failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Export failed, try again');
  }
}

Future<void> shareItemFlow(
  BuildContext context,
  VaultChannel vault,
  VaultItem item,
) async {
  if (!await confirmPlaintext(context, item: item, actionLabel: 'Share')) {
    return;
  }
  if (!context.mounted) return;
  try {
    final status = await vault.shareItem(item.id);
    if (!context.mounted) return;
    if (status != 'ok') {
      showSnack(context, 'Share failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Share failed, try again');
  }
}

Future<bool> deleteItemFlow(
  BuildContext context,
  VaultChannel vault,
  VaultItem item,
  Map<String, Future<Uint8List?>>? thumbCache,
  Future<void> Function()? onChanged,
) async {
  final yes = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: const Text('Delete this file?'),
      content: Text(
        '“${item.name}” will be permanently deleted from the vault. '
        'There is no way to bring it back.',
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: const Text('Cancel'),
        ),
        FilledButton(
          style: FilledButton.styleFrom(
            backgroundColor: _kDanger,
            foregroundColor: const Color(0xFF2A0E0C),
          ),
          onPressed: () => Navigator.pop(context, true),
          child: const Text('Delete'),
        ),
      ],
    ),
  );
  if (yes != true || !context.mounted) return false;
  try {
    final ok = await vault.deleteItem(item.id);
    if (!context.mounted) return ok;
    if (ok) {
      thumbCache?.remove(item.id);
      await onChanged?.call();
      if (context.mounted) showSnack(context, 'File deleted');
    } else {
      showSnack(context, 'Delete failed, try again');
    }
    return ok;
  } catch (_) {
    if (context.mounted) showSnack(context, 'Delete failed, try again');
    return false;
  }
}

/// Name-entry dialog shared by rename / create-album. Returns trimmed name.
Future<String?> nameDialog(
  BuildContext context, {
  required String title,
  required String initial,
  required String confirmLabel,
  String? hint,
}) {
  final controller = TextEditingController(text: initial);
  return showDialog<String>(
    context: context,
    builder: (context) {
      String value = initial;
      return StatefulBuilder(
        builder: (context, setState) => AlertDialog(
          title: Text(title),
          content: TextField(
            controller: controller,
            autofocus: true,
            textInputAction: TextInputAction.done,
            onChanged: (v) => setState(() => value = v),
            onSubmitted: (v) {
              if (v.trim().isNotEmpty) Navigator.pop(context, v.trim());
            },
            decoration: InputDecoration(hintText: hint ?? 'Enter a name'),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: value.trim().isEmpty
                  ? null
                  : () => Navigator.pop(context, value.trim()),
              child: Text(confirmLabel),
            ),
          ],
        ),
      );
    },
  );
}

Future<void> renameItemFlow(
  BuildContext context,
  VaultChannel vault,
  VaultItem item,
  Future<void> Function() onChanged,
) async {
  final name = await nameDialog(
    context,
    title: 'Rename',
    initial: item.name,
    confirmLabel: 'Save',
  );
  if (name == null || name == item.name || !context.mounted) return;
  try {
    final ok = await vault.renameItem(item.id, name);
    if (!context.mounted) return;
    if (ok) {
      await onChanged();
      if (context.mounted) showSnack(context, 'Renamed');
    } else {
      showSnack(context, 'Rename failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Rename failed, try again');
  }
}

Future<Album?> createAlbumFlow(BuildContext context, VaultChannel vault) async {
  final name = await nameDialog(
    context,
    title: 'New album',
    initial: '',
    confirmLabel: 'Create',
    hint: 'Album name',
  );
  if (name == null || !context.mounted) return null;
  try {
    final album = await vault.createAlbum(name);
    if (context.mounted) showSnack(context, 'Album created');
    return album;
  } catch (_) {
    if (context.mounted) showSnack(context, 'Could not create the album');
    return null;
  }
}

Future<void> renameAlbumFlow(
  BuildContext context,
  VaultChannel vault,
  Album album,
  Future<void> Function() onChanged,
) async {
  final name = await nameDialog(
    context,
    title: 'Rename album',
    initial: album.name,
    confirmLabel: 'Save',
  );
  if (name == null || name == album.name || !context.mounted) return;
  try {
    final ok = await vault.renameAlbum(album.id, name);
    if (!context.mounted) return;
    if (ok) {
      await onChanged();
      if (context.mounted) showSnack(context, 'Album renamed');
    } else {
      showSnack(context, 'Rename failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Rename failed, try again');
  }
}

Future<void> deleteAlbumFlow(
  BuildContext context,
  VaultChannel vault,
  Album album,
  Future<void> Function() onChanged,
) async {
  var deleteFiles = false;
  final confirmed = await showDialog<bool>(
    context: context,
    builder: (context) => StatefulBuilder(
      builder: (context, setState) => AlertDialog(
        title: Text('Delete “${album.name}”?'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('This album has ${bnNum(album.count)} files.'),
            const SizedBox(height: 16),
            _DeleteAlbumOption(
              selected: !deleteFiles,
              icon: Icons.shield_outlined,
              title: 'Delete album, keep files in vault',
              subtitle: 'Safe — files stay in the vault, only the album goes',
              danger: false,
              onTap: () => setState(() => deleteFiles = false),
            ),
            const SizedBox(height: 10),
            _DeleteAlbumOption(
              selected: deleteFiles,
              icon: Icons.delete_forever_outlined,
              title: 'Delete album and its files',
              subtitle: 'All files in this album are permanently deleted',
              danger: true,
              onTap: () => setState(() => deleteFiles = true),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: deleteFiles
                ? FilledButton.styleFrom(
                    backgroundColor: _kDanger,
                    foregroundColor: const Color(0xFF2A0E0C),
                  )
                : null,
            onPressed: () => Navigator.pop(context, true),
            child: Text(deleteFiles ? 'Delete files too' : 'Delete album'),
          ),
        ],
      ),
    ),
  );
  if (confirmed != true || !context.mounted) return;
  try {
    final ok = await vault.deleteAlbum(album.id, deleteFiles: deleteFiles);
    if (!context.mounted) return;
    if (ok) {
      await onChanged();
      if (context.mounted) {
        showSnack(
          context,
          deleteFiles
              ? 'Album and its files deleted'
              : 'Album deleted, files kept in the vault',
        );
      }
    } else {
      showSnack(context, 'Delete failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Delete failed, try again');
  }
}

class _DeleteAlbumOption extends StatelessWidget {
  final bool selected;
  final IconData icon;
  final String title;
  final String subtitle;
  final bool danger;
  final VoidCallback onTap;

  const _DeleteAlbumOption({
    required this.selected,
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.danger,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final accent = danger ? _kDanger : _kAccent;
    return Material(
      color: selected ? accent.withValues(alpha: 0.1) : _kSurface2,
      borderRadius: BorderRadius.circular(16),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            border: Border.all(
              color: selected ? accent : _kBorder,
              width: selected ? 1.4 : 0.8,
            ),
          ),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(
                selected
                    ? Icons.radio_button_checked_rounded
                    : Icons.radio_button_off_rounded,
                color: selected ? accent : _kMuted,
                size: 22,
              ),
              const SizedBox(width: 11),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Icon(icon, size: 18, color: accent),
                        const SizedBox(width: 7),
                        Expanded(
                          child: Text(
                            title,
                            style: TextStyle(
                              fontSize: 14.5,
                              fontWeight: FontWeight.w700,
                              color: danger ? _kDanger : _kText,
                            ),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Text(
                      subtitle,
                      style: const TextStyle(
                        color: _kMuted,
                        fontSize: 13,
                        height: 1.4,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

Future<void> moveItemFlow(
  BuildContext context,
  VaultChannel vault,
  VaultItem item,
  List<Album> albums,
  Future<void> Function() onChanged,
) async {
  // Result encoding: '' = no album, '__new__' = create then move, else id.
  final choice = await showModalBottomSheet<String>(
    context: context,
    isScrollControlled: true,
    builder: (context) => SafeArea(
      child: ConstrainedBox(
        constraints: BoxConstraints(
          maxHeight: MediaQuery.of(context).size.height * 0.75,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const ListTile(
              title: Text(
                'Move to which album?',
                style: TextStyle(fontWeight: FontWeight.w700),
              ),
            ),
            const Divider(height: 1),
            Flexible(
              child: ListView(
                shrinkWrap: true,
                children: [
                  ListTile(
                    leading: const Icon(Icons.lock_outline_rounded),
                    title: const Text('No album'),
                    subtitle: const Text('Keep in the vault only'),
                    trailing: item.albumId == null
                        ? const Icon(Icons.check_rounded, color: _kAccent)
                        : null,
                    onTap: () => Navigator.pop(context, ''),
                  ),
                  for (final album in albums)
                    ListTile(
                      leading: const Icon(Icons.folder_outlined),
                      title: Text(album.name),
                      subtitle: Text('${bnNum(album.count)} files'),
                      trailing: item.albumId == album.id
                          ? const Icon(Icons.check_rounded, color: _kAccent)
                          : null,
                      onTap: () => Navigator.pop(context, album.id),
                    ),
                ],
              ),
            ),
            const Divider(height: 1),
            ListTile(
              leading: const Icon(Icons.create_new_folder_outlined),
              title: const Text('Create a new album and move'),
              onTap: () => Navigator.pop(context, '__new__'),
            ),
            const SizedBox(height: 8),
          ],
        ),
      ),
    ),
  );
  if (choice == null || !context.mounted) return;

  String? targetId;
  if (choice == '__new__') {
    final album = await createAlbumFlow(context, vault);
    if (album == null || !context.mounted) return;
    targetId = album.id;
  } else {
    targetId = choice.isEmpty ? null : choice;
  }
  if (targetId == item.albumId) return;
  try {
    final ok = await vault.moveItem(item.id, targetId);
    if (!context.mounted) return;
    if (ok) {
      await onChanged();
      if (context.mounted) showSnack(context, 'File moved');
    } else {
      showSnack(context, 'Move failed, try again');
    }
  } catch (_) {
    if (context.mounted) showSnack(context, 'Move failed, try again');
  }
}

// ---------------------------------------------------------------------------
// Viewers: image (zoom), PDF (paged render), other files (info + actions).
// Each returns true via Navigator.pop if the item changed (rename/move/delete).
// ---------------------------------------------------------------------------

Widget viewerFor({
  required VaultChannel vault,
  required VaultItem item,
  List<VaultItem> siblings = const [],
  required List<Album> albums,
  required Future<void> Function() onChanged,
}) {
  if (item.isPdf) {
    return PdfViewerScreen(
      vault: vault,
      item: item,
      albums: albums,
      onChanged: onChanged,
    );
  }
  if (item.isImage) {
    return ImageViewerScreen(
      vault: vault,
      item: item,
      siblings: siblings,
      albums: albums,
      onChanged: onChanged,
    );
  }
  if (item.isVideo || item.isAudio) {
    return MediaViewerScreen(
      vault: vault,
      item: item,
      albums: albums,
      onChanged: onChanged,
    );
  }
  return FileInfoScreen(
    vault: vault,
    item: item,
    albums: albums,
    onChanged: onChanged,
  );
}

/// Shared ⋮ menu behaviour for the three viewers.
mixin _ItemActions<T extends StatefulWidget> on State<T> {
  VaultChannel get vault;
  VaultItem get item;
  set item(VaultItem value);
  List<Album> get albums;
  Future<void> Function() get onChanged;
  bool changed = false;

  PopupMenuButton<String> menuButton() {
    return PopupMenuButton<String>(
      icon: const Icon(Icons.more_vert_rounded),
      tooltip: 'Options',
      onSelected: handleAction,
      itemBuilder: (context) => const [
        PopupMenuItem(
          value: 'unlock',
          child: ListTile(
            leading: Icon(Icons.lock_open_rounded),
            title: Text('Unlock back to original place'),
            contentPadding: EdgeInsets.zero,
          ),
        ),
        PopupMenuItem(
          value: 'rename',
          child: ListTile(
            leading: Icon(Icons.drive_file_rename_outline),
            title: Text('Rename'),
            contentPadding: EdgeInsets.zero,
          ),
        ),
        PopupMenuItem(
          value: 'move',
          child: ListTile(
            leading: Icon(Icons.drive_file_move_outline),
            title: Text('Move to album'),
            contentPadding: EdgeInsets.zero,
          ),
        ),
        PopupMenuItem(
          value: 'export',
          child: ListTile(
            leading: Icon(Icons.download_outlined),
            title: Text('Export a copy'),
            contentPadding: EdgeInsets.zero,
          ),
        ),
        PopupMenuItem(
          value: 'share',
          child: ListTile(
            leading: Icon(Icons.share_outlined),
            title: Text('Share'),
            contentPadding: EdgeInsets.zero,
          ),
        ),
        PopupMenuItem(
          value: 'delete',
          child: ListTile(
            leading: Icon(Icons.delete_outline, color: _kDanger),
            title: Text('Delete', style: TextStyle(color: _kDanger)),
            contentPadding: EdgeInsets.zero,
          ),
        ),
      ],
    );
  }

  Future<void> handleAction(String action) async {
    switch (action) {
      case 'unlock':
        final unlocked = await unlockItemsFlow(
          context,
          vault,
          [item],
          null,
          onChanged,
        );
        if (unlocked && mounted) Navigator.pop(context, true);
      case 'rename':
        final name = await nameDialog(
          context,
          title: 'Rename',
          initial: item.name,
          confirmLabel: 'Save',
        );
        if (name == null || name == item.name || !mounted) return;
        try {
          final ok = await vault.renameItem(item.id, name);
          if (!mounted) return;
          if (ok) {
            setState(() => item = item.copyWith(name: name));
            changed = true;
            await onChanged();
            if (mounted) showSnack(context, 'Renamed');
          } else {
            showSnack(context, 'Rename failed, try again');
          }
        } catch (_) {
          if (mounted) showSnack(context, 'Rename failed, try again');
        }
      case 'move':
        await moveItemFlow(context, vault, item, albums, () async {
          changed = true;
          await onChanged();
        });
      case 'export':
        await exportItemFlow(context, vault, item);
      case 'share':
        await shareItemFlow(context, vault, item);
      case 'delete':
        final deleted = await deleteItemFlow(
          context,
          vault,
          item,
          null,
          onChanged,
        );
        if (deleted && mounted) Navigator.pop(context, true);
    }
  }

  void popWithResult() => Navigator.pop(context, changed);
}

class ImageViewerScreen extends StatefulWidget {
  final VaultChannel vault;
  final VaultItem item;

  /// Items in the grid the photo was opened from, in grid order. The
  /// viewer swipes through the photos among them.
  final List<VaultItem> siblings;
  final List<Album> albums;
  final Future<void> Function() onChanged;

  const ImageViewerScreen({
    super.key,
    required this.vault,
    required this.item,
    this.siblings = const [],
    required this.albums,
    required this.onChanged,
  });

  @override
  State<ImageViewerScreen> createState() => _ImageViewerScreenState();
}

class _ImageViewerScreenState extends State<ImageViewerScreen>
    with _ItemActions {
  late final List<VaultItem> _photos;
  late final PageController _pageController;
  final Map<String, Future<Uint8List?>> _bytesCache = {};
  int _index = 0;
  bool _zoomed = false;

  @override
  VaultChannel get vault => widget.vault;
  @override
  VaultItem get item => _photos[_index];
  @override
  set item(VaultItem value) => _photos[_index] = value;
  @override
  List<Album> get albums => widget.albums;
  @override
  Future<void> Function() get onChanged => widget.onChanged;

  @override
  void initState() {
    super.initState();
    _photos = widget.siblings.where((i) => i.isImage).toList();
    _index = _photos.indexWhere((i) => i.id == widget.item.id);
    if (_index < 0) {
      _photos = [widget.item];
      _index = 0;
    }
    _pageController = PageController(initialPage: _index);
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  Future<Uint8List?> _bytesFor(VaultItem photo) =>
      _bytesCache.putIfAbsent(photo.id, () => widget.vault.fileBytes(photo.id));

  void _onPageChanged(int index) {
    setState(() {
      _index = index;
      _zoomed = false;
    });
    // Keep decrypted bytes only for nearby photos.
    final keep = {
      for (var i = index - 1; i <= index + 1; i++)
        if (i >= 0 && i < _photos.length) _photos[i].id,
    };
    _bytesCache.removeWhere((id, _) => !keep.contains(id));
  }

  @override
  Widget build(BuildContext context) {
    final current = _photos[_index];
    return Scaffold(
      backgroundColor: const Color(0xFF06090F),
      appBar: AppBar(
        backgroundColor: const Color(0xFF06090F),
        leading: IconButton(
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: popWithResult,
        ),
        title: Text(current.name, overflow: TextOverflow.ellipsis),
        actions: [menuButton()],
      ),
      body: Column(
        children: [
          Expanded(
            child: PageView.builder(
              controller: _pageController,
              itemCount: _photos.length,
              // While zoomed in, one-finger drags pan the photo instead
              // of changing page; at normal size they swipe between
              // photos.
              physics: _zoomed
                  ? const NeverScrollableScrollPhysics()
                  : const PageScrollPhysics(),
              onPageChanged: _onPageChanged,
              itemBuilder: (context, index) {
                final photo = _photos[index];
                return FutureBuilder<Uint8List?>(
                  future: _bytesFor(photo),
                  builder: (context, snapshot) {
                    if (snapshot.connectionState != ConnectionState.done) {
                      return const Center(child: CircularProgressIndicator());
                    }
                    final bytes = snapshot.data;
                    if (bytes == null || snapshot.hasError) {
                      return const _EmptyState(
                        icon: Icons.broken_image_outlined,
                        title: 'Could not open this photo',
                        message: 'The file may be damaged. Try again.',
                      );
                    }
                    return _ZoomableImage(
                      bytes: bytes,
                      onZoomChanged: (zoomed) {
                        if (index == _index && zoomed != _zoomed && mounted) {
                          setState(() => _zoomed = zoomed);
                        }
                      },
                    );
                  },
                );
              },
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 10, 16, 20),
            child: Text(
              '${_index + 1} / ${_photos.length} • '
              '${formatSize(current.size)} • Locked ${formatDate(current.addedAt)}'
              ' • Swipe for next photo • Pinch or double-tap to zoom',
              textAlign: TextAlign.center,
              style: const TextStyle(color: _kMuted, fontSize: 13),
            ),
          ),
        ],
      ),
    );
  }
}

/// Scale recognizer that does NOT claim a one-finger drag while the
/// image is at normal size (v0.6.6). InteractiveViewer's recognizer
/// claimed the gesture arena on a large first move event (past pan
/// slop in one jump, as batched device events do), so the surrounding
/// PageView never received the swipe and photos/PDF pages would not
/// change — panEnabled:false only made its update handler return
/// early, after it had already won the arena. This recognizer simply
/// never resolves "accepted" for a single pointer while unzoomed, so
/// the PageView's drag recognizer wins and the swipe happens. A
/// second finger (pinch) or a drag while zoomed claims normally.
class _ZoomScaleGestureRecognizer extends ScaleGestureRecognizer {
  _ZoomScaleGestureRecognizer({required this.isZoomed});

  /// Whether the image is currently zoomed in (pan allowed).
  final bool Function() isZoomed;

  @override
  void resolve(GestureDisposition disposition) {
    if (disposition == GestureDisposition.accepted &&
        pointerCount < 2 &&
        !isZoomed()) {
      // One finger at normal size: stay out of the arena so the
      // PageView swipe wins. Tracking continues, so if a second
      // finger lands (pinch) this recognizer can still claim.
      return;
    }
    super.resolve(disposition);
  }
}

/// A photo/PDF page that can be pinch- or double-tap-zoomed. At normal
/// size one-finger drags go to the surrounding PageView (swipe between
/// photos/pages); while zoomed in they pan the image instead, and the
/// PageView is NeverScrollable (see the viewers). Transform math is
/// manual (no InteractiveViewer — see [_ZoomScaleGestureRecognizer]):
/// scale is clamped to 1–6, zoom anchors on the focal point, and the
/// scaled image is clamped to the viewport so it cannot be dragged
/// off-screen.
class _ZoomableImage extends StatefulWidget {
  final Uint8List bytes;
  final ValueChanged<bool> onZoomChanged;

  const _ZoomableImage({required this.bytes, required this.onZoomChanged});

  @override
  State<_ZoomableImage> createState() => _ZoomableImageState();
}

class _ZoomableImageState extends State<_ZoomableImage> {
  static const double _minScale = 1;
  static const double _maxScale = 6;
  static const double _doubleTapScale = 2.5;

  final _controller = TransformationController();
  bool _zoomed = false;
  Offset _doubleTapPosition = Offset.zero;
  Size _viewport = Size.zero;

  // Gesture-start snapshot for focal-anchored scaling.
  Matrix4 _startMatrix = Matrix4.identity();
  Offset _startFocal = Offset.zero;
  double _startScale = 1;

  @override
  void initState() {
    super.initState();
    _controller.addListener(_onTransform);
  }

  @override
  void dispose() {
    _controller.removeListener(_onTransform);
    _controller.dispose();
    super.dispose();
  }

  void _onTransform() {
    final zoomed = _controller.value.getMaxScaleOnAxis() > 1.01;
    if (zoomed != _zoomed) {
      setState(() => _zoomed = zoomed);
      widget.onZoomChanged(zoomed);
    }
  }

  /// Clamps [matrix] (uniform scale + translation only) so the scaled
  /// viewport-sized child never leaves a gap at the edges: centred
  /// when it fits, edge-clamped when it overflows.
  Matrix4 _clamped(Matrix4 matrix) {
    if (_viewport.isEmpty) return matrix;
    final scale = matrix.getMaxScaleOnAxis();
    final scaledW = _viewport.width * scale;
    final scaledH = _viewport.height * scale;
    double clampAxis(double t, double scaled, double view) {
      if (scaled <= view) return (view - scaled) / 2;
      return t.clamp(view - scaled, 0.0);
    }

    final tx = clampAxis(matrix.storage[12], scaledW, _viewport.width);
    final ty = clampAxis(matrix.storage[13], scaledH, _viewport.height);
    return Matrix4.identity()
      ..translateByDouble(tx, ty, 0, 1)
      ..scaleByDouble(scale, scale, scale, 1);
  }

  void _onScaleStart(ScaleStartDetails details) {
    _startMatrix = _controller.value.clone();
    _startFocal = details.localFocalPoint;
    _startScale = _startMatrix.getMaxScaleOnAxis();
  }

  void _onScaleUpdate(ScaleUpdateDetails details) {
    final targetScale = (_startScale * details.scale).clamp(
      _minScale,
      _maxScale,
    );
    final ratio = targetScale / _startScale;
    // Anchor on the focal point: the child point under the fingers at
    // gesture start stays under the (possibly moved) focal point.
    final focal = details.localFocalPoint;
    final matrix = Matrix4.identity()
      ..translateByDouble(focal.dx, focal.dy, 0, 1)
      ..scaleByDouble(ratio, ratio, ratio, 1)
      ..translateByDouble(-_startFocal.dx, -_startFocal.dy, 0, 1)
      ..multiply(_startMatrix);
    _controller.value = _clamped(matrix);
  }

  void _toggleZoom() {
    if (_zoomed) {
      _controller.value = Matrix4.identity();
    } else {
      final p = _doubleTapPosition;
      final matrix = Matrix4.identity()
        ..translateByDouble(p.dx, p.dy, 0, 1)
        ..scaleByDouble(_doubleTapScale, _doubleTapScale, _doubleTapScale, 1)
        ..translateByDouble(-p.dx, -p.dy, 0, 1);
      _controller.value = _clamped(matrix);
    }
  }

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        _viewport = constraints.biggest;
        return GestureDetector(
          behavior: HitTestBehavior.opaque,
          onDoubleTapDown: (details) =>
              _doubleTapPosition = details.localPosition,
          onDoubleTap: _toggleZoom,
          child: RawGestureDetector(
            behavior: HitTestBehavior.opaque,
            gestures: {
              _ZoomScaleGestureRecognizer:
                  GestureRecognizerFactoryWithHandlers<
                    _ZoomScaleGestureRecognizer
                  >(
                    () => _ZoomScaleGestureRecognizer(isZoomed: () => _zoomed),
                    (recognizer) {
                      recognizer.onStart = _onScaleStart;
                      recognizer.onUpdate = _onScaleUpdate;
                    },
                  ),
            },
            child: ClipRect(
              child: AnimatedBuilder(
                animation: _controller,
                builder: (context, child) =>
                    Transform(transform: _controller.value, child: child),
                child: SizedBox.expand(
                  child: Center(
                    child: Image.memory(
                      widget.bytes,
                      gaplessPlayback: true,
                      // A damaged image says so plainly instead of a
                      // red error box; the page still swipes (the
                      // gesture detectors wrap this whole area).
                      errorBuilder: (context, error, stackTrace) =>
                          const Padding(
                            padding: EdgeInsets.all(32),
                            child: Column(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(
                                  Icons.broken_image_outlined,
                                  size: 52,
                                  color: _kMuted,
                                ),
                                SizedBox(height: 16),
                                Text(
                                  'This image could not be shown',
                                  textAlign: TextAlign.center,
                                  style: TextStyle(
                                    fontSize: 17,
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                                SizedBox(height: 8),
                                Text(
                                  'The file may be damaged. '
                                  'Swipe to see the next one.',
                                  textAlign: TextAlign.center,
                                  style: TextStyle(
                                    color: _kMuted,
                                    fontSize: 14,
                                    height: 1.5,
                                  ),
                                ),
                              ],
                            ),
                          ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}

class PdfViewerScreen extends StatefulWidget {
  final VaultChannel vault;
  final VaultItem item;
  final List<Album> albums;
  final Future<void> Function() onChanged;

  const PdfViewerScreen({
    super.key,
    required this.vault,
    required this.item,
    required this.albums,
    required this.onChanged,
  });

  @override
  State<PdfViewerScreen> createState() => _PdfViewerScreenState();
}

class _PdfViewerScreenState extends State<PdfViewerScreen> with _ItemActions {
  late VaultItem _item;
  int? _pages;
  String? _error;
  int _current = 0;
  bool _zoomed = false;
  final _pageController = PageController();
  final Map<int, Future<Uint8List?>> _pageCache = {};

  @override
  VaultChannel get vault => widget.vault;
  @override
  VaultItem get item => _item;
  @override
  set item(VaultItem value) => _item = value;
  @override
  List<Album> get albums => widget.albums;
  @override
  Future<void> Function() get onChanged => widget.onChanged;

  @override
  void initState() {
    super.initState();
    _item = widget.item;
    _open();
  }

  @override
  void dispose() {
    _pageController.dispose();
    // Fire and forget: release the native PDF handle.
    widget.vault.closePdf(widget.item.id).catchError((_) => false);
    super.dispose();
  }

  Future<void> _open() async {
    setState(() {
      _pages = null;
      _error = null;
      _pageCache.clear();
      _current = 0;
    });
    try {
      final pages = await widget.vault.openPdf(widget.item.id);
      if (!mounted) return;
      if (pages <= 0) {
        setState(() => _error = 'No pages found in this PDF');
      } else {
        setState(() => _pages = pages);
      }
    } on PlatformException {
      if (mounted) {
        setState(
          () => _error = 'Could not open this PDF. It may be damaged or password-protected.',
        );
      }
    } catch (_) {
      if (mounted)
        setState(() => _error = 'Could not open this PDF, try again');
    }
  }

  Future<Uint8List?> _pageBytes(int page) => _pageCache.putIfAbsent(
    page,
    () => widget.vault.renderPdfPage(widget.item.id, page, 1080),
  );

  @override
  Widget build(BuildContext context) {
    final pages = _pages;
    return Scaffold(
      backgroundColor: const Color(0xFF06090F),
      appBar: AppBar(
        backgroundColor: const Color(0xFF06090F),
        leading: IconButton(
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: popWithResult,
        ),
        title: Text(_item.name, overflow: TextOverflow.ellipsis),
        actions: [menuButton()],
      ),
      body: _error != null
          ? _EmptyState(
              icon: Icons.picture_as_pdf_outlined,
              title: 'Could not open PDF',
              message: _error!,
              actionLabel: 'Try again',
              onAction: _open,
            )
          : pages == null
          ? const Center(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  CircularProgressIndicator(),
                  SizedBox(height: 16),
                  Text('Opening PDF...', style: TextStyle(color: _kMuted)),
                ],
              ),
            )
          : Column(
              children: [
                Expanded(
                  child: PageView.builder(
                    controller: _pageController,
                    itemCount: pages,
                    // While a page is zoomed in, drags pan it instead
                    // of turning the page.
                    physics: _zoomed
                        ? const NeverScrollableScrollPhysics()
                        : const PageScrollPhysics(),
                    onPageChanged: (i) => setState(() {
                      _current = i;
                      _zoomed = false;
                    }),
                    itemBuilder: (context, page) {
                      return FutureBuilder<Uint8List?>(
                        future: _pageBytes(page),
                        builder: (context, snapshot) {
                          if (snapshot.connectionState !=
                              ConnectionState.done) {
                            return const Center(
                              child: CircularProgressIndicator(),
                            );
                          }
                          final bytes = snapshot.data;
                          if (bytes == null || snapshot.hasError) {
                            return const Center(
                              child: Text(
                                'This page could not be shown',
                                style: TextStyle(color: _kMuted),
                              ),
                            );
                          }
                          return _ZoomableImage(
                            bytes: bytes,
                            onZoomChanged: (zoomed) {
                              if (page == _current &&
                                  zoomed != _zoomed &&
                                  mounted) {
                                setState(() => _zoomed = zoomed);
                              }
                            },
                          );
                        },
                      );
                    },
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 10, 16, 20),
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 16,
                      vertical: 8,
                    ),
                    decoration: BoxDecoration(
                      color: _kSurface,
                      borderRadius: BorderRadius.circular(999),
                      border: Border.all(color: _kBorder, width: 0.7),
                    ),
                    child: Text(
                      'Page ${_current + 1} / $pages',
                      style: const TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                ),
              ],
            ),
    );
  }
}

/// Video/audio inside the vault: thumbnail + Play opens the native
/// FLAG_SECURE player (decrypted to an app-private temp file that is
/// deleted when the player closes / vault locks / app restarts).
class MediaViewerScreen extends StatefulWidget {
  final VaultChannel vault;
  final VaultItem item;
  final List<Album> albums;
  final Future<void> Function() onChanged;

  const MediaViewerScreen({
    super.key,
    required this.vault,
    required this.item,
    required this.albums,
    required this.onChanged,
  });

  @override
  State<MediaViewerScreen> createState() => _MediaViewerScreenState();
}

class _MediaViewerScreenState extends State<MediaViewerScreen>
    with _ItemActions {
  late VaultItem _item;
  bool _starting = false;

  @override
  VaultChannel get vault => widget.vault;
  @override
  VaultItem get item => _item;
  @override
  set item(VaultItem value) => _item = value;
  @override
  List<Album> get albums => widget.albums;
  @override
  Future<void> Function() get onChanged => widget.onChanged;

  @override
  void initState() {
    super.initState();
    _item = widget.item;
  }

  Future<void> _play() async {
    if (_starting) return;
    setState(() => _starting = true);
    try {
      final status = await vault.playMedia(_item.id);
      if (!mounted) return;
      if (status == 'playbackError') {
        // The native player reported a decode/playback failure
        // (v0.6.6) — say so plainly instead of closing silently.
        showSnack(
          context,
          'This file could not be played. It may be damaged, or '
          'in a format this phone cannot play.',
          duration: const Duration(seconds: 6),
        );
      } else if (status != 'ok') {
        showSnack(context, 'Could not play this file');
      }
    } catch (_) {
      if (mounted) showSnack(context, 'Could not play this file');
    } finally {
      if (mounted) setState(() => _starting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: popWithResult,
        ),
        title: Text(_item.name, maxLines: 1, overflow: TextOverflow.ellipsis),
        actions: [menuButton()],
      ),
      body: _GradientBackground(
        child: SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 24, 20, 28),
            child: Column(
              children: [
                Expanded(
                  child: Center(
                    child: Stack(
                      alignment: Alignment.center,
                      children: [
                        ClipRRect(
                          borderRadius: BorderRadius.circular(20),
                          child: AspectRatio(
                            aspectRatio: 16 / 10,
                            child: ThumbView(
                              vault: vault,
                              item: _item,
                              thumbCache: const {},
                            ),
                          ),
                        ),
                        Material(
                          color: Colors.black.withValues(alpha: 0.55),
                          shape: const CircleBorder(
                            side: BorderSide(color: Colors.white54),
                          ),
                          clipBehavior: Clip.antiAlias,
                          child: InkWell(
                            onTap: _starting ? null : _play,
                            child: SizedBox(
                              width: 84,
                              height: 84,
                              child: _starting
                                  ? const Center(
                                      child: CircularProgressIndicator(
                                        color: _kAccent,
                                      ),
                                    )
                                  : const Icon(
                                      Icons.play_arrow_rounded,
                                      size: 48,
                                      color: Colors.white,
                                    ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 18),
                Text(
                  _item.name,
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                    fontSize: 17,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  [
                    itemTypeLabel(_item),
                    if (_item.durationMs > 0) formatDuration(_item.durationMs),
                    formatSize(_item.size),
                    'Locked ${formatDate(_item.addedAt)}',
                  ].join(' • '),
                  style: const TextStyle(color: _kMuted, fontSize: 13.5),
                ),
                const SizedBox(height: 22),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: _starting ? null : _play,
                        icon: const Icon(Icons.play_arrow_rounded),
                        label: const Text('Play'),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: () => handleAction('unlock'),
                        icon: const Icon(Icons.lock_open_rounded),
                        label: const Text('Unlock'),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class FileInfoScreen extends StatefulWidget {
  final VaultChannel vault;
  final VaultItem item;
  final List<Album> albums;
  final Future<void> Function() onChanged;

  const FileInfoScreen({
    super.key,
    required this.vault,
    required this.item,
    required this.albums,
    required this.onChanged,
  });

  @override
  State<FileInfoScreen> createState() => _FileInfoScreenState();
}

class _FileInfoScreenState extends State<FileInfoScreen> with _ItemActions {
  late VaultItem _item;

  @override
  VaultChannel get vault => widget.vault;
  @override
  VaultItem get item => _item;
  @override
  set item(VaultItem value) => _item = value;
  @override
  List<Album> get albums => widget.albums;
  @override
  Future<void> Function() get onChanged => widget.onChanged;

  @override
  void initState() {
    super.initState();
    _item = widget.item;
  }

  @override
  Widget build(BuildContext context) {
    final albumName = _item.albumId == null
        ? null
        : widget.albums
              .where((a) => a.id == _item.albumId)
              .map((a) => a.name)
              .firstOrNull;
    return Scaffold(
      appBar: AppBar(
        leading: IconButton(
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: popWithResult,
        ),
        title: const Text('File info'),
        actions: [menuButton()],
      ),
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(20, 28, 20, 28),
            child: Column(
              children: [
                Container(
                  width: 104,
                  height: 104,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    gradient: const LinearGradient(
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                      colors: [_kSurface2, _kSurface],
                    ),
                    border: Border.all(color: _kBorder, width: 0.8),
                  ),
                  child: Icon(itemTypeIcon(_item), size: 50, color: _kAccent),
                ),
                const SizedBox(height: 20),
                Text(
                  _item.name,
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                    fontSize: 19,
                    fontWeight: FontWeight.w700,
                    height: 1.35,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  itemTypeLabel(_item),
                  style: const TextStyle(color: _kMuted, fontSize: 14),
                ),
                const SizedBox(height: 26),
                Card(
                  child: Column(
                    children: [
                      _InfoRow(label: 'Size', value: formatSize(_item.size)),
                      const Divider(height: 1, indent: 16, endIndent: 16),
                      _InfoRow(
                        label: 'Locked on',
                        value: formatDate(_item.addedAt),
                      ),
                      const Divider(height: 1, indent: 16, endIndent: 16),
                      _InfoRow(
                        label: 'Type',
                        value: _item.mime.isEmpty ? '—' : _item.mime,
                      ),
                      if (albumName != null) ...[
                        const Divider(height: 1, indent: 16, endIndent: 16),
                        _InfoRow(label: 'Album', value: albumName),
                      ],
                    ],
                  ),
                ),
                const SizedBox(height: 16),
                const Text(
                  'This file type cannot be opened inside the app. To view it, '
                  'unlock it back to the gallery, or export/share a copy — outside '
                  'the vault it becomes a plain file.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: _kMuted, fontSize: 13.5, height: 1.5),
                ),
                const SizedBox(height: 22),
                SizedBox(
                  width: double.infinity,
                  child: FilledButton.icon(
                    onPressed: () => handleAction('unlock'),
                    icon: const Icon(Icons.lock_open_rounded),
                    label: const Text('Unlock back to original place'),
                  ),
                ),
                const SizedBox(height: 12),
                Row(
                  children: [
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: () => handleAction('export'),
                        icon: const Icon(Icons.download_outlined),
                        label: const Text('Export copy'),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: () => handleAction('share'),
                        icon: const Icon(Icons.share_outlined),
                        label: const Text('Share'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                SizedBox(
                  width: double.infinity,
                  child: OutlinedButton.icon(
                    style: OutlinedButton.styleFrom(
                      foregroundColor: _kDanger,
                      side: BorderSide(color: _kDanger.withValues(alpha: 0.55)),
                    ),
                    onPressed: () => handleAction('delete'),
                    icon: const Icon(Icons.delete_outline),
                    label: const Text('Delete'),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  final String label;
  final String value;
  const _InfoRow({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      child: Row(
        children: [
          Text(label, style: const TextStyle(color: _kMuted, fontSize: 14)),
          const SizedBox(width: 16),
          Expanded(
            child: Text(
              value,
              textAlign: TextAlign.right,
              style: const TextStyle(
                fontSize: 14.5,
                fontWeight: FontWeight.w600,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Change PIN: old -> new -> confirm, reusing PinPad.
// ---------------------------------------------------------------------------

enum _ChangePinStep { oldPin, newPin, confirmPin }

class ChangePinScreen extends StatefulWidget {
  final VaultChannel vault;
  const ChangePinScreen({super.key, required this.vault});

  @override
  State<ChangePinScreen> createState() => _ChangePinScreenState();
}

class _ChangePinScreenState extends State<ChangePinScreen> {
  _ChangePinStep _step = _ChangePinStep.oldPin;
  String? _oldPin;
  String? _newPin;
  String? _error;
  bool _busy = false;
  int _reset = 0;

  String get _title => switch (_step) {
    _ChangePinStep.oldPin => 'Enter your current PIN',
    _ChangePinStep.newPin => 'Enter a new 6-digit PIN',
    _ChangePinStep.confirmPin => 'Enter the new PIN again',
  };

  Future<void> _onPin(String pin) async {
    switch (_step) {
      case _ChangePinStep.oldPin:
        setState(() {
          _oldPin = pin;
          _step = _ChangePinStep.newPin;
          _error = null;
          _reset++;
        });
      case _ChangePinStep.newPin:
        setState(() {
          _newPin = pin;
          _step = _ChangePinStep.confirmPin;
          _error = null;
          _reset++;
        });
      case _ChangePinStep.confirmPin:
        if (pin != _newPin) {
          setState(() {
            _newPin = null;
            _step = _ChangePinStep.newPin;
            _error = 'New PINs do not match, try again';
            _reset++;
          });
          return;
        }
        setState(() => _busy = true);
        try {
          final status = await widget.vault.changePin(_oldPin!, pin);
          if (!mounted) return;
          switch (status) {
            case 'ok':
              Navigator.pop(context, true);
            case 'wrong':
              setState(() {
                _oldPin = null;
                _newPin = null;
                _step = _ChangePinStep.oldPin;
                _error = 'Current PIN is wrong, try again';
                _reset++;
              });
            case 'same':
              setState(() {
                _newPin = null;
                _step = _ChangePinStep.newPin;
                _error =
                    'That PIN is already used by another vault on this '
                    'phone. Choose a different PIN.';
                _reset++;
              });
            default:
              setState(() {
                _oldPin = null;
                _newPin = null;
                _step = _ChangePinStep.oldPin;
                _error = 'Could not change the PIN, try again';
                _reset++;
              });
          }
        } catch (_) {
          if (mounted) {
            setState(() {
              _oldPin = null;
              _newPin = null;
              _step = _ChangePinStep.oldPin;
              _error = 'Could not change the PIN, try again';
              _reset++;
            });
          }
        } finally {
          if (mounted) setState(() => _busy = false);
        }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Change PIN')),
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
            child: Column(
              children: [
                const _LogoMark(size: 68),
                const SizedBox(height: 16),
                const Text(
                  'If you forget the new PIN, use your recovery key to '
                  'get back in. Memorize it or write it down somewhere safe.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: _kMuted, fontSize: 14, height: 1.45),
                ),
                PinPad(
                  key: ValueKey('change-pin-$_reset'),
                  title: _title,
                  errorText: _error,
                  enabled: !_busy,
                  busy: _busy,
                  onComplete: _onPin,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Recovery key, decoy vault and backup flows (v0.3). English UI throughout.
// The phrase is shown once, verified, and never stored by the UI layer.
// ---------------------------------------------------------------------------

/// Shared restore flow: phrase -> new PIN -> (replace warning) -> pick
/// the .aaralbak file. Returns true when a backup was restored and the
/// restored vault is unlocked.
Future<bool> restoreBackupFlow(
  BuildContext context,
  VaultChannel vault, {
  required bool replacesExisting,
}) async {
  final phrase = await Navigator.push<String>(
    context,
    MaterialPageRoute(
      builder: (_) => const PhraseEntryScreen(
        title: 'Restore from backup',
        subtitle:
            'Enter the 24-word recovery key for this backup. '
            'Without it the backup cannot be opened.',
      ),
    ),
  );
  if (phrase == null || !context.mounted) return false;
  String? newPin;
  final pinDone = await Navigator.push<bool>(
    context,
    MaterialPageRoute(
      builder: (_) => _TwoStepPinScreen(
        title: 'Set a PIN for this vault',
        subtitle: 'This PIN will open the restored vault on this phone.',
        onDone: (pin) async {
          newPin = pin;
          return null;
        },
      ),
    ),
  );
  if (pinDone != true || newPin == null || !context.mounted) return false;
  if (replacesExisting) {
    final confirm = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(
          Icons.warning_amber_rounded,
          color: _kDanger,
          size: 34,
        ),
        title: const Text('Replace this vault?'),
        content: const Text(
          'Restoring replaces the current vault — its PIN and every '
          'file locked in it — with the backup. This cannot be undone.\n\n'
          'If the backup file or recovery key is wrong, nothing changes.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Choose backup file'),
          ),
        ],
      ),
    );
    if (confirm != true || !context.mounted) return false;
  }
  try {
    final status = await vault.importBackup(phrase, newPin!);
    if (!context.mounted) return false;
    switch (status) {
      case 'ok':
        return true;
      case 'cancelled':
        return false;
      case 'wrongPhrase':
        showSnack(
          context,
          'That recovery key does not open this backup. Nothing changed.',
          duration: const Duration(seconds: 6),
        );
      case 'samePin':
        showSnack(
          context,
          'That PIN is already used by another vault on this phone. '
          'Restore again with a different PIN.',
          duration: const Duration(seconds: 6),
        );
      case 'corrupt':
        showSnack(
          context,
          'That file is not a valid Aaral backup, or it is damaged. '
          'Nothing changed.',
          duration: const Duration(seconds: 6),
        );
      default:
        showSnack(context, 'Restore failed. Nothing changed.');
    }
  } catch (_) {
    if (context.mounted) {
      showSnack(context, 'Restore failed. Nothing changed.');
    }
  }
  return false;
}

/// Single PIN entry that pops with the entered PIN.
class _SinglePinScreen extends StatefulWidget {
  final String title;
  final String subtitle;
  const _SinglePinScreen({required this.title, required this.subtitle});

  @override
  State<_SinglePinScreen> createState() => _SinglePinScreenState();
}

class _SinglePinScreenState extends State<_SinglePinScreen> {
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(widget.title)),
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
            child: Column(
              children: [
                const _LogoMark(size: 68),
                const SizedBox(height: 16),
                Text(
                  widget.subtitle,
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                    color: _kMuted,
                    fontSize: 14,
                    height: 1.45,
                  ),
                ),
                PinPad(
                  title: widget.title,
                  enabled: true,
                  busy: false,
                  onComplete: (pin) => Navigator.pop(context, pin),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// New-PIN entry with confirmation. [onDone] returns an error message to
/// stay on screen, or null to finish (pops true).
class _TwoStepPinScreen extends StatefulWidget {
  final String title;
  final String subtitle;
  final Future<String?> Function(String pin) onDone;
  const _TwoStepPinScreen({
    required this.title,
    required this.subtitle,
    required this.onDone,
  });

  @override
  State<_TwoStepPinScreen> createState() => _TwoStepPinScreenState();
}

class _TwoStepPinScreenState extends State<_TwoStepPinScreen> {
  String? _firstPin;
  String? _error;
  bool _busy = false;
  int _reset = 0;

  Future<void> _onPin(String pin) async {
    if (_firstPin == null) {
      setState(() {
        _firstPin = pin;
        _error = null;
        _reset++;
      });
      return;
    }
    if (pin != _firstPin) {
      setState(() {
        _firstPin = null;
        _error = 'PINs do not match, try again';
        _reset++;
      });
      return;
    }
    setState(() => _busy = true);
    try {
      final error = await widget.onDone(pin);
      if (!mounted) return;
      if (error == null) {
        Navigator.pop(context, true);
      } else {
        setState(() {
          _firstPin = null;
          _error = error;
          _reset++;
        });
      }
    } catch (_) {
      if (mounted) {
        setState(() {
          _firstPin = null;
          _error = 'Something went wrong, try again';
          _reset++;
        });
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(widget.title)),
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
            child: Column(
              children: [
                const _LogoMark(size: 68),
                const SizedBox(height: 16),
                Text(
                  widget.subtitle,
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                    color: _kMuted,
                    fontSize: 14,
                    height: 1.45,
                  ),
                ),
                PinPad(
                  key: ValueKey('two-step-$_reset'),
                  title: _firstPin == null
                      ? 'Enter a 6-digit PIN'
                      : 'Enter the PIN again to confirm',
                  errorText: _error,
                  enabled: !_busy,
                  busy: _busy,
                  onComplete: _onPin,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Free-form 24-word entry. Pops with the phrase text.
class PhraseEntryScreen extends StatefulWidget {
  final String title;
  final String subtitle;
  const PhraseEntryScreen({
    super.key,
    required this.title,
    required this.subtitle,
  });

  @override
  State<PhraseEntryScreen> createState() => _PhraseEntryScreenState();
}

class _PhraseEntryScreenState extends State<PhraseEntryScreen> {
  final _controller = TextEditingController();
  String? _error;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  int get _wordCount => _controller.text
      .toLowerCase()
      .split(RegExp(r'[^a-z]+'))
      .where((w) => w.isNotEmpty)
      .length;

  void _submit() {
    if (_wordCount != 24) {
      setState(
        () => _error = 'Enter all 24 words in order — $_wordCount so far.',
      );
      return;
    }
    Navigator.pop(context, _controller.text.trim());
  }

  @override
  Widget build(BuildContext context) {
    // Recovery-key entry always blocks screenshots (v0.6.2).
    return SensitiveScreenGuard(
      child: Scaffold(
        appBar: AppBar(title: Text(widget.title)),
        body: _GradientBackground(
          child: SafeArea(
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Center(child: _LogoMark(size: 68)),
                  const SizedBox(height: 16),
                  Text(
                    widget.subtitle,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      color: _kMuted,
                      fontSize: 14,
                      height: 1.45,
                    ),
                  ),
                  const SizedBox(height: 22),
                  TextField(
                    controller: _controller,
                    minLines: 4,
                    maxLines: 6,
                    autocorrect: false,
                    enableSuggestions: false,
                    textCapitalization: TextCapitalization.none,
                    onChanged: (_) => setState(() => _error = null),
                    decoration: InputDecoration(
                      hintText: 'word1 word2 word3 ... word24',
                      errorText: _error,
                      helperText: '$_wordCount / 24 words',
                      filled: true,
                      fillColor: _kSurface,
                      border: OutlineInputBorder(
                        borderRadius: BorderRadius.circular(16),
                        borderSide: const BorderSide(color: _kBorder),
                      ),
                    ),
                  ),
                  const SizedBox(height: 18),
                  FilledButton(
                    onPressed: _submit,
                    child: const Text('Continue'),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Shows a fresh 24-word recovery key, then verifies a few words before
/// storing the recovery slot. This screen always blocks screenshots
/// (FLAG_SECURE via SensitiveScreenGuard), even when the Settings
/// "Block screenshots" switch is off.
class RecoverySetupScreen extends StatefulWidget {
  final VaultChannel vault;
  const RecoverySetupScreen({super.key, required this.vault});

  @override
  State<RecoverySetupScreen> createState() => _RecoverySetupScreenState();
}

class _RecoverySetupScreenState extends State<RecoverySetupScreen> {
  List<String>? _words;
  bool _writtenDown = false;
  bool _verifying = false;
  bool _busy = false;
  String? _error;
  List<int> _checkIndices = const [];
  final Map<int, TextEditingController> _checkControllers = {};

  @override
  void initState() {
    super.initState();
    _generate();
  }

  @override
  void dispose() {
    for (final c in _checkControllers.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _generate() async {
    try {
      final words = await widget.vault.generateRecoveryPhrase();
      if (!mounted) return;
      final random = math.Random.secure();
      final indices = <int>{};
      while (indices.length < 3) {
        indices.add(random.nextInt(24));
      }
      setState(() {
        _words = words;
        _checkIndices = indices.toList()..sort();
        for (final i in _checkIndices) {
          _checkControllers[i] = TextEditingController();
        }
      });
    } catch (_) {
      if (mounted) {
        setState(() => _error = 'Could not create a recovery key.');
      }
    }
  }

  Future<void> _confirm() async {
    final words = _words;
    if (words == null) return;
    for (final i in _checkIndices) {
      final entered = _checkControllers[i]?.text.trim().toLowerCase() ?? '';
      if (entered != words[i]) {
        setState(
          () =>
              _error = 'Word ${i + 1} does not match. Check your written copy.',
        );
        return;
      }
    }
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final status = await widget.vault.setupRecovery(words.join(' '));
      if (!mounted) return;
      if (status == 'ok') {
        Navigator.pop(context, true);
      } else {
        setState(() => _error = 'Could not save the recovery key.');
      }
    } catch (_) {
      if (mounted) {
        setState(() => _error = 'Could not save the recovery key.');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final words = _words;
    // The 24 words on screen: always block screenshots (v0.6.2).
    return SensitiveScreenGuard(
      child: Scaffold(
        appBar: AppBar(title: const Text('Recovery key')),
        body: _GradientBackground(
          child: SafeArea(
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(24, 20, 24, 24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Icon(Icons.key_outlined, color: _kAccent, size: 40),
                  const SizedBox(height: 14),
                  const Text(
                    'Write these 24 words down, in order, and keep the '
                    'paper somewhere safe and offline.',
                    textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 15.5, height: 1.45),
                  ),
                  const SizedBox(height: 8),
                  const Text(
                    'Anyone who has these words can open your vault and '
                    'your backups. Never photograph them or store them in '
                    'the phone. If you lose both your PIN and these words, '
                    'your files cannot be recovered — by anyone.',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      color: _kMuted,
                      fontSize: 13.5,
                      height: 1.45,
                    ),
                  ),
                  const SizedBox(height: 20),
                  if (words == null)
                    const Center(child: CircularProgressIndicator())
                  else if (!_verifying) ...[
                    Card(
                      child: Padding(
                        padding: const EdgeInsets.all(16),
                        child: Wrap(
                          spacing: 8,
                          runSpacing: 8,
                          children: [
                            for (var i = 0; i < words.length; i++)
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 10,
                                  vertical: 7,
                                ),
                                decoration: BoxDecoration(
                                  color: _kSurface2,
                                  borderRadius: BorderRadius.circular(10),
                                  border: Border.all(color: _kBorder),
                                ),
                                child: Text(
                                  '${i + 1}. ${words[i]}',
                                  style: const TextStyle(
                                    fontSize: 14.5,
                                    fontWeight: FontWeight.w600,
                                  ),
                                ),
                              ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 14),
                    CheckboxListTile(
                      contentPadding: EdgeInsets.zero,
                      controlAffinity: ListTileControlAffinity.leading,
                      value: _writtenDown,
                      onChanged: (v) =>
                          setState(() => _writtenDown = v ?? false),
                      title: const Text(
                        'I have written the 24 words down and stored them '
                        'safely',
                        style: TextStyle(fontSize: 14.5),
                      ),
                    ),
                    const SizedBox(height: 10),
                    FilledButton(
                      onPressed: _writtenDown
                          ? () => setState(() => _verifying = true)
                          : null,
                      child: const Text('Verify my copy'),
                    ),
                  ] else ...[
                    const Text(
                      'Type these words from your written copy to confirm '
                      'it is correct:',
                      style: TextStyle(fontSize: 14.5, height: 1.45),
                    ),
                    const SizedBox(height: 14),
                    for (final i in _checkIndices) ...[
                      TextField(
                        controller: _checkControllers[i],
                        autocorrect: false,
                        enableSuggestions: false,
                        textCapitalization: TextCapitalization.none,
                        decoration: InputDecoration(
                          labelText: 'Word ${i + 1}',
                          filled: true,
                          fillColor: _kSurface,
                          border: OutlineInputBorder(
                            borderRadius: BorderRadius.circular(14),
                            borderSide: const BorderSide(color: _kBorder),
                          ),
                        ),
                      ),
                      const SizedBox(height: 12),
                    ],
                    if (_error != null) ...[
                      Text(
                        _error!,
                        style: const TextStyle(color: _kDanger, fontSize: 14),
                      ),
                      const SizedBox(height: 12),
                    ],
                    FilledButton(
                      onPressed: _busy ? null : _confirm,
                      child: Text(_busy ? 'Saving...' : 'Confirm recovery key'),
                    ),
                    TextButton(
                      onPressed: _busy
                          ? null
                          : () => setState(() {
                              _verifying = false;
                              _error = null;
                            }),
                      child: const Text('Show the words again'),
                    ),
                  ],
                  if (_error != null && !_verifying) ...[
                    const SizedBox(height: 12),
                    Text(
                      _error!,
                      textAlign: TextAlign.center,
                      style: const TextStyle(color: _kDanger, fontSize: 14),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Decoy vault setup: verify real PIN, then choose a different decoy PIN.
class DecoySetupScreen extends StatefulWidget {
  final VaultChannel vault;
  const DecoySetupScreen({super.key, required this.vault});

  @override
  State<DecoySetupScreen> createState() => _DecoySetupScreenState();
}

class _DecoySetupScreenState extends State<DecoySetupScreen> {
  String? _realPin;
  String? _decoyPin;
  String? _error;
  bool _busy = false;
  int _reset = 0;

  String get _title => _realPin == null
      ? 'Enter your real PIN'
      : _decoyPin == null
      ? 'Choose a decoy PIN'
      : 'Enter the decoy PIN again';

  Future<void> _onPin(String pin) async {
    if (_realPin == null) {
      setState(() {
        _realPin = pin;
        _error = null;
        _reset++;
      });
      return;
    }
    if (_decoyPin == null) {
      if (pin == _realPin) {
        setState(() {
          _error = 'The decoy PIN must be different from your real PIN.';
          _reset++;
        });
        return;
      }
      setState(() {
        _decoyPin = pin;
        _error = null;
        _reset++;
      });
      return;
    }
    if (pin != _decoyPin) {
      setState(() {
        _decoyPin = null;
        _error = 'Decoy PINs do not match, try again';
        _reset++;
      });
      return;
    }
    setState(() => _busy = true);
    try {
      final status = await widget.vault.setupDecoy(_realPin!, pin);
      if (!mounted) return;
      switch (status) {
        case 'ok':
          Navigator.pop(context, true);
        case 'wrong':
          setState(() {
            _realPin = null;
            _decoyPin = null;
            _error = 'Your real PIN was wrong. Start again.';
            _reset++;
          });
        case 'same':
          setState(() {
            _decoyPin = null;
            _error = 'The decoy PIN must be different from your real PIN.';
            _reset++;
          });
        case 'exists':
          Navigator.pop(context, true);
        default:
          setState(() {
            _error = 'Could not set up the decoy vault, try again.';
            _reset++;
          });
      }
    } catch (_) {
      if (mounted) {
        setState(() {
          _error = 'Could not set up the decoy vault, try again.';
          _reset++;
        });
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Decoy vault')),
      body: _GradientBackground(
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
            child: Column(
              children: [
                const Icon(
                  Icons.visibility_off_outlined,
                  color: _kAccent,
                  size: 40,
                ),
                const SizedBox(height: 14),
                const Text(
                  'A second PIN opens a separate vault with its own '
                  'files and albums. Put a few harmless photos in it: '
                  'if someone makes you unlock Aaral, give the decoy '
                  'PIN and your real vault stays hidden.\n\n'
                  'Fingerprint always opens the real vault, never the '
                  'decoy. The decoy is not included in backups.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: _kMuted, fontSize: 14, height: 1.5),
                ),
                PinPad(
                  key: ValueKey('decoy-$_reset'),
                  title: _title,
                  errorText: _error,
                  enabled: !_busy,
                  busy: _busy,
                  onComplete: _onPin,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
