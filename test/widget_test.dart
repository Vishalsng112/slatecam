import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/main.dart';
import 'package:slatecam/src/ui/ui_keys.dart';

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
    expect(UiKeys.controls, const ValueKey('capture.controls'));
    expect(UiKeys.lens('2'), const ValueKey('capture.lens.2'));
    expect(UiKeys.card('recording'), const ValueKey('deck.card.recording'));
    expect(
      UiKeys.chip('hot-pixel', 'fast'),
      const ValueKey('deck.chip.hot-pixel.fast'),
    );
  });
}
