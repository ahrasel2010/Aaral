import 'dart:convert';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';

// v0.6.1: Settings must say WHICH account is connected (Telegram
// photo/name/@username/phone, Drive email) or that login is not
// finished — entering api_id/api_hash alone is not connected.

void main() {
  group('telegramAccountHeadline', () {
    test('connected with a name says Connected as ...', () {
      expect(
        telegramAccountHeadline(
          configured: true,
          connected: true,
          name: 'AH Rasel',
        ),
        'Connected as AH Rasel',
      );
    });

    test('connected without a name yet still says connected', () {
      expect(
        telegramAccountHeadline(configured: true, connected: true),
        'Telegram connected',
      );
      expect(
        telegramAccountHeadline(configured: true, connected: true, name: '  '),
        'Telegram connected',
      );
    });

    test('api_id saved but login unfinished is NOT connected', () {
      expect(
        telegramAccountHeadline(configured: true, connected: false),
        'Not connected — login not finished',
      );
    });

    test('nothing saved is Not connected', () {
      expect(
        telegramAccountHeadline(configured: false, connected: false),
        'Not connected',
      );
    });
  });

  group('telegramAccountDetails', () {
    test('username and phone together', () {
      expect(
        telegramAccountDetails(username: 'ahrasel', phone: '+8801XXX'),
        '@ahrasel • +8801XXX',
      );
    });

    test('adds @ and + when missing', () {
      expect(
        telegramAccountDetails(username: '@ahrasel', phone: '8801XXX'),
        '@ahrasel • +8801XXX',
      );
    });

    test('username only / phone only / neither', () {
      expect(telegramAccountDetails(username: 'ahrasel'), '@ahrasel');
      expect(telegramAccountDetails(phone: '+8801XXX'), '+8801XXX');
      expect(telegramAccountDetails(), isNull);
      expect(telegramAccountDetails(username: '', phone: ' '), isNull);
    });
  });

  group('telegramStageMessage', () {
    test('checking while stage unknown', () {
      expect(telegramStageMessage(null), contains('Checking'));
      expect(telegramStageMessage('starting'), contains('Checking'));
    });

    test('ready names the account', () {
      expect(
        telegramStageMessage('ready', name: 'AH Rasel'),
        contains('logged in as AH Rasel'),
      );
      expect(telegramStageMessage('ready'), contains('logged in'));
    });

    test('each waiting step is spelled out', () {
      expect(
        telegramStageMessage('waitPhone'),
        allOf(contains('not finished'), contains('phone number')),
      );
      expect(
        telegramStageMessage('waitCode'),
        allOf(contains('not finished'), contains('login code')),
      );
      expect(
        telegramStageMessage('waitPassword'),
        allOf(contains('not finished'), contains('2FA')),
      );
    });

    test('not configured and error', () {
      expect(telegramStageMessage('notConfigured'), contains('Not connected'));
      expect(
        telegramStageMessage('error', error: 'api_id rejected'),
        contains('api_id rejected'),
      );
      expect(telegramStageMessage('error'), contains('Could not connect'));
    });

    test('needs-login stages', () {
      expect(telegramStageNeedsLogin('waitPhone'), isTrue);
      expect(telegramStageNeedsLogin('waitCode'), isTrue);
      expect(telegramStageNeedsLogin('waitPassword'), isTrue);
      expect(telegramStageNeedsLogin('ready'), isFalse);
      expect(telegramStageNeedsLogin(null), isFalse);
    });
  });

  group('driveAccountHeadline', () {
    test('connected shows the email', () {
      expect(
        driveAccountHeadline(connected: true, email: 'a@example.com'),
        'Connected as a@example.com',
      );
    });

    test('connected before email was learned', () {
      expect(driveAccountHeadline(connected: true), 'Google Drive connected');
    });

    test('not connected', () {
      expect(driveAccountHeadline(connected: false), 'Not connected');
      expect(
        driveAccountHeadline(connected: false, email: 'a@example.com'),
        'Not connected',
      );
    });
  });

  group('accountInitial', () {
    test('first letter of name, then username, then ?', () {
      expect(accountInitial('AH Rasel', 'ahrasel'), 'A');
      expect(accountInitial('rasel', null), 'R');
      expect(accountInitial(null, '@ahrasel'), 'A');
      expect(accountInitial(null, null), '?');
      expect(accountInitial(' ', ''), '?');
    });
  });

  group('TelegramAccountAvatar', () {
    testWidgets('no photo shows the first letter', (tester) async {
      await tester.pumpWidget(
        const MaterialApp(
          home: Scaffold(
            body: TelegramAccountAvatar(name: 'AH Rasel', username: 'ahrasel'),
          ),
        ),
      );
      expect(find.text('A'), findsOneWidget);
      expect(find.byType(CircleAvatar), findsOneWidget);
    });

    testWidgets('missing photo file falls back to the letter', (tester) async {
      await tester.pumpWidget(
        const MaterialApp(
          home: Scaffold(
            body: TelegramAccountAvatar(
              photoPath: '/no/such/profile.jpg',
              name: 'Rasel',
            ),
          ),
        ),
      );
      expect(find.text('R'), findsOneWidget);
    });

    testWidgets('cached photo file is used as the avatar image', (
      tester,
    ) async {
      // Sync IO only: testWidgets runs in a fake-async zone where
      // real async file futures would never complete.
      final dir = Directory.systemTemp.createTempSync('aaral-avatar');
      addTearDown(() => dir.deleteSync(recursive: true));
      final photo = File('${dir.path}/profile.jpg');
      // 1x1 transparent PNG; content type does not matter to FileImage.
      photo.writeAsBytesSync(
        base64Decode(
          'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=',
        ),
      );
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: TelegramAccountAvatar(photoPath: photo.path, name: 'AH'),
          ),
        ),
      );
      final avatar = tester.widget<CircleAvatar>(find.byType(CircleAvatar));
      expect(avatar.foregroundImage, isA<FileImage>());
      expect(find.text('A'), findsNothing);
    });
  });
}
