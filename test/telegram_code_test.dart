import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';

// v0.6.4 regression: the login-code screen only said "Enter the
// login code Telegram sent you" — no word on where it was sent
// (Telegram app chat vs SMS vs call), no Resend button, and no way
// to correct a wrong number. The native side now reports TDLib's
// codeInfo; these tests pin the wording and the dialog behaviour.

void main() {
  group('telegramCodeDeliveryMessage', () {
    test('telegramMessage names the official chat, not SMS', () {
      final msg = telegramCodeDeliveryMessage(
        type: 'telegramMessage',
        phone: '+8801712345678',
        length: 5,
      );
      expect(msg, contains('5-digit'));
      expect(msg, contains('+8801712345678'));
      expect(msg, contains('official "Telegram" chat'));
      expect(msg, contains('not an SMS'));
    });

    test('sms and call say so plainly', () {
      expect(
        telegramCodeDeliveryMessage(type: 'sms', phone: '+8801'),
        contains('by SMS'),
      );
      expect(
        telegramCodeDeliveryMessage(type: 'call', phone: '+8801'),
        contains('calling'),
      );
    });

    test('unknown type never guesses one place', () {
      final msg = telegramCodeDeliveryMessage(type: null);
      expect(msg, contains('Telegram app'));
      expect(msg, contains('SMS'));
    });
  });

  group('telegramResendLabel / formatWaitDuration', () {
    test('next method is named on the button', () {
      expect(telegramResendLabel('sms'), 'Resend code via SMS');
      expect(telegramResendLabel('call'), 'Resend code by phone call');
      expect(telegramResendLabel(null), 'Resend code');
    });

    test('waits read as plain English', () {
      expect(formatWaitDuration(45), '45 seconds');
      expect(formatWaitDuration(60), '1 minute');
      expect(formatWaitDuration(125), '2 minutes 5 seconds');
      expect(formatWaitDuration(3600), '1 hour');
      expect(formatWaitDuration(0), '0 seconds');
    });

    test('stage message carries the delivery place', () {
      final msg = telegramStageMessage(
        'waitCode',
        codeType: 'sms',
        codePhone: '+8801712345678',
      );
      expect(msg, contains('by SMS'));
      expect(msg, contains('Continue login'));
    });
  });

  group('TelegramCodeDialog', () {
    Future<void> pumpDialog(
      WidgetTester tester, {
      required Map<String, dynamic> info,
      TelegramLoginAction? onSubmit,
      TelegramLoginStep? onResend,
      TelegramLoginStep? onStartOver,
    }) async {
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: TelegramCodeDialog(
              info: info,
              onSubmitCode: onSubmit ?? (_) async => {'status': 'waitPassword'},
              onResend: onResend ?? () async => {'status': 'waitCode'},
              onStartOver: onStartOver ?? () async => {'status': 'waitPhone'},
            ),
          ),
        ),
      );
      await tester.pump();
    }

    testWidgets('shows where the code went and a countdown resend', (
      tester,
    ) async {
      await pumpDialog(
        tester,
        info: {
          'status': 'waitCode',
          'codeType': 'telegramMessage',
          'codeNextType': 'sms',
          'codePhone': '+8801712345678',
          'codeLength': 5,
          'codeTimeoutSec': 90,
        },
      );
      expect(find.textContaining('official "Telegram" chat'), findsOneWidget);
      expect(find.textContaining('Resend code in 1 minute'), findsOneWidget);
      expect(find.text('Wrong number? Start over'), findsOneWidget);
      final resend = tester.widget<OutlinedButton>(
        find.widgetWithText(
          OutlinedButton,
          'Resend code in 1 minute 30 seconds',
        ),
      );
      expect(resend.onPressed, isNull, reason: 'countdown not finished');
    });

    testWidgets('resend via SMS updates delivery and notice', (tester) async {
      var resends = 0;
      await pumpDialog(
        tester,
        info: {
          'status': 'waitCode',
          'codeType': 'telegramMessage',
          'codeNextType': 'sms',
          'codePhone': '+8801712345678',
          'codeLength': 5,
          'codeTimeoutSec': 0,
        },
        onResend: () async {
          resends++;
          return {
            'status': 'waitCode',
            'codeType': 'sms',
            'codeNextType': 'call',
            'codePhone': '+8801712345678',
            'codeLength': 5,
            'codeTimeoutSec': 120,
          };
        },
      );
      expect(find.text('Resend code via SMS'), findsOneWidget);
      await tester.tap(find.text('Resend code via SMS'));
      await tester.pump();
      await tester.pump();
      expect(resends, 1);
      expect(find.textContaining('A new code was requested'), findsOneWidget);
      expect(find.textContaining('by SMS'), findsWidgets);
      expect(find.textContaining('Resend code in 2 minutes'), findsOneWidget);
    });

    testWidgets('wrong code error stays inside the dialog', (tester) async {
      await pumpDialog(
        tester,
        info: {
          'status': 'waitCode',
          'codeType': 'sms',
          'codeNextType': null,
          'codePhone': '+8801712345678',
          'codeLength': 5,
          'codeTimeoutSec': 0,
        },
        onSubmit: (_) async => {
          'status': 'waitCode',
          'codeType': 'sms',
          'codeTimeoutSec': 0,
          'error': 'Wrong code. Check the newest code.',
        },
      );
      await tester.enterText(find.byType(TextField), '12345');
      await tester.tap(find.text('Continue'));
      await tester.pump();
      await tester.pump();
      expect(find.textContaining('Wrong code'), findsOneWidget);
      expect(find.byType(TelegramCodeDialog), findsOneWidget);
    });

    testWidgets('empty code is explained, not submitted', (tester) async {
      var submitted = false;
      await pumpDialog(
        tester,
        info: {'status': 'waitCode', 'codeType': 'sms', 'codeTimeoutSec': 0},
        onSubmit: (_) async {
          submitted = true;
          return {'status': 'ok'};
        },
      );
      await tester.tap(find.text('Continue'));
      await tester.pump();
      expect(submitted, isFalse);
      expect(find.text('Enter the login code first.'), findsOneWidget);
    });
  });

  group('TelegramPasswordDialog', () {
    testWidgets('shows hint, recovery pattern and start over', (tester) async {
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: TelegramPasswordDialog(
              info: const {
                'status': 'waitPassword',
                'passwordHint': 'my first school',
                'passwordRecoveryPattern': 'r***l@example.com',
              },
              onSubmitPassword: (_) async => {'status': 'ok'},
              onStartOver: () async => {'status': 'waitPhone'},
            ),
          ),
        ),
      );
      await tester.pump();
      expect(
        find.textContaining('Password hint: my first school'),
        findsOneWidget,
      );
      expect(find.textContaining('r***l@example.com'), findsOneWidget);
      expect(find.text('Wrong account? Start over'), findsOneWidget);
      expect(find.textContaining('not your Aaral PIN'), findsOneWidget);
    });
  });
}
