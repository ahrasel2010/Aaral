import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:aaral/main.dart';

// 1x1 transparent PNG.
final _png = base64Decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=',
);

VaultItem _photo(String id, String name) => VaultItem(
  id: id,
  name: name,
  mime: 'image/png',
  size: 100,
  addedAt: 0,
  hasThumb: false,
  albumId: null,
);

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(
          const MethodChannel('app.aaral.vault/channel'),
          (call) async => call.method == 'fileBytes' ? _png : null,
        );
  });

  testWidgets('swiping moves to the next and previous photo', (tester) async {
    final photos = [
      _photo('1', 'one.png'),
      _photo('2', 'two.png'),
      _photo('3', 'three.png'),
    ];
    await tester.pumpWidget(
      MaterialApp(
        home: ImageViewerScreen(
          vault: VaultChannel(),
          item: photos[0],
          siblings: photos,
          albums: const [],
          onChanged: () async {},
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('one.png'), findsOneWidget);
    expect(find.textContaining('1 / 3'), findsOneWidget);

    await tester.fling(find.byType(PageView), const Offset(-400, 0), 1000);
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
    expect(find.textContaining('2 / 3'), findsOneWidget);

    await tester.fling(find.byType(PageView), const Offset(-400, 0), 1000);
    await tester.pumpAndSettle();
    expect(find.text('three.png'), findsOneWidget);

    // At the last photo, swiping further stays put.
    await tester.fling(find.byType(PageView), const Offset(-400, 0), 1000);
    await tester.pumpAndSettle();
    expect(find.text('three.png'), findsOneWidget);

    await tester.fling(find.byType(PageView), const Offset(400, 0), 1000);
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
  });

  testWidgets('opens at the tapped photo within the grid order', (
    tester,
  ) async {
    final photos = [_photo('1', 'one.png'), _photo('2', 'two.png')];
    await tester.pumpWidget(
      MaterialApp(
        home: ImageViewerScreen(
          vault: VaultChannel(),
          item: photos[1],
          siblings: photos,
          albums: const [],
          onChanged: () async {},
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
    expect(find.textContaining('2 / 2'), findsOneWidget);
  });
}
