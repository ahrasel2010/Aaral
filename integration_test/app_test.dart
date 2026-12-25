import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';

import 'package:aaral/main.dart';

// Basic on-device smoke test (v0.6.6), run on an emulator by
// .github/workflows/emulator-tests.yml (manual dispatch only).
// Assumes a fresh install (no vault yet): the app must start and
// reach the PIN setup screen. If you run this locally on a device
// that already has a vault, clear the app data first.
void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets('app starts and shows the PIN setup screen', (tester) async {
    await tester.pumpWidget(const AaralApp());
    // RootScreen asks the native side whether a vault exists, then
    // shows setup (fresh install) — give it time to settle.
    await tester.pumpAndSettle(const Duration(seconds: 1));

    expect(find.text('Create a 6-digit PIN'), findsOneWidget);
    expect(find.text('Restore from encrypted backup'), findsOneWidget);
  });
}
