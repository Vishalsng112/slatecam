import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/pigeon/slatecam.g.dart';
import 'package:slatecam/src/ui/control_deck.dart';
import 'package:slatecam/src/ui/ui_keys.dart';
import 'package:slatecam/src/ui/widgets.dart';

import 'support/camera_state_fixture.dart';

class _FakeHost implements SlateCamHostApi {
  @override
  dynamic noSuchMethod(Invocation invocation) => null;
}

ControlDeck _deck({VoidCallback? onClose, CameraState? state}) {
  return ControlDeck(
    state: state ?? cameraStateFixture(),
    host: _FakeHost(),
    onClose: onClose ?? () {},
    onCloseCamera: () {},
    onOpenClips: () {},
    showGuides: false,
    onGuidesChanged: (_) {},
    showHistogram: false,
    onHistogramChanged: (_) {},
    showWaveform: false,
    onWaveformChanged: (_) {},
    telemetry: ValueNotifier<CameraTelemetry?>(null),
    audio: ValueNotifier<AudioTelemetry?>(null),
  );
}

Future<void> _pumpDeck(
  WidgetTester tester,
  ControlDeck deck, {
  Size size = const Size(500, 3200),
}) async {
  await tester.binding.setSurfaceSize(size);
  addTearDown(() => tester.binding.setSurfaceSize(null));
  await tester.pumpWidget(
    MaterialApp(
      home: Scaffold(
        body: Align(
          alignment: Alignment.topLeft,
          child: SizedBox(width: size.width, height: size.height, child: deck),
        ),
      ),
    ),
  );
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('deck cards follow the shooting workflow', (tester) async {
    await _pumpDeck(tester, _deck());

    final titles = tester
        .widgetList<DeckCard>(find.byType(DeckCard))
        .map((card) => card.title)
        .toList();

    expect(titles, [
      'Lenses & profiles',
      'Video format',
      'Exposure',
      'Focus & stabilization',
      'Audio input',
      'Look',
      'White balance',
      'Monitoring',
      'Image processing',
      'Diagnostics',
    ]);
  });

  testWidgets('deck uses the standard control terms', (tester) async {
    await _pumpDeck(tester, _deck());

    expect(find.text('VIDEO FORMAT'), findsOneWidget);
    expect(find.text('RECORDING MODE'), findsNothing);
    expect(find.text('Aspect ratio'), findsOneWidget);
    expect(find.text('Dynamic range'), findsOneWidget);
    expect(find.text('Shutter speed'), findsOneWidget);
    expect(find.text('SHUTTER ANGLE'), findsOneWidget);
    expect(find.textContaining('Shutter limit'), findsOneWidget);
    expect(find.text('SAF-C'), findsOneWidget);
    expect(find.text('SAF-C TUNING'), findsOneWidget);
    expect(find.text('AF sensitivity'), findsOneWidget);
    expect(find.text('AF speed'), findsOneWidget);
    expect(find.text('AUDIO INPUT'), findsOneWidget);
    expect(find.text('Gain'), findsOneWidget);
    expect(find.text('50 Hz'), findsOneWidget);
    expect(find.text('False color'), findsOneWidget);
    expect(find.text('Histogram'), findsOneWidget);
    expect(find.text('Waveform'), findsOneWidget);
    expect(find.text('SHADING CORRECTION'), findsOneWidget);
    expect(find.text('IMAGE PROCESSING'), findsOneWidget);
    expect(find.text('DIAGNOSTICS'), findsOneWidget);
    expect(find.text('Last clip'), findsNothing);
  });

  testWidgets('frame rates are grouped and high-speed is labelled', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.recordingModes.addAll([
      RecordingMode(
        id: '1920x1080@60/8-sdr-hevc',
        label: '1080p60',
        resolution: '1080',
        aspect: '16:9',
        width: 1920,
        height: 1080,
        fps: 60,
        bitrate: 24000000,
        bitDepth: 8,
        codec: 'hevc',
        transfer: 'sdr',
        enabled: true,
        reason: '',
      ),
      RecordingMode(
        id: '1920x1080@120/8-sdr-hevc',
        label: '1080p120',
        resolution: '1080',
        aspect: '16:9',
        width: 1920,
        height: 1080,
        fps: 120,
        bitrate: 48000000,
        bitDepth: 8,
        codec: 'hevc',
        transfer: 'sdr',
        enabled: true,
        reason: '',
      ),
    ]);
    state.recordingMode = '1920x1080@120/8-sdr-hevc';
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('60'), findsOneWidget);
    expect(find.text('120'), findsOneWidget);
    expect(find.textContaining('High-speed · 8-bit'), findsOneWidget);
    final unsupported240 = tester.widget<ChoiceChip>(
      find.widgetWithText(ChoiceChip, '240'),
    );
    expect(unsupported240.onSelected, isNull);
  });

  testWidgets('dragging a card body scrolls without closing the deck', (
    tester,
  ) async {
    var closes = 0;
    await _pumpDeck(tester, _deck(onClose: () => closes++));

    await tester.fling(
      find.byKey(UiKeys.card('recording')),
      const Offset(0, 220),
      1000,
    );
    await tester.pumpAndSettle();

    expect(closes, 0);
  });

  testWidgets('dragging the header closes the deck', (tester) async {
    var closes = 0;
    await _pumpDeck(tester, _deck(onClose: () => closes++));

    await tester.fling(
      find.byKey(UiKeys.sheetRecord),
      const Offset(0, 220),
      1000,
    );
    await tester.pumpAndSettle();

    expect(closes, 1);
  });
}
