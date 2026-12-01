import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/main.dart';
import 'package:slatecam/src/ui/ui_keys.dart';
import 'package:slatecam/src/ui/widgets.dart';

void main() {
  testWidgets('launch surface renders with stable automation keys', (
    tester,
  ) async {
    await tester.pumpWidget(const SlateCamApp());

    expect(find.text('SLATECAM'), findsOneWidget);
    expect(find.text('Open-source cinema camera'), findsOneWidget);
    expect(find.byKey(UiKeys.launch), findsOneWidget);
    expect(find.byKey(UiKeys.launchOpen), findsOneWidget);
  });

  test('automation keys are namespaced and stable', () {
    expect(UiKeys.record, const ValueKey('capture.record'));
    expect(UiKeys.pause, const ValueKey('capture.pause'));
    expect(UiKeys.monitorSize, const ValueKey('capture.monitor.size'));
    expect(UiKeys.monitorOpacity, const ValueKey('capture.monitor.opacity'));
    expect(UiKeys.controls, const ValueKey('capture.controls'));
    expect(UiKeys.lens('2'), const ValueKey('capture.lens.2'));
    expect(UiKeys.shootCard, const ValueKey('capture.shoot.card'));
    expect(
      UiKeys.shootProfile('p1'),
      const ValueKey('capture.shoot.profile.p1'),
    );
    expect(
      UiKeys.reportPromptScan,
      const ValueKey('capture.report.prompt.scan'),
    );
    expect(UiKeys.reportRun, const ValueKey('deck.report.run'));
    expect(UiKeys.reportExport, const ValueKey('deck.report.export'));
    expect(UiKeys.card('recording'), const ValueKey('deck.card.recording'));
    expect(
      UiKeys.chip('hot-pixel', 'fast'),
      const ValueKey('deck.chip.hot-pixel.fast'),
    );
  });

  testWidgets('false colour legend lists the shader bands', (tester) async {
    await tester.pumpWidget(
      const MaterialApp(home: Scaffold(body: FalseColorLegend())),
    );
    expect(find.text('FALSE COLOUR · IRE'), findsOneWidget);
    expect(find.text('75+'), findsOneWidget);
  });

  testWidgets('swipe up detector opens on a vertical upward drag only', (
    tester,
  ) async {
    var opens = 0;
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Center(
            child: SizedBox(
              width: 240,
              height: 240,
              child: SwipeUpDetector(
                onSwipeUp: () => opens++,
                child: const ColoredBox(color: Colors.black),
              ),
            ),
          ),
        ),
      ),
    );

    await tester.drag(find.byType(SwipeUpDetector), const Offset(0, -120));
    await tester.pump();
    expect(opens, 1);

    await tester.drag(find.byType(SwipeUpDetector), const Offset(120, 0));
    await tester.pump();
    expect(opens, 1);

    await tester.drag(find.byType(SwipeUpDetector), const Offset(0, 120));
    await tester.pump();
    expect(opens, 1);
  });
}
