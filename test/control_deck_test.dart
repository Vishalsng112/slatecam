import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/pigeon/slatecam.g.dart';
import 'package:slatecam/src/ui/control_deck.dart';
import 'package:slatecam/src/ui/painters.dart';
import 'package:slatecam/src/ui/ui_keys.dart';
import 'package:slatecam/src/ui/widgets.dart';

import 'support/camera_state_fixture.dart';

class _FakeHost implements SlateCamHostApi {
  @override
  dynamic noSuchMethod(Invocation invocation) => null;
}

class _LockHost extends _FakeHost {
  bool? aeLock;
  bool? focusLock;

  @override
  Future<void> setAeLock(bool locked) async => aeLock = locked;

  @override
  Future<void> setFocusLock(bool locked) async => focusLock = locked;
}

class _LutHost extends _FakeHost {
  String? monitorLut;

  @override
  Future<void> setMonitorLut(String lutId) async => monitorLut = lutId;
}

class _StorageHost extends _FakeHost {
  String? destination;

  @override
  Future<void> setStorageDestination(String id) async => destination = id;
}

class _FocusAreaHost extends _FakeHost {
  String? area;

  @override
  Future<void> setFocusAreaMode(String mode) async => area = mode;
}

ControlDeck _deck({
  VoidCallback? onClose,
  CameraState? state,
  bool showGuides = false,
  bool showHistogram = false,
  bool showWaveform = false,
  bool showLevel = false,
  ValueChanged<bool>? onLevelChanged,
  double monitorScale = 1.0,
  ValueChanged<double>? onMonitorScaleChanged,
  double monitorOpacity = 1.0,
  ValueChanged<double>? onMonitorOpacityChanged,
  GuideType guideType = GuideType.thirds,
  ValueChanged<GuideType>? onGuideTypeChanged,
  SlateCamHostApi? host,
}) {
  return ControlDeck(
    state: state ?? cameraStateFixture(),
    host: host ?? _FakeHost(),
    onClose: onClose ?? () {},
    onCloseCamera: () {},
    onOpenClips: () {},
    showGuides: showGuides,
    onGuidesChanged: (_) {},
    guideType: guideType,
    onGuideTypeChanged: onGuideTypeChanged ?? (_) {},
    showHistogram: showHistogram,
    monitorScale: monitorScale,
    onMonitorScaleChanged: onMonitorScaleChanged ?? (_) {},
    monitorOpacity: monitorOpacity,
    onMonitorOpacityChanged: onMonitorOpacityChanged ?? (_) {},
    onHistogramChanged: (_) {},
    showWaveform: showWaveform,
    onWaveformChanged: (_) {},
    showLevel: showLevel,
    onLevelChanged: onLevelChanged ?? (_) {},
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
    expect(find.text('Colour space BT.709 · limited range'), findsOneWidget);
    expect(find.text('Shutter speed'), findsOneWidget);
    expect(find.text('SHUTTER ANGLE'), findsOneWidget);
    expect(find.textContaining('Shutter limit'), findsOneWidget);
    expect(find.text('CAF'), findsOneWidget);
    expect(find.text('AF sensitivity'), findsNothing);
    expect(find.text('AF speed'), findsNothing);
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

  testWidgets('AE and focus locks toggle through the host', (tester) async {
    final host = _LockHost();
    final state = cameraStateFixture();
    await _pumpDeck(tester, _deck(state: state, host: host));

    await tester.tap(find.text('AE-L'));
    await tester.pump();
    expect(host.aeLock, isTrue);

    await tester.tap(find.text('AF-L'));
    await tester.pump();
    expect(host.focusLock, isTrue);

    state.aeLocked = true;
    state.focusLocked = true;
    await _pumpDeck(tester, _deck(state: state, host: host));
    expect(find.textContaining('Lens frozen at'), findsOneWidget);

    await tester.tap(find.text('AE-L'));
    await tester.pump();
    expect(host.aeLock, isFalse);

    await tester.tap(find.text('AF-L'));
    await tester.pump();
    expect(host.focusLock, isFalse);
  });

  testWidgets('locks are disabled when the camera cannot hold them', (
    tester,
  ) async {
    final host = _LockHost();
    final state = cameraStateFixture();
    state.aeLockAvailable = false;
    state.focusLockAvailable = false;
    await _pumpDeck(tester, _deck(state: state, host: host));

    await tester.tap(find.text('AE-L'));
    await tester.tap(find.text('AF-L'));
    await tester.pump();
    expect(host.aeLock, isNull);
    expect(host.focusLock, isNull);
  });

  testWidgets('frame rates are grouped and high-speed is labelled', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.recordingModes.addAll([
      RecordingMode(
        id: '1920x1080@29.97/8-sdr-hevc',
        label: '1080p29.97',
        resolution: '1080',
        aspect: '16:9',
        width: 1920,
        height: 1080,
        fps: 30,
        fpsLabel: '29.97',
        ntsc: true,
        bitrate: 12000000,
        bitDepth: 8,
        codec: 'hevc',
        transfer: 'sdr',
        colorSpace: 'bt709',
        enabled: true,
        reason: '',
      ),
      RecordingMode(
        id: '1920x1080@60/8-sdr-hevc',
        label: '1080p60',
        resolution: '1080',
        aspect: '16:9',
        width: 1920,
        height: 1080,
        fps: 60,
        fpsLabel: '60',
        ntsc: false,
        bitrate: 24000000,
        bitDepth: 8,
        codec: 'hevc',
        transfer: 'sdr',
        colorSpace: 'bt709',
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
        fpsLabel: '120',
        ntsc: false,
        bitrate: 48000000,
        bitDepth: 8,
        codec: 'hevc',
        transfer: 'sdr',
        colorSpace: 'bt709',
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
    expect(find.text('23.976'), findsOneWidget);
    expect(find.text('29.97'), findsOneWidget);
    expect(find.text('59.94'), findsOneWidget);
    final enabledNtsc = tester.widget<ChoiceChip>(
      find.widgetWithText(ChoiceChip, '29.97'),
    );
    expect(enabledNtsc.onSelected, isNotNull);
    final disabledNtsc = tester.widget<ChoiceChip>(
      find.widgetWithText(ChoiceChip, '23.976'),
    );
    expect(disabledNtsc.onSelected, isNull);
  });

  testWidgets('recommended ten-bit profile is shown as an honest downgrade', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.tenBitRecommendedProfile = 'hdr10';
    await _pumpDeck(tester, _deck(state: state));

    expect(
      find.text('Device recommends HDR10 · SlateCam records HLG10 or SDR'),
      findsOneWidget,
    );
  });

  testWidgets('timelapse shows the interval and video-only note', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.timelapseIntervalMs = 2000;
    await _pumpDeck(tester, _deck(state: state));

    expect(
      find.text('Timelapse records video only; audio is off.'),
      findsOneWidget,
    );
    final chip = tester.widget<ChoiceChip>(
      find.widgetWithText(ChoiceChip, '2s'),
    );
    expect(chip.selected, isTrue);
  });

  testWidgets('focus pull shows marked points and start control', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.focusMode = 'manual';
    state.focusPullA = 1.0;
    state.focusPullB = 4.0;
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('FOCUS PULL'), findsOneWidget);
    expect(find.text('Start pull'), findsOneWidget);
    expect(find.text('A 1.00 D'), findsOneWidget);
    expect(find.text('B 4.00 D'), findsOneWidget);
  });

  testWidgets('blocked 10-bit states its gate reason', (tester) async {
    final state = cameraStateFixture();
    state.recordingMode = '1080p30-8-sdr-hevc';
    final index = state.recordingModes.indexWhere(
      (mode) => mode.id == '1080p30-10-sdr-hevc',
    );
    state.recordingModes[index].enabled = false;
    state.recordingModes[index].reason = '10-bit path not verified';
    final hlgIndex = state.recordingModes.indexWhere(
      (mode) => mode.id == '1080p30-10-hlg-hevc',
    );
    state.recordingModes[hlgIndex].enabled = false;
    state.recordingModes[hlgIndex].reason = '10-bit path not verified';
    await _pumpDeck(tester, _deck(state: state));

    expect(
      find.text('10-bit unavailable · 10-bit path not verified'),
      findsOneWidget,
    );
  });

  testWidgets('blocked HLG states the feature gate reason', (tester) async {
    final state = cameraStateFixture();
    state.hlgReason = 'HLG10 session failed';
    final index = state.recordingModes.indexWhere(
      (mode) => mode.id == '1080p30-10-hlg-hevc',
    );
    state.recordingModes[index].enabled = false;
    state.recordingModes[index].reason = 'HLG10 session failed';
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('HLG unavailable · HLG10 session failed'), findsOneWidget);
  });

  testWidgets('unsupported stabilization states a reason', (tester) async {
    final state = cameraStateFixture();
    state.oisSupported = false;
    state.stabilizationModes = const ['off', 'eis'];
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('OIS'), findsOneWidget);
    expect(find.byTooltip('This lens does not advertise OIS'), findsOneWidget);
  });

  testWidgets('storage destination lists volumes and reports free space', (
    tester,
  ) async {
    final host = _StorageHost();
    final state = cameraStateFixture();
    state.storageDestinations = [
      StorageDestination(
        id: 'external_primary',
        label: 'Internal',
        freeBytes: 200000000000,
        totalBytes: 512000000000,
        removable: false,
      ),
      StorageDestination(
        id: 'usb-1',
        label: 'USB drive',
        freeBytes: 64000000000,
        totalBytes: 128000000000,
        removable: true,
      ),
    ];
    await _pumpDeck(tester, _deck(state: state, host: host));

    expect(find.text('Recording to Internal · 186 GB free'), findsOneWidget);
    await tester.tap(find.text('USB drive'));
    await tester.pump();
    expect(host.destination, 'usb-1');
  });

  testWidgets('creative LUTs list and import on a look profile', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.profile = 'slatelook';
    state.creativeLut = 'lut:Warm';
    state.luts = const ['none', 'lut:Warm'];
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('CREATIVE LUT'), findsOneWidget);
    expect(find.text('Import .cube'), findsOneWidget);
    final warm = tester.widget<ChoiceChip>(
      find.byKey(UiKeys.chip('creative-lut', 'lut:Warm')),
    );
    expect(warm.selected, isTrue);
    expect(warm.onSelected, isNotNull);
  });

  testWidgets('creative LUTs are disabled under Standard', (tester) async {
    final state = cameraStateFixture();
    state.profile = 'standard';
    state.luts = const ['none', 'lut:Warm'];
    state.creativeLut = 'none';
    await _pumpDeck(tester, _deck(state: state));

    final warm = tester.widget<ChoiceChip>(
      find.byKey(UiKeys.chip('creative-lut', 'lut:Warm')),
    );
    expect(warm.onSelected, isNull);
    expect(find.textContaining('Pick a look profile'), findsOneWidget);
  });

  testWidgets('monitor LUT stays available under Standard', (tester) async {
    final host = _LutHost();
    final state = cameraStateFixture();
    state.profile = 'standard';
    state.luts = const ['none', 'lut:Warm'];
    state.creativeLut = 'none';
    state.monitorLut = 'lut:Warm';
    await _pumpDeck(tester, _deck(state: state, host: host));

    final warm = tester.widget<ChoiceChip>(
      find.byKey(UiKeys.chip('monitor-lut', 'lut:Warm')),
    );
    expect(warm.selected, isTrue);
    expect(warm.onSelected, isNotNull);
    expect(
      find.text('Preview only. The recording keeps the creative LUT.'),
      findsOneWidget,
    );

    await tester.tap(find.byKey(UiKeys.chip('monitor-lut', 'none')));
    await tester.pump();
    expect(host.monitorLut, 'none');
  });

  testWidgets('level toggle reflects the overlay and sensor support', (
    tester,
  ) async {
    final state = cameraStateFixture();
    await _pumpDeck(tester, _deck(state: state, showLevel: true));
    final on = tester.widget<FilterChip>(
      find.widgetWithText(FilterChip, 'Level'),
    );
    expect(on.selected, isTrue);
    expect(on.onSelected, isNotNull);

    state.levelSupported = false;
    await _pumpDeck(tester, _deck(state: state));
    final off = tester.widget<FilterChip>(
      find.widgetWithText(FilterChip, 'Level'),
    );
    expect(off.onSelected, isNull);
  });

  testWidgets('monitor size and opacity appear with a monitor', (tester) async {
    await _pumpDeck(tester, _deck(showHistogram: true));

    expect(find.text('Monitor size'), findsOneWidget);
    expect(find.text('Monitor opacity'), findsOneWidget);
    expect(find.byKey(UiKeys.monitorSize), findsOneWidget);
    expect(find.byKey(UiKeys.monitorOpacity), findsOneWidget);
  });

  testWidgets('guide type offers all four framings', (tester) async {
    var type = GuideType.thirds;
    await _pumpDeck(
      tester,
      _deck(showGuides: true, onGuideTypeChanged: (value) => type = value),
    );

    expect(find.text('Guide type'), findsOneWidget);
    await tester.ensureVisible(find.text('Safe'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Safe'));
    expect(type, GuideType.safeArea);
  });

  testWidgets('zebra threshold offers IRE presets', (tester) async {
    final state = cameraStateFixture();
    state.zebra = true;
    state.zebraThreshold = 0.9;
    await _pumpDeck(tester, _deck(state: state));

    expect(find.text('Zebra threshold'), findsOneWidget);
    final selected = tester.widget<ChoiceChip>(
      find.widgetWithText(ChoiceChip, '90'),
    );
    expect(selected.selected, isTrue);
    expect(find.widgetWithText(ChoiceChip, '70'), findsOneWidget);
    expect(find.widgetWithText(ChoiceChip, '100'), findsWidgets);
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

  testWidgets('focus area chips call the host for CAF', (tester) async {
    tester.view.physicalSize = const Size(1200, 2200);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final host = _FocusAreaHost();
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: _deck(host: host))),
    );
    await tester.scrollUntilVisible(
      find.text('Zone'),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Zone'));
    await tester.pump();
    expect(host.area, 'zone');
  });
}
