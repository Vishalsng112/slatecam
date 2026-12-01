import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/ui/widgets.dart';

void main() {
  testWidgets('an opaque overlay claims vertical drags from the image surface', (
    tester,
  ) async {
    var opens = 0;
    var overlayDrags = 0;
    const previewKey = Key('preview-surface');
    const overlayKey = Key('zoom-overlay');

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Center(
            child: SizedBox(
              width: 300,
              height: 300,
              child: Stack(
                children: [
                  Positioned.fill(
                    child: SwipeUpDetector(
                      onSwipeUp: () => opens++,
                      child: GestureDetector(
                        behavior: HitTestBehavior.opaque,
                        child: Container(
                          key: previewKey,
                          color: Colors.black,
                        ),
                      ),
                    ),
                  ),
                  Positioned(
                    right: 0,
                    top: 0,
                    bottom: 0,
                    width: 80,
                    child: GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onVerticalDragUpdate: (_) => overlayDrags++,
                      child: Container(key: overlayKey, color: Colors.blue),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );

    await tester.drag(find.byKey(overlayKey), const Offset(0, -120));
    await tester.pump();

    expect(opens, 0, reason: 'the overlay must consume its own drag');
    expect(overlayDrags, greaterThan(0));

    await tester.drag(find.byKey(previewKey), const Offset(0, -120));
    await tester.pump();

    expect(opens, 1, reason: 'the bare image surface still opens the deck');
  });
}
