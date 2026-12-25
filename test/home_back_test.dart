import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';

// Home back behaviour (v0.6.6): back first clears a multi-selection,
// then returns to the Photos tab, and only then exits.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  VaultItem photo(String id, String name) => VaultItem(
    id: id,
    name: name,
    mime: 'image/png',
    size: 100,
    addedAt: 0,
    hasThumb: false,
    albumId: null,
  );

  Future<void> pumpHome(WidgetTester tester) async {
    // Phone-sized surface (the default 800x600 test surface overflows
    // the empty-state column, unrelated to back behaviour).
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 3;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(
      MaterialApp(
        home: HomeScreen(
          vault: VaultChannel(),
          items: [photo('1', 'one.png'), photo('2', 'two.png')],
          albums: const [],
          thumbCache: const {},
          settings: const VaultSettings(autoLockSec: 0, version: '0.6.6'),
          biometric: BiometricStatus.none,
          onLock: () {},
          onReload: () async {},
          onImport: ({String? albumId}) async {},
          onSettingsChanged: () async {},
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('back clears selection before anything else', (tester) async {
    await pumpHome(tester);
    await tester.longPress(find.text('one.png'));
    await tester.pumpAndSettle();
    expect(find.text('1 selected'), findsOneWidget);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('1 selected'), findsNothing);
    // Still on Home (Photos tab), not exited.
    expect(find.text('one.png'), findsOneWidget);
  });

  testWidgets('back from another tab returns to Photos', (tester) async {
    await pumpHome(tester);
    await tester.tap(find.text('Videos'));
    await tester.pumpAndSettle();
    expect(find.text('No videos yet'), findsOneWidget);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('one.png'), findsOneWidget);
    expect(find.text('No videos yet'), findsNothing);
  });

  testWidgets('selection in another tab: back clears it first', (tester) async {
    await pumpHome(tester);
    await tester.longPress(find.text('one.png'));
    await tester.pumpAndSettle();
    expect(find.text('1 selected'), findsOneWidget);
    // Move to Videos while Photos still has a selection.
    await tester.tap(find.text('Videos'));
    await tester.pumpAndSettle();

    // First back clears the selection (stays on Videos)...
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('No videos yet'), findsOneWidget);
    // ...second back returns to Photos, selection gone.
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('one.png'), findsOneWidget);
    expect(find.text('1 selected'), findsNothing);
  });
}
