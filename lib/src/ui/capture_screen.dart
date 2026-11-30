import 'dart:async' show Timer;

import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'control_deck.dart';
import 'painters.dart';
import 'playback_screen.dart';
import 'ui_keys.dart';
import 'ui_tokens.dart';
import 'widgets.dart';
import 'zoom_plugin.dart';

class CaptureScreen extends StatefulWidget {
  const CaptureScreen({super.key});

  @override
  State<CaptureScreen> createState() => _CaptureScreenState();
}

class _CaptureScreenState extends State<CaptureScreen>
    with WidgetsBindingObserver {
  final SlateCamHostApi _host = SlateCamHostApi();

  CameraState? _state;
  int? _textureId;
  bool _busy = false;
  String? _bridgeError;
  bool _permissionMissing = false;
  Timer? _autoOpenTimer;

  bool _sheetOpen = false;
  bool _showGuides = false;
  bool _showHistogram = false;
  bool _showWaveform = false;
  bool _sensorPreview = false;
  final ValueNotifier<CameraTelemetry?> _telemetry =
      ValueNotifier<CameraTelemetry?>(null);
  final ValueNotifier<AudioTelemetry?> _audio = ValueNotifier<AudioTelemetry?>(
    null,
  );

  /// The control sheet lives in a separate route, so it needs its own live
  /// state feed; the capture chrome keeps using [_state] plus setState.
  final _CameraStateNotifier _stateNotifier = _CameraStateNotifier(null);

  String? _lastClipPath;
  String? _lastError;
  bool _wasReportRunning = false;
  bool _reportPromptScheduled = false;
  bool _reportPromptOpen = false;
  bool _reportPromptHandled = false;
  String? _lastReportError;

  Offset? _focusReticle;
  Timer? _focusReticleTimer;
  double _scaleStartZoom = 1;
  bool _shootCardExpanded = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    SlateCamFlutterApi.setUp(_StateListener(_onState, _onTelemetry, _onAudio));
    _autoOpenTimer = Timer(const Duration(milliseconds: 600), _autoOpen);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _autoOpenTimer?.cancel();
    _focusReticleTimer?.cancel();
    _telemetry.dispose();
    _audio.dispose();
    _stateNotifier.dispose();
    super.dispose();
  }

  /// Android resets runtime permissions when app data is cleared, so a first
  /// launch (or a reinstall) must not try to open the camera before the user
  /// has answered the prompt. Opening early throws a SecurityException and
  /// leaves nothing to recover with, so we ask first and retry on resume.
  Future<void> _autoOpen({bool prompt = true}) async {
    if (!mounted || _textureId != null || _busy) return;
    final probeMode = await _host.isProbeMode();
    if (!mounted) return;
    if (probeMode) {
      setState(() => _bridgeError = 'Probe running — preview disabled');
      return;
    }
    final granted = await _host.cameraPermissionGranted();
    if (!mounted) return;
    if (!granted) {
      if (prompt) await _host.requestCameraPermissions();
      if (!mounted) return;
      setState(() {
        _permissionMissing = true;
        _bridgeError = null;
      });
      return;
    }
    setState(() => _permissionMissing = false);
    await _openCamera();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // The permission prompt pauses and resumes the activity; re-checking here
    // is what makes the first-run flow recover after the user taps Allow.
    if (state == AppLifecycleState.resumed && _textureId == null && !_busy) {
      _autoOpen(prompt: false);
    }
    if (state == AppLifecycleState.resumed && _textureId != null) {
      // Permission can be granted from the system prompt/settings while the
      // camera stays open; re-enumerate inputs and retry the monitor.
      _host.refreshAudioInputs();
    }
  }

  void _onState(CameraState state) {
    if (!mounted) return;
    final wasReportRunning = _wasReportRunning;
    _wasReportRunning = state.deviceReportRunning;
    setState(() => _state = state);
    _stateNotifier.publish(state);
    _notifyClipAndError(state);
    _notifyReportState(state, wasReportRunning);
    _maybePromptForDeviceReport(state);
  }

  /// Merges the high-frequency readouts into the last full state. This keeps
  /// the live part of the UI updating without re-sending the heavy recording
  /// mode / profile / device lists on every analysis tick.
  void _onTelemetry(CameraTelemetry telemetry) {
    final state = _state;
    if (!mounted || state == null) return;
    final wasRecording = state.isRecording;
    final wasSeconds = state.recordingSeconds;
    state.iso = telemetry.iso;
    state.shutterNs = telemetry.shutterNs;
    state.shutterAngle = telemetry.shutterAngle;
    state.focusDiopters = telemetry.focusDiopters;
    state.whiteBalanceMode = telemetry.whiteBalanceMode;
    state.whiteBalanceKelvin = telemetry.whiteBalanceKelvin;
    state.whiteBalanceTint = telemetry.whiteBalanceTint;
    state.zoomRatio = telemetry.zoomRatio;
    state.isRecording = telemetry.isRecording;
    state.recordingSeconds = telemetry.recordingSeconds;
    state.clipPath = telemetry.clipPath;
    state.recordingError = telemetry.recordingError;
    state.frameRate = telemetry.frameRate;
    state.gyroSampleCount = telemetry.gyroSampleCount;
    state.exposureMode = telemetry.exposureMode;
    state.zebra = telemetry.zebra;
    state.falseColor = telemetry.falseColor;
    state.peaking = telemetry.peaking;
    state.peakingSensitivity = telemetry.peakingSensitivity;
    state.peakingStrength = telemetry.peakingStrength;
    state.tenBit = telemetry.tenBit;
    state.hlgAvailable = telemetry.hlgAvailable;
    state.hlgReason = telemetry.hlgReason;
    state.activePhysicalCameraId = telemetry.activePhysicalCameraId;
    state.histogram = telemetry.histogram;
    state.waveform = telemetry.waveform;
    state.waveformColumns = telemetry.waveformColumns;
    state.waveformBins = telemetry.waveformBins;
    _telemetry.value = telemetry;
    // The sheet only needs a rebuild when record state or the clock changes;
    // ISO/shutter/zoom already arrive through [_telemetry] builders.
    if (state.isRecording != wasRecording ||
        state.recordingSeconds != wasSeconds) {
      _stateNotifier.publish(state);
    }
    _notifyClipAndError(state);
  }

  /// The audio meter is deliberately separate from camera telemetry so the
  /// 10 Hz update only rebuilds the meter, not the console or the viewfinder.
  void _onAudio(AudioTelemetry audio) {
    if (!mounted) return;
    _audio.value = audio;
  }

  void _notifyClipAndError(CameraState state) {
    if (state.clipPath != null && state.clipPath != _lastClipPath) {
      _lastClipPath = state.clipPath;
      _showSnack('Saved clip: ${state.clipPath}', UiTokens.success);
    }
    final error = state.recordingError ?? state.error;
    if (error != null && error != _lastError) {
      _lastError = error;
      _showSnack(_openErrorMessage(error), UiTokens.danger);
    }
  }

  void _notifyReportState(CameraState state, bool wasRunning) {
    if (state.deviceReportRunning) return;
    if (wasRunning) {
      if (state.deviceReportReady) {
        _showSnack(
          'Device scan complete · ${state.lensSetLenses.length} lenses found',
          UiTokens.success,
        );
      }
    }
    final error = state.deviceReportError;
    if (error != null && error != _lastReportError) {
      _lastReportError = error;
      _showSnack('Device scan failed: $error', UiTokens.danger);
    } else if (error == null) {
      _lastReportError = null;
    }
  }

  /// First-run setup: a device that has never been probed gets one explicit
  /// Scan/Skip prompt. Skipping is remembered so the prompt never nags.
  void _maybePromptForDeviceReport(CameraState state) {
    if (!mounted || _reportPromptScheduled || _reportPromptOpen) return;
    if (_reportPromptHandled || _sheetOpen) return;
    if (_textureId == null || !state.isOpen) return;
    if (state.deviceReportReady ||
        state.deviceReportPromptDismissed ||
        state.deviceReportRunning ||
        state.isRecording) {
      return;
    }
    _reportPromptScheduled = true;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      _reportPromptScheduled = false;
      _showDeviceReportPrompt();
    });
  }

  Future<void> _showDeviceReportPrompt() async {
    if (!mounted || _reportPromptOpen) return;
    _reportPromptOpen = true;
    final scan = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (dialogContext) => AlertDialog(
        key: UiKeys.reportPrompt,
        icon: const Icon(Icons.analytics_outlined, color: UiTokens.info),
        title: const Text('Prepare this device'),
        content: const Text(
          'SlateCam scans this device once to unlock lens sets, shoot profiles '
          'and verified 10-bit recording.\n\nThe scan runs locally and takes '
          'about a minute. The camera is briefly unavailable. Nothing is '
          'uploaded.',
        ),
        actions: [
          TextButton(
            key: UiKeys.reportPromptSkip,
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Skip for now'),
          ),
          FilledButton.icon(
            key: UiKeys.reportPromptScan,
            onPressed: () => Navigator.of(dialogContext).pop(true),
            icon: const Icon(Icons.analytics_outlined, size: 16),
            label: const Text('Scan device'),
          ),
        ],
      ),
    );
    _reportPromptOpen = false;
    _reportPromptHandled = true;
    if (!mounted) return;
    if (scan == true) {
      await _host.runDeviceReport();
    } else {
      await _host.dismissDeviceReportPrompt();
    }
  }

  void _showSnack(String message, Color color) {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final messenger = ScaffoldMessenger.maybeOf(context);
      messenger?.showSnackBar(
        SnackBar(
          content: Text(message, style: TextStyle(color: color)),
          backgroundColor: UiTokens.surfaceRaised,
          behavior: SnackBarBehavior.floating,
          duration: const Duration(seconds: 4),
        ),
      );
    });
  }

  Future<void> _openCamera() async {
    setState(() {
      _busy = true;
      _bridgeError = null;
    });
    try {
      final id = await _host.openCamera();
      if (!mounted) return;
      setState(() {
        _textureId = id;
        _permissionMissing = false;
      });
      final snapshot = _state;
      if (snapshot != null) _maybePromptForDeviceReport(snapshot);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _bridgeError = _openErrorMessage(error);
        _permissionMissing = _isPermissionError(error);
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  bool _isPermissionError(Object error) =>
      '$error'.toLowerCase().contains('permission');

  String _openErrorMessage(Object error) {
    if (_isPermissionError(error)) {
      return 'SlateCam needs camera access to show the viewfinder.';
    }
    return '$error';
  }

  Future<void> _closeCamera() async {
    await _host.closeCamera();
    if (!mounted) return;
    setState(() => _textureId = null);
  }

  Future<void> _openControls() async {
    if (_sheetOpen || !mounted) return;
    setState(() => _sheetOpen = true);
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: false,
      backgroundColor: Colors.transparent,
      barrierColor: Colors.transparent,
      builder: (sheetContext) {
        final height =
            MediaQuery.sizeOf(sheetContext).height * (portrait ? 0.68 : 0.74);
        return Column(
          children: [
            // The exposed viewfinder above the sheet closes the sheet on a
            // downward swipe or a tap, so the same slide works everywhere.
            Expanded(
              child: GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTap: () => Navigator.of(sheetContext).maybePop(),
                onVerticalDragEnd: (details) {
                  if ((details.primaryVelocity ?? 0) > 180) {
                    Navigator.of(sheetContext).maybePop();
                  }
                },
                child: const SizedBox.expand(),
              ),
            ),
            SizedBox(
              height: height,
              child: ValueListenableBuilder<CameraState?>(
                valueListenable: _stateNotifier,
                builder: (context, liveState, _) {
                  final snapshot = liveState ?? _state;
                  if (snapshot == null) return const SizedBox.shrink();
                  return ControlDeck(
                    state: snapshot,
                    host: _host,
                    onClose: () => Navigator.of(sheetContext).maybePop(),
                    onCloseCamera: () {
                      Navigator.of(sheetContext).maybePop();
                      _closeCamera();
                    },
                    onOpenClips: () {
                      Navigator.of(sheetContext).maybePop();
                      _openClips();
                    },
                    showGuides: _showGuides,
                    onGuidesChanged: (value) =>
                        setState(() => _showGuides = value),
                    showHistogram: _showHistogram,
                    onHistogramChanged: (value) {
                      setState(() => _showHistogram = value);
                      _host.setAnalysisOverlayVisible(value || _showWaveform);
                    },
                    showWaveform: _showWaveform,
                    onWaveformChanged: (value) {
                      setState(() => _showWaveform = value);
                      _host.setAnalysisOverlayVisible(value || _showHistogram);
                    },
                    telemetry: _telemetry,
                    audio: _audio,
                  );
                },
              ),
            ),
          ],
        );
      },
    );
    if (mounted) setState(() => _sheetOpen = false);
    final snapshot = _state;
    if (snapshot != null) _maybePromptForDeviceReport(snapshot);
  }

  Future<void> _openClips() async {
    if (_state?.isRecording ?? false) {
      _showSnack('Stop recording before opening clips.', UiTokens.danger);
      return;
    }
    if (_textureId != null) {
      await _closeCamera();
    }
    if (!mounted) return;
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (context) => PlaybackScreen(host: _host),
      ),
    );
    if (mounted) _autoOpen(prompt: false);
  }

  @override
  Widget build(BuildContext context) {
    final state = _state;
    final live = state != null && state.isOpen && _textureId != null;
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    Widget preview = live ? _previewView(state) : const SizedBox.shrink();
    if (live && portrait) {
      // Portrait anchors the viewfinder to the top, just below the status bar,
      // and keeps the bottom band for the lens row and capture bar. The top
      // readouts float over the image instead of reserving a black band.
      preview = Padding(
        padding: EdgeInsets.only(
          top: MediaQuery.paddingOf(context).top,
          bottom: 196,
        ),
        child: preview,
      );
    }
    return Scaffold(
      backgroundColor: UiTokens.background,
      body: Semantics(
        container: true,
        label: 'SlateCam camera',
        child: Stack(
          key: UiKeys.capture,
          fit: StackFit.expand,
          children: [
            if (!live)
              _launchView()
            else ...[
              preview,
              const _EdgeScrim(edge: _ScrimEdge.top),
              if (!_sheetOpen) const _EdgeScrim(edge: _ScrimEdge.bottom),
              SafeArea(
                minimum: const EdgeInsets.fromLTRB(10, 8, 10, 0),
                child: Align(
                  alignment: Alignment.topCenter,
                  child: ConstrainedBox(
                    constraints: const BoxConstraints(maxWidth: 760),
                    child: _topChrome(state),
                  ),
                ),
              ),
              if (!_sheetOpen)
                SafeArea(
                  top: false,
                  minimum: const EdgeInsets.fromLTRB(10, 0, 10, 8),
                  child: Align(
                    alignment: Alignment.bottomCenter,
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 640),
                      child: _bottomChrome(state),
                    ),
                  ),
                ),
            ],
            if ((state?.deviceReportRunning ?? false)) _reportScanOverlay(),
          ],
        ),
      ),
    );
  }

  Widget _reportScanOverlay() {
    return Positioned.fill(
      key: UiKeys.reportScan,
      child: ColoredBox(
        color: UiTokens.background,
        child: SafeArea(
          child: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 360),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const SizedBox(
                    width: 42,
                    height: 42,
                    child: CircularProgressIndicator(strokeWidth: 3),
                  ),
                  const SizedBox(height: 20),
                  Text(
                    'Scanning this device',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    'Checking cameras, lenses and encoders. The camera is '
                    'briefly unavailable.\n\nThis stays on your device.',
                    textAlign: TextAlign.center,
                    style: Theme.of(context).textTheme.bodySmall
                        ?.copyWith(height: 1.4),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _launchView() {
    return ColoredBox(
      key: UiKeys.launch,
      color: UiTokens.background,
      child: Stack(
        children: [
          const Positioned.fill(
            child: DecoratedBox(
              decoration: BoxDecoration(
                gradient: RadialGradient(
                  center: Alignment(0.1, -0.4),
                  radius: 1.25,
                  colors: [Color(0xFF111823), UiTokens.background],
                ),
              ),
            ),
          ),
          Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(24),
              child: GlassSurface(
                radius: 32,
                blurred: false,
                padding: const EdgeInsets.fromLTRB(28, 28, 28, 24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      'SLATECAM',
                      style: Theme.of(context).textTheme.headlineMedium,
                    ),
                    const SizedBox(height: 8),
                    Text(
                      'Open-source cinema camera',
                      style: Theme.of(context).textTheme.bodyMedium
                          ?.copyWith(color: UiTokens.muted),
                    ),
                    const SizedBox(height: 28),
                    FilledButton.icon(
                      key: UiKeys.launchOpen,
                      onPressed: _busy
                          ? null
                          : () => _permissionMissing
                                ? _autoOpen()
                                : _openCamera(),
                      style: FilledButton.styleFrom(
                        minimumSize: const Size(220, 48),
                      ),
                      icon: _busy
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(strokeWidth: 2),
                            )
                          : Icon(
                              _permissionMissing
                                  ? Icons.lock_open_outlined
                                  : Icons.videocam_outlined,
                            ),
                      label: Text(
                        _busy
                            ? 'Opening…'
                            : _permissionMissing
                            ? 'Grant camera access'
                            : 'Open camera',
                      ),
                    ),
                    const SizedBox(height: 12),
                    Text(
                      'H.264 / H.265 · 8 / 10-bit · P / S / M exposure',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                    if (_permissionMissing) ...[
                      const SizedBox(height: 18),
                      Container(
                        constraints: const BoxConstraints(maxWidth: 440),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: UiTokens.surfaceRaised,
                          borderRadius: BorderRadius.circular(UiTokens.radius),
                          border: Border.all(color: UiTokens.muted),
                        ),
                        child: Text(
                          'Camera access is required to show the viewfinder. '
                          'If no prompt appears, allow Camera for SlateCam in '
                          'the system settings.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: UiTokens.muted),
                        ),
                      ),
                    ],
                    if (_bridgeError != null && !_permissionMissing) ...[
                      const SizedBox(height: 18),
                      Container(
                        constraints: const BoxConstraints(maxWidth: 440),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: UiTokens.danger.withValues(alpha: 0.1),
                          borderRadius: BorderRadius.circular(UiTokens.radius),
                          border: Border.all(
                            color: UiTokens.danger.withValues(alpha: 0.4),
                          ),
                        ),
                        child: Text(
                          _bridgeError!,
                          textAlign: TextAlign.center,
                          style: const TextStyle(color: UiTokens.danger),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  /// [Positioned] must be a direct child of [Stack]. Keeping the telemetry
  /// builders above the Stack made the parent-data update a release-only crash
  /// (`ParentData` cast to `StackParentData`): debug validates the ancestor and
  /// skips the update, release applies it and throws, which left the viewfinder
  /// unpainted. The builders therefore live inside the positioned widgets.
  Widget _previewView(CameraState state) {
    return ClipRect(
      key: UiKeys.preview,
      child: Stack(
        fit: StackFit.expand,
        children: [
          ColoredBox(color: Colors.black, child: _previewTexture(state)),
          if (!_sheetOpen && (_showHistogram || _showWaveform))
            _monitorCards(state),
          if (!_sheetOpen) _zoomControl(state),
          _recordingFrame(state),
        ],
      ),
    );
  }

  Widget _topChrome(CameraState state) {
    return Row(
      key: UiKeys.topBar,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Expanded(child: _formatCluster(state)),
        const SizedBox(width: 6),
        _rotationToggle(),
        const SizedBox(width: 6),
        _viewfinderQuality(state),
      ],
    );
  }

  /// Format, record state and live exposure readouts. Kept to the top-left so
  /// the centre of the viewfinder stays clear.
  Widget _formatCluster(CameraState state) {
    final portrait = state.previewQuarterTurns.isOdd;
    final outputWidth = portrait ? state.previewHeight : state.previewWidth;
    final outputHeight = portrait ? state.previewWidth : state.previewHeight;
    final matches = state.recordingModes.where(
      (candidate) => candidate.id == state.recordingMode,
    );
    final mode = matches.isEmpty ? null : matches.first;
    final codec = mode?.codec == 'avc' ? 'H.264' : 'H.265';
    final depth = mode == null
        ? ''
        : mode.bitDepth == 10
        ? ' · 10b ${mode.transfer == 'hlg' ? 'HLG' : 'SDR'}'
        : ' · 8b';
    final output =
        '$outputWidth×$outputHeight · ${state.frameRate}p · '
        '$codec$depth';
    final error = state.recordingError ?? state.error;
    return Column(
      key: UiKeys.formatPill,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 6,
          runSpacing: 6,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            StatusPill(
              color: UiTokens.info,
              child: Text(
                output,
                style: const TextStyle(
                  color: UiTokens.info,
                  fontSize: 10,
                  fontWeight: FontWeight.w700,
                  fontFeatures: UiTokens.tabular,
                ),
              ),
            ),
            if (_sensorPreview)
              const StatusPill(
                color: UiTokens.info,
                icon: Icons.sensors,
                child: Text(
                  'SENSOR',
                  style: TextStyle(
                    color: UiTokens.info,
                    fontSize: 10,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            if (state.isRecording)
              StatusPill(
                key: UiKeys.recBadge,
                color: UiTokens.danger,
                icon: Icons.fiber_manual_record,
                child: Text(
                  'REC ${formatDuration(state.recordingSeconds)}',
                  style: const TextStyle(
                    color: UiTokens.danger,
                    fontSize: 10,
                    fontWeight: FontWeight.w800,
                    fontFeatures: UiTokens.tabular,
                  ),
                ),
              ),
            if (error != null)
              Tooltip(
                message: error,
                child: StatusPill(
                  color: UiTokens.danger,
                  icon: Icons.warning_amber,
                  child: const Text(
                    'ERROR',
                    style: TextStyle(
                      color: UiTokens.danger,
                      fontSize: 10,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                ),
              ),
          ],
        ),
        const SizedBox(height: 6),
        Wrap(
          key: UiKeys.readouts,
          spacing: 6,
          runSpacing: 6,
          children: [
            ReadoutChip(
              key: UiKeys.readout('iso'),
              label: 'ISO',
              value: state.exposureMode == 'S'
                  ? 'auto ${state.iso}'
                  : '${state.iso}',
              onTap: _openControls,
            ),
            ReadoutChip(
              key: UiKeys.readout('shutter'),
              label: 'SHUTTER',
              value: state.exposureMode == 'P'
                  ? 'auto'
                  : formatShutterFraction(state.shutterNs),
              onTap: _openControls,
            ),
            ReadoutChip(
              key: UiKeys.readout('wb'),
              label: 'WB',
              value: state.whiteBalanceMode == 'manual'
                  ? '${state.whiteBalanceKelvin}K'
                  : humanizeWireValue(state.whiteBalanceMode),
              onTap: _openControls,
            ),
          ],
        ),
      ],
    );
  }

  Widget _bottomChrome(CameraState state) {
    final compact = MediaQuery.sizeOf(context).height < 520;
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    return SwipeUpDetector(
      onSwipeUp: _openControls,
      minDistance: 30,
      child: Column(
        key: UiKeys.bottomBar,
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(child: _shootCard(state)),
              const SizedBox(width: 6),
              _controlsPill(),
            ],
          ),
          const SizedBox(height: 4),
          GlassSurface(
            radius: UiTokens.barRadius,
            blurSigma: 24,
            padding: EdgeInsets.fromLTRB(
              12,
              compact || portrait ? 6 : 10,
              12,
              compact || portrait ? 6 : 10,
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                _modeCarousel(state),
                SizedBox(height: compact || portrait ? 4 : 10),
                _shutterRow(state, compact: compact, portrait: portrait),
              ],
            ),
          ),
        ],
      ),
    );
  }

  /// Viewfinder Lens set & profiles card.
  ///
  /// This is the same data as the sheet's shoot card, kept one tap away in the
  /// viewfinder: mode switch, active profile and the lens circles. It replaces
  /// the old standalone lens row and shoot-mode row instead of duplicating them.
  Widget _shootCard(CameraState state) {
    final lenses = state.lensSetLenses;
    final profiles = state.shootProfiles;
    final setMode = state.lensSetMode == 'set';
    final editable = !state.isRecording;
    // Switching the active lens stays available while recording in Lens set
    // mode; membership edits and profile changes wait for the take to end.
    final lensSwitchEnabled = editable || setMode;
    final active = profiles.firstWhere(
      (profile) => profile.id == state.activeShootProfile,
      orElse: () => ShootProfile(id: '', name: 'Default', lensCount: 0),
    );
    final focalCounts = <String, int>{};
    for (final lens in lenses) {
      final focal = _lensShortLabel(lens);
      focalCounts[focal] = (focalCounts[focal] ?? 0) + 1;
    }
    return GlassSurface(
      key: UiKeys.shootCard,
      radius: 18,
      blurSigma: 18,
      blurred: true,
      padding: const EdgeInsets.fromLTRB(8, 6, 8, 6),
      child: Material(
        color: Colors.transparent,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              key: UiKeys.shootMode,
              children: [
                _shootModeChip(
                  key: UiKeys.shootSingle,
                  label: 'Single',
                  selected: !setMode,
                  onTap: () => _host.setLensSetMode('single'),
                ),
                const SizedBox(width: 4),
                _shootModeChip(
                  key: UiKeys.shootSet,
                  label: 'Lens set',
                  selected: setMode,
                  onTap: () => _host.setLensSetMode('set'),
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Semantics(
                    button: true,
                    label:
                        'shoot profile ${active.name}, ${active.lensCount} lenses',
                    child: InkWell(
                      key: UiKeys.shootCardToggle,
                      borderRadius: BorderRadius.circular(8),
                      onTap: () => setState(
                        () => _shootCardExpanded = !_shootCardExpanded,
                      ),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 4,
                          vertical: 4,
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            const Icon(
                              Icons.movie_filter_outlined,
                              size: 13,
                              color: UiTokens.cardShoot,
                            ),
                            const SizedBox(width: 4),
                            Flexible(
                              child: Text(
                                '${active.name} · ${active.lensCount}',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 10,
                                  fontWeight: FontWeight.w700,
                                  color: UiTokens.text,
                                ),
                              ),
                            ),
                            Icon(
                              _shootCardExpanded
                                  ? Icons.expand_less
                                  : Icons.expand_more,
                              size: 15,
                              color: UiTokens.muted,
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 2),
            if (lenses.isEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 2),
                child: Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Scan this device to discover lenses and 10-bit.',
                        style: Theme.of(context).textTheme.bodySmall
                            ?.copyWith(fontSize: 10),
                      ),
                    ),
                    const SizedBox(width: 6),
                    TextButton(
                      key: UiKeys.shootScan,
                      onPressed: state.deviceReportRunning
                          ? null
                          : () => _host.runDeviceReport(),
                      style: TextButton.styleFrom(
                        visualDensity: VisualDensity.compact,
                        padding: const EdgeInsets.symmetric(horizontal: 8),
                        minimumSize: const Size(0, 30),
                      ),
                      child: Text(
                        state.deviceReportRunning ? 'Scanning…' : 'Scan device',
                        style: const TextStyle(fontSize: 10),
                      ),
                    ),
                  ],
                ),
              )
            else
              SizedBox(
                height: 38,
                child: ListView.separated(
                  key: UiKeys.lenses,
                  scrollDirection: Axis.horizontal,
                  itemCount: lenses.length,
                  separatorBuilder: (_, _) => const SizedBox(width: 2),
                  itemBuilder: (context, index) {
                    final lens = lenses[index];
                    final focal = _lensShortLabel(lens);
                    final withFacing = (focalCounts[focal] ?? 0) > 1;
                    final facing = switch (lens.facing) {
                      'front' => 'F',
                      'back' => 'B',
                      _ => 'C',
                    };
                    final label = withFacing ? '$facing$focal' : focal;
                    // While recording in Lens set mode, tapping switches the
                    // active lens; outside a take it toggles membership.
                    final switchLens = !setMode || state.isRecording;
                    final highlighted = switchLens
                        ? lens.id == state.cameraId ||
                              lens.id == state.activePhysicalCameraId
                        : lens.selected;
                    return ShootLensCircle(
                      key: UiKeys.lens(lens.id),
                      label: label,
                      tooltip: lens.label,
                      semanticLabel: switchLens
                          ? 'switch to lens ${lens.label}'
                          : 'shoot lens ${lens.label}',
                      selected: highlighted,
                      enabled: lensSwitchEnabled,
                      size: 38,
                      circleSize: 32,
                      onTap: lensSwitchEnabled
                          ? () => switchLens
                                ? _host.selectLens(lens.id)
                                : _host.setLensInSet(lens.id, !lens.selected)
                          : null,
                    );
                  },
                ),
              ),
            if (_shootCardExpanded) ...[
              const SizedBox(height: 4),
              Text(
                setMode
                    ? 'Lens set: tap a lens to include or exclude it. The shared '
                          'recording mode follows the selected lenses.'
                    : 'Single lens: tap a lens to switch the active camera.',
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(fontSize: 10),
              ),
              if (profiles.isNotEmpty) ...[
                const SizedBox(height: 6),
                SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: [
                      for (final profile in profiles)
                        Padding(
                          padding: const EdgeInsets.only(right: 6),
                          child: ChoiceChip(
                            key: UiKeys.shootProfile(profile.id),
                            visualDensity: VisualDensity.compact,
                            materialTapTargetSize:
                                MaterialTapTargetSize.shrinkWrap,
                            label: Text(
                              '${profile.name} · ${profile.lensCount}',
                              style: const TextStyle(fontSize: 10),
                            ),
                            selected: profile.id == state.activeShootProfile,
                            onSelected: editable
                                ? (_) => _host.applyShootProfile(profile.id)
                                : null,
                            selectedColor: UiTokens.accent.withValues(
                              alpha: 0.25,
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
              ],
            ],
          ],
        ),
      ),
    );
  }

  Widget _controlsPill() {
    return Semantics(
      button: true,
      label: 'Open camera controls',
      child: GlassPill(
        key: UiKeys.controls,
        onTap: _openControls,
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
        child: const Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.tune, size: 15, color: UiTokens.text),
            SizedBox(width: 6),
            Text(
              'Controls',
              style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700),
            ),
            SizedBox(width: 4),
            Icon(Icons.expand_less, size: 15, color: UiTokens.muted),
          ],
        ),
      ),
    );
  }

  Widget _shootModeChip({
    required Key key,
    required String label,
    required bool selected,
    required VoidCallback onTap,
  }) {
    return Semantics(
      button: true,
      selected: selected,
      label: label,
      child: GlassPill(
        key: key,
        onTap: onTap,
        tint: selected
            ? UiTokens.accent.withValues(alpha: 0.92)
            : UiTokens.glassTint,
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 10,
            fontWeight: FontWeight.w700,
            color: selected ? UiTokens.onAccent : UiTokens.muted,
          ),
        ),
      ),
    );
  }

  /// One chip per resolution/aspect/rate family. Every enabled variant of a
  /// family (SDR/HLG, H.264/H.265, 8/10-bit) is reachable from the sheet; the
  /// carousel picks the variant that matches the active mode first.
  Widget _modeCarousel(CameraState state) {
    final current = state.recordingModes.where(
      (mode) => mode.id == state.recordingMode,
    );
    final families = <String, List<RecordingMode>>{};
    for (final mode in state.recordingModes.where((mode) => mode.enabled)) {
      final key = '${mode.resolution}|${mode.aspect}|${mode.fps}';
      families.putIfAbsent(key, () => []).add(mode);
    }
    if (families.isEmpty) return const SizedBox.shrink();
    final entries = families.values.toList()
      ..sort((a, b) {
        final ra = _resolutionRank(a.first.resolution);
        final rb = _resolutionRank(b.first.resolution);
        if (ra != rb) return ra.compareTo(rb);
        if (a.first.aspect != b.first.aspect) {
          return a.first.aspect == '16:9' ? -1 : 1;
        }
        return a.first.fps.compareTo(b.first.fps);
      });
    final active = current.isEmpty ? null : current.first;
    return SizedBox(
      height: 30,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.only(right: 10),
        itemCount: entries.length,
        separatorBuilder: (_, _) => const SizedBox(width: 6),
        itemBuilder: (context, index) {
          final family = entries[index];
          final selected =
              active != null && family.any((mode) => mode.id == active.id);
          final label = recordingModeBadge(family.first);
          return Semantics(
            button: true,
            selected: selected,
            label: 'Recording mode $label',
            child: GlassPill(
              key: UiKeys.recordingMode(
                '${family.first.resolution}-'
                '${family.first.aspect.replaceAll(':', 'x')}-'
                '${family.first.fps.toInt()}',
              ),
              onTap: () =>
                  _host.selectRecordingMode(_pickFamilyMode(family, active).id),
              selected: selected,
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
              child: Center(
                child: Text(
                  label,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w700,
                    fontFeatures: UiTokens.tabular,
                    color: selected ? UiTokens.text : UiTokens.muted,
                  ),
                ),
              ),
            ),
          );
        },
      ),
    );
  }

  RecordingMode _pickFamilyMode(
    List<RecordingMode> family,
    RecordingMode? active,
  ) {
    if (active == null) return family.first;
    for (final mode in family) {
      if (mode.bitDepth == active.bitDepth &&
          mode.codec == active.codec &&
          mode.transfer == active.transfer) {
        return mode;
      }
    }
    return family.first;
  }

  int _resolutionRank(String resolution) => switch (resolution) {
    '8K' => 0,
    '4K' => 1,
    '1440' => 2,
    '1080' => 3,
    '720' => 4,
    _ => 5,
  };

  Widget _shutterRow(
    CameraState state, {
    required bool compact,
    required bool portrait,
  }) {
    final actionSize = portrait ? 42.0 : (compact ? 46.0 : 50.0);
    final recordSize = portrait ? 58.0 : (compact ? 64.0 : 74.0);
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        _roundAction(
          key: UiKeys.gallery,
          icon: Icons.photo_library_outlined,
          label: 'Clips',
          size: actionSize,
          onTap: _openClips,
        ),
        _RecordButton(
          key: UiKeys.record,
          size: recordSize,
          recording: state.isRecording,
          onPressed: state.isRecording
              ? () => _host.stopRecording()
              : () => _host.startRecording(),
        ),
        _roundAction(
          key: UiKeys.flip,
          icon: Icons.cameraswitch_outlined,
          label: 'Switch camera',
          size: actionSize,
          onTap: _otherFacingCamera(state) == null
              ? null
              : () => _host.setCameraId(_otherFacingCamera(state)!),
        ),
      ],
    );
  }

  Widget _roundAction({
    required Key key,
    required IconData icon,
    required String label,
    required double size,
    required VoidCallback? onTap,
  }) {
    return Semantics(
      button: true,
      label: label,
      child: GlassIconButton(
        key: key,
        icon: icon,
        tooltip: label,
        size: size,
        iconSize: size * 0.42,
        onPressed: onTap,
      ),
    );
  }

  Widget _zoomControl(CameraState state) {
    final compact = MediaQuery.sizeOf(context).height < 520;
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    return Positioned(
      key: UiKeys.zoom,
      top: portrait ? 10 : 92,
      right: 6,
      bottom: portrait ? 10 : (compact ? 190 : 236),
      width: 62,
      child: ValueListenableBuilder<CameraTelemetry?>(
        valueListenable: _telemetry,
        builder: (context, _, _) => Center(
          child: FittedBox(
            fit: BoxFit.scaleDown,
            child: ZoomPlugin(state: state, host: _host),
          ),
        ),
      ),
    );
  }

  /// Viewfinder resolution picker. It only changes the preview surface: the
  /// camera stream, encoder and recorded file stay at the recording mode.
  Widget _viewfinderQuality(CameraState state) {
    final output = state.previewOutputWidth > 0
        ? '${state.previewOutputWidth}×${state.previewOutputHeight}'
        : '—';
    final label = switch (state.previewQuality) {
      '1080' => '1080',
      '720' => '720',
      _ => 'Full',
    };
    return PopupMenuButton<String>(
      key: UiKeys.viewfinderQuality,
      tooltip: 'Viewfinder resolution · preview $output',
      color: UiTokens.glassStrong,
      onSelected: (value) {
        if (value == 'sensor') {
          setState(() => _sensorPreview = !_sensorPreview);
        } else {
          _host.setPreviewQuality(value);
        }
      },
      itemBuilder: (context) => [
        _qualityItem(
          'full',
          'Full',
          'Preview $output · recording size',
          state.previewQuality == 'full',
        ),
        _qualityItem(
          '1080',
          '1080p',
          'Cap the viewfinder at 1080 high',
          state.previewQuality == '1080',
        ),
        _qualityItem(
          '720',
          '720p',
          'Cap the viewfinder at 720 high',
          state.previewQuality == '720',
        ),
        _qualityItem(
          'sensor',
          _sensorPreview ? 'Show upright preview' : 'Show sensor feed',
          'Rotate the raw stream without changing the recording frame',
          _sensorPreview,
        ),
      ],
      child: GlassPill(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(
              Icons.visibility_outlined,
              size: 14,
              color: UiTokens.muted,
            ),
            const SizedBox(width: 5),
            Text(
              label,
              style: const TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w700,
                color: UiTokens.text,
              ),
            ),
            const Icon(Icons.expand_more, size: 15, color: UiTokens.muted),
          ],
        ),
      ),
    );
  }

  String _lensShortLabel(LensSetLens lens) {
    final match = RegExp(r'(\d+)mm').firstMatch(lens.label);
    if (match != null) return '${match.group(1)}mm';
    return lens.role.isEmpty ? 'Lens' : lens.role;
  }

  Alignment get _frameAlignment =>
      MediaQuery.orientationOf(context) == Orientation.portrait
      ? Alignment.topCenter
      : Alignment.centerLeft;

  String? _otherFacingCamera(CameraState state) {
    final current = _facingOf(state, state.cameraId);
    if (current.isEmpty) return null;
    for (final id in state.cameraIds) {
      if (id == state.cameraId) continue;
      final facing = _facingOf(state, id);
      if (facing.isNotEmpty && facing != current) return id;
    }
    return null;
  }

  String _facingOf(CameraState state, String id) {
    for (final lens in state.lenses) {
      if (lens.id == id && lens.facing.isNotEmpty) return lens.facing;
    }
    final index = state.cameraIds.indexOf(id);
    final label = index >= 0 && index < state.cameraLabels.length
        ? state.cameraLabels[index].toLowerCase()
        : '';
    if (label.contains('front')) return 'front';
    if (label.contains('back')) return 'back';
    return '';
  }

  /// One-tap orientation switch. The activity stays alive; the bridge
  /// recomputes preview rotation and the MP4 hint for the new display.
  Widget _rotationToggle() {
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    final label = portrait ? 'Rotate to landscape' : 'Rotate to portrait';
    return GlassIconButton(
      key: UiKeys.rotate,
      icon: portrait ? Icons.screen_rotation : Icons.stay_current_portrait,
      tooltip: label,
      size: 40,
      iconSize: 19,
      onPressed: _host.toggleOrientation,
    );
  }

  PopupMenuItem<String> _qualityItem(
    String value,
    String title,
    String detail,
    bool selected,
  ) {
    return PopupMenuItem<String>(
      value: value,
      height: 54,
      child: Row(
        children: [
          Icon(
            selected ? Icons.check : Icons.circle_outlined,
            size: 13,
            color: selected ? UiTokens.accent : UiTokens.muted,
          ),
          const SizedBox(width: 8),
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(title, style: const TextStyle(fontSize: 12)),
              Text(
                detail,
                style: const TextStyle(fontSize: 10, color: UiTokens.muted),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _previewTexture(CameraState state) {
    // The GL pipeline renders the same sensor-upright frame for preview and
    // encoder. Flutter applies the display quarter turn from the MP4 hint, so
    // the viewfinder is exactly the composition that will play back.
    final outputWidth = state.previewOutputWidth > 0
        ? state.previewOutputWidth
        : state.previewWidth;
    final outputHeight = state.previewOutputHeight > 0
        ? state.previewOutputHeight
        : state.previewHeight;
    final turns = _sensorPreview ? 0 : state.previewQuarterTurns % 4;
    final rotated = turns.isOdd;
    final imageAspect = rotated
        ? outputHeight / outputWidth
        : outputWidth / outputHeight;
    Widget texture = SizedBox(
      width: outputWidth.toDouble(),
      height: outputHeight.toDouble(),
      child: Texture(textureId: _textureId!),
    );
    if (turns != 0) {
      texture = RotatedBox(quarterTurns: turns, child: texture);
    }

    // Never crop the viewfinder: the red recording border must outline exactly
    // the frame that reaches the encoder. Portrait pins the frame to the top;
    // landscape pins it to the left.
    return Align(
      alignment: _frameAlignment,
      child: AspectRatio(
        aspectRatio: imageAspect,
        child: LayoutBuilder(
          builder: (context, constraints) {
            final size = constraints.biggest;
            return _previewGesture(
              state: state,
              turns: turns,
              size: size,
              normalize: (point) => (
                (point.dx / size.width).clamp(0.0, 1.0),
                (point.dy / size.height).clamp(0.0, 1.0),
              ),
              texture: texture,
            );
          },
        ),
      ),
    );
  }

  Widget _previewGesture({
    required CameraState state,
    required int turns,
    required Size size,
    required (double, double) Function(Offset) normalize,
    required Widget texture,
  }) {
    // Raw pointer tracking is deliberate: the scale recognizer owns one- and
    // two-finger drags for zoom, so a swipe-up shortcut cannot rely on winning
    // the gesture arena. [SwipeUpDetector] sees every pointer regardless.
    return SwipeUpDetector(
      onSwipeUp: _openControls,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapUp: (details) {
          final (x, y) = normalize(details.localPosition);
          _focusAt(x, y, turns, details.localPosition);
        },
        onScaleStart: (_) => _scaleStartZoom = state.zoomRatio,
        onScaleUpdate: (details) {
          if (details.pointerCount < 2) return;
          final zoom = (_scaleStartZoom * details.scale)
              .clamp(state.zoomMin, state.zoomMax)
              .toDouble();
          _host.setZoom(zoom);
        },
        child: Stack(
          fit: StackFit.expand,
          children: [
            FittedBox(
              fit: BoxFit.contain,
              clipBehavior: Clip.hardEdge,
              child: texture,
            ),
            if (_showGuides)
              IgnorePointer(child: CustomPaint(painter: GuidesPainter())),
            if (_focusReticle != null)
              Positioned(
                left: _focusReticle!.dx - 16,
                top: _focusReticle!.dy - 16,
                child: IgnorePointer(
                  child: Container(
                    width: 32,
                    height: 32,
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      border: Border.all(color: UiTokens.accent, width: 1.5),
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }

  /// Red take border. Drawn above the dock and zoom rail so no control can
  /// hide an edge, and sized to the exact video frame (never the letterbox).
  Widget _recordingFrame(CameraState state) {
    final outputWidth = state.previewOutputWidth > 0
        ? state.previewOutputWidth
        : state.previewWidth;
    final outputHeight = state.previewOutputHeight > 0
        ? state.previewOutputHeight
        : state.previewHeight;
    final turns = _sensorPreview ? 0 : state.previewQuarterTurns % 4;
    final aspect = turns.isOdd
        ? outputHeight / outputWidth
        : outputWidth / outputHeight;
    return ValueListenableBuilder<CameraTelemetry?>(
      valueListenable: _telemetry,
      builder: (context, telemetry, _) {
        final recording = telemetry?.isRecording ?? state.isRecording;
        if (!recording) return const SizedBox.shrink();
        return IgnorePointer(
          child: Align(
            alignment: _frameAlignment,
            child: AspectRatio(
              aspectRatio: aspect,
              child: DecoratedBox(
                decoration: BoxDecoration(
                  border: Border.all(color: UiTokens.danger, width: 3),
                ),
              ),
            ),
          ),
        );
      },
    );
  }

  void _focusAt(double dx, double dy, int turns, Offset reticle) {
    // Undo the presentation rotation before handing the point to the GL
    // viewfinder-to-buffer transform.
    final (x, y) = switch (turns % 4) {
      1 => (dy, 1 - dx),
      2 => (1 - dx, 1 - dy),
      3 => (1 - dy, dx),
      _ => (dx, dy),
    };
    _host.setFocusPoint(x, y);
    setState(() => _focusReticle = reticle);
    _focusReticleTimer?.cancel();
    _focusReticleTimer = Timer(const Duration(milliseconds: 900), () {
      if (mounted) setState(() => _focusReticle = null);
    });
  }

  Widget _monitorCards(CameraState state) {
    final portrait = MediaQuery.orientationOf(context) == Orientation.portrait;
    return Positioned(
      key: UiKeys.monitors,
      left: 10,
      top: portrait ? 8 : 144,
      width: 200,
      child: ValueListenableBuilder<CameraTelemetry?>(
        valueListenable: _telemetry,
        builder: (context, _, _) => Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (_showHistogram)
              _monitorCard(
                'HISTOGRAM',
                SizedBox(
                  height: 54,
                  child: CustomPaint(
                    painter: HistogramPainter(state.histogram),
                    size: Size.infinite,
                  ),
                ),
              ),
            if (_showHistogram && _showWaveform) const SizedBox(height: 6),
            if (_showWaveform)
              _monitorCard(
                'WAVEFORM',
                SizedBox(
                  height: 54,
                  child: CustomPaint(
                    painter: WaveformPainter(
                      state.waveform,
                      state.waveformColumns,
                      state.waveformBins,
                    ),
                    size: Size.infinite,
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }

  Widget _monitorCard(String title, Widget child) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.fromLTRB(8, 6, 8, 6),
      decoration: BoxDecoration(
        color: UiTokens.glassTint,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: UiTokens.glassBorder),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: Theme.of(context).textTheme.labelSmall
                ?.copyWith(fontSize: 8),
          ),
          const SizedBox(height: 2),
          child,
        ],
      ),
    );
  }
}

class _StateListener implements SlateCamFlutterApi {
  _StateListener(this._onState, this._onTelemetry, this._onAudio);

  final void Function(CameraState) _onState;
  final void Function(CameraTelemetry) _onTelemetry;
  final void Function(AudioTelemetry) _onAudio;

  @override
  Future<void> onState(CameraState state) async => _onState(state);

  @override
  Future<void> onTelemetry(CameraTelemetry telemetry) async =>
      _onTelemetry(telemetry);

  @override
  Future<void> onAudio(AudioTelemetry audio) async => _onAudio(audio);
}

enum _ScrimEdge { top, bottom }

/// Static gradient scrim behind the chrome. It keeps white text legible on a
/// bright scene without hiding the preview: the tint fades to transparent
/// before the middle of the frame.
class _EdgeScrim extends StatelessWidget {
  const _EdgeScrim({required this.edge});

  final _ScrimEdge edge;

  @override
  Widget build(BuildContext context) {
    final top = edge == _ScrimEdge.top;
    return Positioned(
      top: top ? 0 : null,
      bottom: top ? null : 0,
      left: 0,
      right: 0,
      height: top ? 180 : 340,
      child: IgnorePointer(
        child: DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: top ? Alignment.topCenter : Alignment.bottomCenter,
              end: top ? Alignment.bottomCenter : Alignment.topCenter,
              colors: [
                Colors.black.withValues(alpha: top ? 0.48 : 0.72),
                Colors.black.withValues(alpha: top ? 0.12 : 0.28),
                Colors.transparent,
              ],
              stops: const [0, 0.55, 1],
            ),
          ),
        ),
      ),
    );
  }
}

/// Forces a rebuild even when telemetry mutates the same [CameraState]
/// instance, so the control sheet tracks live ISO/shutter/recording values.
class _CameraStateNotifier extends ValueNotifier<CameraState?> {
  _CameraStateNotifier(super.value);

  void publish(CameraState state) {
    value = state;
    notifyListeners();
  }
}

class _RecordButton extends StatelessWidget {
  const _RecordButton({
    super.key,
    required this.recording,
    required this.onPressed,
    this.size = 74,
  });

  final bool recording;
  final VoidCallback onPressed;
  final double size;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: recording ? 'Stop recording' : 'Start recording',
      child: Material(
        color: Colors.transparent,
        shape: const CircleBorder(),
        child: InkWell(
          customBorder: const CircleBorder(),
          onTap: onPressed,
          child: Container(
            width: size,
            height: size,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: Colors.black.withValues(alpha: 0.18),
              border: Border.all(
                color: recording ? UiTokens.danger : UiTokens.text,
                width: 3.5,
              ),
            ),
            child: Center(
              child: recording
                  ? Container(
                      width: size * 0.40,
                      height: size * 0.40,
                      decoration: BoxDecoration(
                        color: UiTokens.danger,
                        borderRadius: BorderRadius.circular(size * 0.10),
                      ),
                    )
                  : Container(
                      width: size * 0.76,
                      height: size * 0.76,
                      decoration: const BoxDecoration(
                        color: UiTokens.danger,
                        shape: BoxShape.circle,
                      ),
                    ),
            ),
          ),
        ),
      ),
    );
  }
}
