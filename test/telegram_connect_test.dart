import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';

// v0.6.3 regression: on the user's phone "Checking Telegram
// connection..." stuck forever and Continue login did nothing
// visible. Root cause was native (blocking send on TDLib's update
// thread + single executor queue); these tests pin the UI side:
// a timed-out/unknown check is a plain error with a way forward,
// never eternal "Checking...", and every long action shows
// progress immediately and always closes it.

void main() {
  group('telegramStageMessage timeout handling', () {
    test('timeout is an error with Retry/Continue, not Checking', () {
      final msg = telegramStageMessage('timeout');
      expect(msg, isNot(contains('Checking')));
      expect(msg, contains('Retry'));
      expect(msg, contains('Continue login'));
    });

    test('timeout carries the native reason when given', () {
      expect(
        telegramStageMessage(
          'timeout',
          error: 'Telegram did not respond in time.',
        ),
        contains('did not respond in time'),
      );
    });

    test('unknown stage is an error, not eternal Checking', () {
      final msg = telegramStageMessage('somethingNew');
      expect(msg, isNot(contains('Checking')));
      expect(msg, contains('Retry'));
    });

    test('starting still says Checking while polling', () {
      expect(telegramStageMessage('starting'), contains('Checking'));
      expect(telegramStageMessage(null), contains('Checking'));
    });
  });

  group('showProgressWhile', () {
    testWidgets('shows progress immediately and closes after', (tester) async {
      late BuildContext ctx;
      await tester.pumpWidget(
        MaterialApp(
          home: Builder(
            builder: (context) {
              ctx = context;
              return const Scaffold(body: Text('home'));
            },
          ),
        ),
      );
      final gate = Completer<String>();
      final future = showProgressWhile(
        ctx,
        'Connecting to Telegram...',
        () => gate.future,
      );
      await tester.pump();
      expect(find.text('Connecting to Telegram...'), findsOneWidget);
      expect(find.byType(CircularProgressIndicator), findsOneWidget);
      gate.complete('waitPhone');
      expect(await future, 'waitPhone');
      await tester.pumpAndSettle();
      expect(find.text('Connecting to Telegram...'), findsNothing);
    });

    testWidgets('closes progress even when the task throws', (tester) async {
      late BuildContext ctx;
      await tester.pumpWidget(
        MaterialApp(
          home: Builder(
            builder: (context) {
              ctx = context;
              return const Scaffold(body: Text('home'));
            },
          ),
        ),
      );
      await expectLater(
        showProgressWhile<void>(ctx, 'Working...', () async {
          throw StateError('boom');
        }),
        throwsStateError,
      );
      await tester.pumpAndSettle();
      expect(find.text('Working...'), findsNothing);
    });
  });
}
