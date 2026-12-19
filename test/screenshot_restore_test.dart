import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';
import 'package:aaral/user_guide.dart';

// v0.6.2: "Block screenshots" switch (default ON, warning before
// turning off, PIN/recovery screens always blocked via
// SensitiveScreenGuard) and a findable Telegram restore (always
// visible button + step-by-step instructions before it starts).

void main() {
  group('screenshot switch defaults', () {
    test('VaultSettings defaults to blocking screenshots', () {
      const settings = VaultSettings(autoLockSec: 0, version: '0.6.2');
      expect(settings.blockScreenshots, isTrue);
      expect(settings.decoy, isFalse);
    });

    test('off-warning names the risks and the always-blocked screens', () {
      expect(screenshotOffWarningText, contains('private'));
      expect(screenshotOffWarningText, contains('Recent Apps preview'));
      expect(screenshotOffWarningText, contains('PIN screens'));
      expect(screenshotOffWarningText, contains('recovery key screen'));
      expect(screenshotOffWarningText, contains('always stay blocked'));
    });
  });

  group('SensitiveScreenGuard', () {
    late List<bool> reports;

    setUp(() {
      reports = [];
      SensitiveScreenGuard.debugReset();
      SensitiveScreenGuard.debugReporter = (sensitive) async {
        reports.add(sensitive);
      };
    });

    tearDown(() {
      SensitiveScreenGuard.debugReporter = null;
      SensitiveScreenGuard.debugReset();
    });

    Widget app(Widget child) => MaterialApp(home: Scaffold(body: child));

    testWidgets('reports sensitive on mount, clears after unmount', (
      tester,
    ) async {
      await tester.pumpWidget(
        app(const SensitiveScreenGuard(child: Text('pin'))),
      );
      expect(reports, [true]);

      await tester.pumpWidget(app(const Text('home')));
      // Release is delayed so a pop animation never flashes an
      // unblocked sensitive screen.
      expect(reports, [true]);
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true, false]);
    });

    testWidgets('nested guards report once and hold until both leave', (
      tester,
    ) async {
      await tester.pumpWidget(
        app(
          const SensitiveScreenGuard(
            child: SensitiveScreenGuard(child: Text('recovery')),
          ),
        ),
      );
      expect(reports, [true]);

      await tester.pumpWidget(
        app(const SensitiveScreenGuard(child: Text('recovery'))),
      );
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true]);

      await tester.pumpWidget(app(const Text('home')));
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true, false]);
    });

    testWidgets('quick remount (PinPad reset) never unblocks', (tester) async {
      await tester.pumpWidget(
        app(
          const SensitiveScreenGuard(
            key: ValueKey('pin-0'),
            child: Text('pin'),
          ),
        ),
      );
      await tester.pumpWidget(
        app(
          const SensitiveScreenGuard(
            key: ValueKey('pin-1'),
            child: Text('pin'),
          ),
        ),
      );
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true]);

      await tester.pumpWidget(app(const Text('home')));
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true, false]);
    });

    testWidgets('PinPad is guarded by itself', (tester) async {
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: SingleChildScrollView(
              child: PinPad(title: 'Enter PIN', onComplete: (_) {}),
            ),
          ),
        ),
      );
      expect(reports, [true]);

      await tester.pumpWidget(app(const Text('home')));
      await tester.pump(const Duration(milliseconds: 500));
      expect(reports, [true, false]);
    });
  });

  group('telegram restore steps', () {
    test('not connected: connect first, then the four steps', () {
      final text = telegramRestoreStepsText(
        connected: false,
        replacesExisting: true,
      );
      expect(text, contains('1. Connect Telegram'));
      expect(text, contains('2. Tap "Restore from Telegram"'));
      expect(text, contains('3. Enter your 24-word recovery key'));
      expect(text, contains('4. Aaral downloads the latest complete backup'));
      expect(text, contains('replaces the current vault'));
      expect(text, contains('cannot be undone'));
    });

    test('connected: step 1 marked done', () {
      final text = telegramRestoreStepsText(
        connected: true,
        replacesExisting: true,
      );
      expect(text, contains('done, your Telegram account is connected'));
      expect(text, contains('replaces the current vault'));
    });

    test('fresh install: no replace warning, still all steps', () {
      final text = telegramRestoreStepsText(
        connected: false,
        replacesExisting: false,
      );
      expect(text, isNot(contains('replaces the current vault')));
      expect(text, contains('becomes your vault on this phone'));
      expect(text, contains('24-word recovery key'));
    });

    testWidgets('dialog shows steps; Cancel refuses, Connect confirms', (
      tester,
    ) async {
      bool? result;
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: Builder(
              builder: (context) => FilledButton(
                onPressed: () async {
                  result = await showTelegramRestoreStepsDialog(
                    context,
                    connected: false,
                    replacesExisting: true,
                  );
                },
                child: const Text('open'),
              ),
            ),
          ),
        ),
      );

      await tester.tap(find.text('open'));
      await tester.pumpAndSettle();
      expect(find.text('Restore from Telegram'), findsOneWidget);
      expect(find.textContaining('1. Connect Telegram'), findsOneWidget);
      expect(find.textContaining('replaces the current vault'), findsOneWidget);

      await tester.tap(find.text('Cancel'));
      await tester.pumpAndSettle();
      expect(result, isFalse);

      await tester.tap(find.text('open'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Connect Telegram'));
      await tester.pumpAndSettle();
      expect(result, isTrue);
    });
  });

  group('user guide telegram restore', () {
    test('both languages carry the restore steps in the backup chapter', () {
      final en = guideChaptersEn
          .firstWhere((c) => c.title.contains('Telegram'))
          .body;
      expect(en, contains('Restore from Telegram, step by step'));
      expect(en, contains('always shown there, connected or not'));
      expect(en, contains('replaces the current vault'));

      final bn = guideChaptersBn
          .firstWhere((c) => c.body.contains('Telegram থেকে restore'))
          .body;
      expect(bn, contains('ধাপে ধাপে'));
      expect(bn, contains('বদলে যাবে'));
      expect(guideChaptersEn.length, guideChaptersBn.length);
    });
  });
}
