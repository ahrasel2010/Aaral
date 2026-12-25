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
          (call) async => call.method == 'getFileBytes' ? _png : null,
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

  Future<void> pumpViewer(WidgetTester tester) async {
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
  }

  // Regression (v0.6.6): on a real phone a fast swipe arrives as one
  // large first move event that jumps past pan slop. InteractiveViewer
  // claimed the arena on that move and the PageView never swiped, even
  // with panEnabled:false. tester.fling moves in small steps and did
  // not catch it, so drive the gesture by hand with big first moves.
  testWidgets('swipe with a big first move changes photo', (tester) async {
    await pumpViewer(tester);
    final center = tester.getCenter(find.byType(PageView));
    final g = await tester.startGesture(center);
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.up();
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
    expect(find.textContaining('2 / 3'), findsOneWidget);
  });

  testWidgets('zoomed: drag pans and does not swipe; unzoomed: swipe works', (
    tester,
  ) async {
    await pumpViewer(tester);
    final center = tester.getCenter(find.byType(PageView));
    // Double-tap to zoom in.
    await tester.tapAt(center);
    await tester.pump(const Duration(milliseconds: 80));
    await tester.tapAt(center);
    await tester.pumpAndSettle();
    final zoomedDx = tester.getTopLeft(find.byType(Image).first).dx;
    // One-finger drag while zoomed pans the photo, page stays.
    final g = await tester.startGesture(center);
    await g.moveBy(const Offset(-120, 0));
    await tester.pump();
    await g.moveBy(const Offset(-120, 0));
    await tester.pump();
    final pannedDx = tester.getTopLeft(find.byType(Image).first).dx;
    await g.up();
    await tester.pumpAndSettle();
    expect(find.text('one.png'), findsOneWidget);
    expect(pannedDx, lessThan(zoomedDx));
    // Double-tap back to normal size, then a big-move swipe works.
    await tester.tapAt(center);
    await tester.pump(const Duration(milliseconds: 80));
    await tester.tapAt(center);
    await tester.pumpAndSettle();
    final g2 = await tester.startGesture(center);
    await g2.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g2.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g2.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g2.up();
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
  });

  testWidgets('pinch zooms in and stays on the same photo', (tester) async {
    await pumpViewer(tester);
    final center = tester.getCenter(find.byType(PageView));
    final g1 = await tester.startGesture(center + const Offset(-40, 0));
    final g2 = await tester.startGesture(center + const Offset(40, 0));
    await g1.moveBy(const Offset(-80, 0));
    await tester.pump();
    await g2.moveBy(const Offset(80, 0));
    await tester.pump();
    await g1.moveBy(const Offset(-80, 0));
    await tester.pump();
    await g2.moveBy(const Offset(80, 0));
    await tester.pump();
    final transform = tester.widget<Transform>(
      find
          .ancestor(
            of: find.byType(Image).first,
            matching: find.byType(Transform),
          )
          .first,
    );
    final scale = transform.transform.getMaxScaleOnAxis();
    await g1.up();
    await g2.up();
    await tester.pumpAndSettle();
    expect(find.text('one.png'), findsOneWidget);
    expect(scale, greaterThan(1.5));
  });

  testWidgets('corrupt image shows a plain message and still swipes', (
    tester,
  ) async {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(
          const MethodChannel('app.aaral.vault/channel'),
          (call) async => call.method == 'getFileBytes'
              ? (call.arguments['id'] == '1'
                    ? Uint8List.fromList([1, 2, 3, 4])
                    : _png)
              : null,
        );
    await pumpViewer(tester);
    expect(find.text('This image could not be shown'), findsOneWidget);
    final center = tester.getCenter(find.byType(PageView));
    final g = await tester.startGesture(center);
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.moveBy(const Offset(-250, 0));
    await tester.pump();
    await g.up();
    await tester.pumpAndSettle();
    expect(find.text('two.png'), findsOneWidget);
  });
}
