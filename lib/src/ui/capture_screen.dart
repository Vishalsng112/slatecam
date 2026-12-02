import 'dart:async' show Timer;
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../pigeon/slatecam.g.dart';
import 'control_deck.dart';
import 'painters.dart';
import 'playback_screen.dart';
import 'shoot_profiles.dart';
import 'settings_screen.dart';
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
  GuideType _guideType = GuideType.thirds;
  bool _showHistogram = false;
  bool _showWaveform = false;
  bool _showLevel = false;
  final ValueNotifier<LevelTelemetry?> _level = ValueNotifier(null);
  double _monitorScale = 1.0;
  double _monitorOpacity = 1.0;
  bool _showVlogProfiles = false;
  bool _sensorPreview = false;
  final ValueNotifier<CameraTelemetry?> _telemetry =
      ValueNotifier<CameraTelemetry?>(null);
  final ValueNotifier<AudioTelemetry?> _audio = ValueNotifier<AudioTelemetry?>(
    null,
  );

  final _CameraStateNotifier _stateNotifier = _CameraStateNotifier(null);

  String? _lastClipPath;
  String? _lastError;
  bool _wasReportRunning = false;
  bool _reportPromptScheduled = false;
  bool _reportPromptOpen = false;
  bool _reportPromptHandled = false;
  String? _lastReportError;

  final ValueNotifier<_TakeCue?> _takeCue = ValueNotifier<_TakeCue?>(null);
  Timer? _takeCueTimer;
  bool _takeActive = false;
  int _lastTakeSeconds = 0;
  String _takeFormat = '';

  Offset? _focusReticle;
  Timer? _focusReticleTimer;
  Offset _focusAreaCenter = const Offset(0.5, 0.5);
  double _scaleStartZoom = 1;
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    SlateCamFlutterApi.setUp(
      _StateListener(_onState, _onTelemetry, _onAudio, _onLevel),
    );
    _autoOpenTimer = Timer(const Duration(milliseconds: 600), _autoOpen);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _autoOpenTimer?.cancel();
    _focusReticleTimer?.cancel();
    _takeCueTimer?.cancel();
    _telemetry.dispose();
    _audio.dispose();
    _level.dispose();
    _takeCue.dispose();
    _stateNotifier.dispose();
    super.dispose();
  }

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
    if (state == AppLifecycleState.resumed && _textureId == null && !_busy) {
      _autoOpen(prompt: false);
    }
    if (state == AppLifecycleState.resumed && _textureId != null) {
      _host.refreshAudioInputs();
    }
  }

  void _onState(CameraState state) {
    if (!mounted) return;
    _showLevel = state.levelVisible;
    final wasReportRunning = _wasReportRunning;
    _wasReportRunning = state.deviceReportRunning;
    setState(() => _state = state);
    _syncTakeFeedback(state);
    _stateNotifier.publish(state);
    _notifyClipAndError(state);
    _notifyReportState(state, wasReportRunning);
    _maybePromptForDeviceReport(state);
  }

  void _onTelemetry(CameraTelemetry telemetry) {
    final state = _state;
    if (!mounted || state == null) return;
    final wasRecording = state.isRecording;
    final wasPaused = state.isRecordingPaused;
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
    state.isRecordingPaused = telemetry.isRecordingPaused;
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
    _syncTakeFeedback(state);
    if (state.isRecording != wasRecording ||
        state.isRecordingPaused != wasPaused ||
        state.recordingSeconds != wasSeconds) {
      _stateNotifier.publish(state);
    }
    _notifyClipAndError(state);
  }

  void _onLevel(LevelTelemetry level) {
    _level.value = level;
  }

  void _onAudio(AudioTelemetry audio) {
    if (!mounted) return;
    _audio.value = audio;
  }

  void _notifyClipAndError(CameraState state) {
    if (state.clipPath != null && state.clipPath != _lastClipPath) {
      _lastClipPath = state.clipPath;
      final path = state.clipPath!;
      final name = path.split('/').last;
      if (!_takeActive) {
        _setTakeCue(
          _TakeCue(
            _TakeCueKind.saved,
            format: _takeFormat.isEmpty
                ? _recordingFormatLabel(state)
                : _takeFormat,
            seconds: _lastTakeSeconds,
            fileName: name.isEmpty ? null : name,
          ),
          hideAfter: const Duration(milliseconds: 2800),
        );
      }
    }
    final error = state.recordingError ?? state.error;
    if (error != null && error != _lastError) {
      _lastError = error;
      if (_takeCue.value?.kind == _TakeCueKind.saving) _setTakeCue(null);
      _showSnack(_openErrorMessage(error), UiTokens.danger);
    }
  }

  void _syncTakeFeedback(CameraState state) {
    if (state.isRecording) {
      _lastTakeSeconds = state.recordingSeconds;
      if (!_takeActive) {
        _takeActive = true;
        _lastTakeSeconds = 0;
        _takeFormat = _recordingFormatLabel(state);
        _setTakeCue(
          _TakeCue(_TakeCueKind.recording, format: _takeFormat),
          hideAfter: const Duration(milliseconds: 1200),
        );
        HapticFeedback.mediumImpact();
      }
      return;
    }
    if (!_takeActive) return;
    _takeActive = false;
    _setTakeCue(
      _TakeCue(
        _TakeCueKind.saving,
        format: _takeFormat,
        seconds: _lastTakeSeconds,
      ),
    );
    HapticFeedback.lightImpact();
  }

  void _setTakeCue(_TakeCue? cue, {Duration? hideAfter}) {
    _takeCueTimer?.cancel();
    _takeCueTimer = null;
    _takeCue.value = cue;
    if (cue != null && hideAfter != null) {
      _takeCueTimer = Timer(hideAfter, () {
        if (!mounted) return;
        _takeCue.value = null;
        _takeCueTimer = null;
      });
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
          'SlateCam scans this device once to unlock Vlog, shoot profiles '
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
    if (portrait) {
      await showModalBottomSheet<void>(
        context: context,
        isScrollControlled: true,
        useSafeArea: false,
        backgroundColor: Colors.transparent,
        barrierColor: Colors.transparent,
        builder: (sheetContext) {
          final height = MediaQuery.sizeOf(sheetContext).height * 0.68;
          return Column(
            children: [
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
              SizedBox(height: height, child: _buildDeck(sheetContext)),
            ],
          );
        },
      );
    } else {
      await _openSideControls();
    }
    if (mounted) setState(() => _sheetOpen = false);
    final snapshot = _state;
    if (snapshot != null) _maybePromptForDeviceReport(snapshot);
  }

  Future<void> _openSideControls() async {
    await showGeneralDialog<void>(
      context: context,
      barrierDismissible: true,
      barrierLabel: 'Close camera controls',
      barrierColor: Colors.transparent,
      transitionDuration: const Duration(milliseconds: 220),
      pageBuilder: (dialogContext, animation, secondaryAnimation) {
        final size = MediaQuery.sizeOf(dialogContext);
        final width = (size.width * 0.46).clamp(340.0, 440.0);
        return Align(
          alignment: Alignment.centerRight,
          child: SafeArea(
            left: false,
            minimum: const EdgeInsets.fromLTRB(0, 8, 8, 8),
            child: SizedBox(
              width: width,
              height: double.infinity,
              child: Material(
                type: MaterialType.transparency,
                child: _buildDeck(dialogContext, sidePanel: true),
              ),
            ),
          ),
        );
      },
      transitionBuilder: (dialogContext, animation, secondaryAnimation, child) {
        final curved = CurvedAnimation(
          parent: animation,
          curve: Curves.easeOutCubic,
          reverseCurve: Curves.easeInCubic,
        );
        return SlideTransition(
          position: Tween<Offset>(
            begin: const Offset(1, 0),
            end: Offset.zero,
          ).animate(curved),
          child: FadeTransition(opacity: curved, child: child),
        );
      },
    );
  }

  Widget _buildDeck(BuildContext sheetContext, {bool sidePanel = false}) {
    return ValueListenableBuilder<CameraState?>(
      valueListenable: _stateNotifier,
      builder: (context, liveState, _) {
        final snapshot = liveState ?? _state;
        if (snapshot == null) return const SizedBox.shrink();
        return ControlDeck(
          state: snapshot,
          host: _host,
          sidePanel: sidePanel,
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
          onGuidesChanged: (value) => setState(() => _showGuides = value),
          guideType: _guideType,
          onGuideTypeChanged: (value) => setState(() => _guideType = value),
          showHistogram: _showHistogram,
          monitorScale: _monitorScale,
          onMonitorScaleChanged: (value) =>
              setState(() => _monitorScale = value),
          monitorOpacity: _monitorOpacity,
          onMonitorOpacityChanged: (value) =>
              setState(() => _monitorOpacity = value),
          onHistogramChanged: (value) {
            setState(() => _showHistogram = value);
            _host.setAnalysisOverlayVisible(value || _showWaveform);
          },
          showLevel: _showLevel,
          onLevelChanged: (value) {
            setState(() => _showLevel = value);
            _host.setLevelOverlayVisible(value);
            if (!value) _level.value = null;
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
    );
  }

  Future<void> _openSettings() async {
    if (_state?.isRecording ?? false) {
      _showSnack('Stop recording before opening settings.', UiTokens.danger);
      return;
    }
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (context) =>
            SettingsScreen(host: _host, stateListenable: _stateNotifier),
      ),
    );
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
    return Scaffold(
      backgroundColor: UiTokens.background,
      body: Semantics(
        container: true,
        label: 'SlateCam camera',
        child: Stack(
          key: UiKeys.capture,
          fit: StackFit.expand,
          children: [
            if (!live) _launchView() else _studioChrome(state),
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
                  colors: [Color(0xFF000000), UiTokens.background],
                ),
              ),
            ),
          ),
          Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(24),
              child: GlassSurface(
                radius: 2,
                tint: UiTokens.surface,
                padding: const EdgeInsets.fromLTRB(28, 28, 28, 24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      'SLATECAM',
                      style: Theme.of(context).textTheme.headlineMedium
                          ?.copyWith(color: UiTokens.accent),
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
                        backgroundColor: UiTokens.accent,
                        foregroundColor: UiTokens.onAccent,
                        shape: const RoundedRectangleBorder(),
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

  Widget _previewView(CameraState state) {
    final short = MediaQuery.sizeOf(context).height < 480;
    return Padding(
      padding: EdgeInsets.symmetric(
        horizontal: short ? 6 : 10,
        vertical: short ? 4 : 6,
      ),
      child: ClipRect(
        key: UiKeys.preview,
        child: Stack(
          fit: StackFit.expand,
          children: [
            ColoredBox(color: Colors.black, child: _previewTexture(state)),
          ],
        ),
      ),
    );
  }

  Widget _studioChrome(CameraState state) {
    final size = MediaQuery.sizeOf(context);
    final landscape = size.width >= size.height;
    return SafeArea(
      minimum: EdgeInsets.zero,
      child: landscape
          ? _landscapeFrame(state, size)
          : _portraitFrame(state, size),
    );
  }

  ({double gap, double top, double bottom, double left, double right})
      _landscapeMargins(CameraState state, Size size, bool compact) {
    final gap = (size.shortestSide * 0.018).clamp(6.0, 14.0);
    const minTop = 0.0;
    final minBottom = 0.0;
    final minLeft = 52.0;
    final minRight = 72.0;
    const preferredTop = 0.0;
    const preferredBottom = 0.0;
    final preferredLeft = (size.width * 0.06).clamp(52.0, 84.0);
    final preferredRight = (size.width * 0.11).clamp(88.0, 132.0);
    var top = minTop;
    var bottom = minBottom;
    var left = minLeft;
    var right = minRight;
    final aspect = _frameAspect(state);
    final availableWidth = size.width - left - right - 2 * gap;
    final availableHeight = size.height - top - bottom - 2 * gap;
    if (availableWidth <= 0 || availableHeight <= 0) {
      return (gap: gap, top: top, bottom: bottom, left: left, right: right);
    }
    if (availableWidth / availableHeight >= aspect) {
      var spare = availableWidth - availableHeight * aspect;
      final extraLeft = (preferredLeft - left).clamp(0.0, spare);
      left += extraLeft;
      spare -= extraLeft;
      final extraRight = (preferredRight - right).clamp(0.0, spare);
      right += extraRight;
    } else {
      var spare = availableHeight - availableWidth / aspect;
      final extraTop = (preferredTop - top).clamp(0.0, spare);
      top += extraTop;
      spare -= extraTop;
      final extraBottom = (preferredBottom - bottom).clamp(0.0, spare);
      bottom += extraBottom;
    }
    return (gap: gap, top: top, bottom: bottom, left: left, right: right);
  }

  double _frameAspect(CameraState state) {
    final width = state.previewOutputWidth > 0
        ? state.previewOutputWidth
        : state.previewWidth;
    final height = state.previewOutputHeight > 0
        ? state.previewOutputHeight
        : state.previewHeight;
    if (width <= 0 || height <= 0) return 16 / 9;
    final aspect = width / height;
    return (state.previewQuarterTurns % 4).isOdd ? 1 / aspect : aspect;
  }

  Widget _landscapeFrame(CameraState state, Size size) {
    final compact = size.height < 560;
    final margins = _landscapeMargins(state, size, compact);
    final gap = margins.gap;
    final leftWidth = margins.left;
    final rightWidth = margins.right;
    final record = (rightWidth * 0.56).clamp(48.0, 72.0);
    return Padding(
      padding: EdgeInsets.all(gap),
      child: Column(
        children: [
          Expanded(
            child: Row(
              children: [
                _controlRail(state, width: leftWidth),
                SizedBox(width: gap),
                Expanded(child: _previewView(state)),
                SizedBox(width: gap),
                _captureRail(
                  state,
                  width: rightWidth,
                  record: record,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _portraitFrame(CameraState state, Size size) {
    final gap = (size.width * 0.02).clamp(6.0, 12.0);
    final barHeight = (size.height * 0.10).clamp(72.0, 100.0);
    final compact = size.width < 720;
    return Padding(
      padding: EdgeInsets.symmetric(horizontal: gap),
      child: Column(
        children: [
          Expanded(child: _previewView(state)),
          if (!_sheetOpen)
            _mcBottomBar(
              state,
              compact: compact,
              height: barHeight,
            ),
        ],
      ),
    );
  }

  Widget _controlRail(CameraState state, {required double width}) {
    final tool = (width * 0.62).clamp(30.0, 42.0);
    return Container(
      width: width,
      color: UiTokens.background,
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          _mcTool(
            key: UiKeys.controls,
            icon: Icons.tune,
            label: 'Camera controls',
            size: tool,
            onTap: _openControls,
          ),
          SizedBox(height: width * 0.14),
          _mcTool(
            key: UiKeys.rotate,
            icon: Icons.screen_rotation,
            label: state.isRecording
                ? 'Stop recording to rotate'
                : 'Rotate display',
            size: tool,
            onTap: state.isRecording ? null : _host.toggleOrientation,
          ),
        ],
      ),
    );
  }

  Widget _captureRail(
    CameraState state, {
    required double width,
    required double record,
  }) {
    final tool = (width * 0.42).clamp(32.0, 46.0);
    return Container(
      width: width,
      color: UiTokens.background,
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Column(
        children: [
          _metadataOverlay(state),
          const Spacer(),
          if (state.isRecording) ...[
            _mcTool(
              key: UiKeys.pause,
              icon: state.isRecordingPaused
                  ? Icons.play_arrow
                  : Icons.pause,
              label: state.isRecordingPaused
                  ? 'Resume recording'
                  : 'Pause recording',
              size: tool,
              onTap: state.isRecordingPaused
                  ? () => _host.resumeRecording()
                  : () => _host.pauseRecording(),
            ),
            const SizedBox(height: 6),
          ],
          _RecordButton(
            key: UiKeys.record,
            size: record,
            recording: state.isRecording,
            onPressed: state.isRecording
                ? () => _host.stopRecording()
                : () => _host.startRecording(),
          ),
          const SizedBox(height: 2),
          _recordingBadge(state),
          const Spacer(),
          _mcTool(
            key: UiKeys.gallery,
            icon: Icons.video_library_outlined,
            label: 'Clips',
            size: tool,
            onTap: _openClips,
          ),
          const SizedBox(height: 6),
          _mcTool(
            key: UiKeys.flip,
            icon: Icons.cameraswitch_outlined,
            label: 'Switch camera',
            size: tool,
            onTap: _otherFacingCamera(state) == null
                ? null
                : () => _host.setCameraId(_otherFacingCamera(state)!),
          ),
        ],
      ),
    );
  }

  Widget _recordingBadge(CameraState state) {
    return ValueListenableBuilder<CameraTelemetry?>(
      valueListenable: _telemetry,
      builder: (context, _, _) => KeyedSubtree(
        key: UiKeys.recBadge,
        child: Text(
          state.isRecording
              ? (state.isRecordingPaused
                    ? 'PAUSED'
                    : formatDuration(state.recordingSeconds))
              : 'STANDBY',
          style: TextStyle(
            fontSize: 9,
            fontWeight: FontWeight.w800,
            letterSpacing: 0.8,
            fontFeatures: UiTokens.tabular,
            color: state.isRecordingPaused
                ? UiTokens.accent
                : state.isRecording
                ? UiTokens.danger
                : UiTokens.muted,
          ),
        ),
      ),
    );
  }

  Widget _metadataOverlay(CameraState state) {
    String? lensLabel;
    for (final lens in state.lensSetLenses) {
      if (lens.id == state.activePhysicalCameraId) {
        lensLabel = lensFocalLabel(lens);
        break;
      }
    }
    if (lensLabel == null) {
      for (final lens in state.lensSetLenses) {
        if (lens.id == state.cameraId) {
          lensLabel = lensFocalLabel(lens);
          break;
        }
      }
    }
    final format = _recordingFormatLabel(state).split(' · ');
    final lines = <String>[
      if (state.isRecording)
        state.isRecordingPaused
            ? 'PAUSED'
            : 'REC ${formatDuration(state.recordingSeconds)}',
      ...format,
      ?lensLabel,
      state.tenBit ? '10-bit' : '8-bit',
    ];
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 4),
      decoration: BoxDecoration(
        color: Colors.black.withValues(alpha: 0.55),
        border: Border.all(color: Colors.white.withValues(alpha: 0.16)),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          for (final line in lines)
            Text(
              line,
              style: TextStyle(
                color: line.startsWith('REC') || line == 'PAUSED'
                    ? (state.isRecordingPaused
                          ? UiTokens.accent
                          : UiTokens.danger)
                    : UiTokens.text,
                fontSize: 8.5,
                fontWeight: FontWeight.w700,
                height: 1.25,
                fontFeatures: UiTokens.tabular,
              ),
            ),
        ],
      ),
    );
  }

  List<Widget> _cameraTools(CameraState state, {required double tool}) {
    return [
      _mcTool(
        key: UiKeys.quickFlash,
        icon: switch (state.torchMode) {
          'on' => Icons.flashlight_on,
          'auto' => Icons.flash_auto,
          _ => Icons.flashlight_off,
        },
        label: !state.torchAvailable
            ? 'Torch not available'
            : switch (state.torchMode) {
                'on' => 'Torch on',
                'auto' => 'Torch auto',
                _ => 'Torch off',
              },
        size: tool,
        selected: state.torchAvailable && state.torchMode != 'off',
        onTap: state.torchAvailable
            ? () => _host.setTorchMode(switch (state.torchMode) {
                'off' => 'on',
                'on' => 'auto',
                _ => 'off',
              })
            : null,
      ),
      _mcTool(
        icon: Icons.grid_3x3,
        label: 'Framing guides',
        size: tool,
        selected: _showGuides,
        onTap: () => setState(() => _showGuides = !_showGuides),
      ),
      _mcTool(
        icon: Icons.bar_chart,
        label: 'Histogram',
        size: tool,
        selected: _showHistogram,
        onTap: () {
          setState(() => _showHistogram = !_showHistogram);
          _host.setAnalysisOverlayVisible(_showHistogram || _showWaveform);
        },
      ),
      _mcTool(
        icon: Icons.show_chart,
        label: 'Waveform',
        size: tool,
        selected: _showWaveform,
        onTap: () {
          setState(() => _showWaveform = !_showWaveform);
          _host.setAnalysisOverlayVisible(_showHistogram || _showWaveform);
        },
      ),
      _mcTool(
        key: UiKeys.vlogProfiles,
        icon: Icons.workspaces_outline,
        label: 'Vlog & profiles',
        size: tool,
        selected: _showVlogProfiles,
        onTap: () =>
            setState(() => _showVlogProfiles = !_showVlogProfiles),
      ),
      _mcTool(
        key: UiKeys.settings,
        icon: Icons.settings_outlined,
        label: 'Settings, about and help',
        size: tool,
        onTap: _openSettings,
      ),
    ];
  }

  Widget _toolMenu(CameraState state) {
    const tool = 36.0;
    return MenuAnchor(
      alignmentOffset: const Offset(0, 4),
      style: const MenuStyle(
        backgroundColor: WidgetStatePropertyAll(UiTokens.surfaceRaised),
        padding: WidgetStatePropertyAll(EdgeInsets.zero),
        shape: WidgetStatePropertyAll(
          RoundedRectangleBorder(
            side: BorderSide(color: UiTokens.border),
          ),
        ),
      ),
      menuChildren: [
        Padding(
          padding: const EdgeInsets.all(8),
          child: SizedBox(
            width: 224,
            child: Wrap(
              spacing: 6,
              runSpacing: 6,
              children: _cameraTools(state, tool: tool),
            ),
          ),
        ),
      ],
      builder: (context, controller, child) => _mcTool(
        icon: controller.isOpen
            ? Icons.keyboard_arrow_up
            : Icons.keyboard_arrow_down,
        label: 'Camera tools',
        size: tool,
        selected: controller.isOpen,
        onTap: () =>
            controller.isOpen ? controller.close() : controller.open(),
      ),
    );
  }

  Widget _mcExposureColumn(
    CameraState state, {
    required bool compact,
    double? width,
  }) {
    final mode = state.exposureMode;
    final isoManual = mode == 'M';
    final shutterManual = mode == 'S' || mode == 'M';
    int shutterStop(double stops) => (state.shutterNs * math.pow(2, stops))
        .round()
        .clamp(state.shutterMinNs, state.shutterMaxNs);
    final wbModes = state.whiteBalanceModes;
    final wbIndex = wbModes.indexOf(state.whiteBalanceMode);
    final focusModes = state.focusModes;
    final focusIndex = focusModes.indexOf(state.focusMode);
    final railWidth = width ?? (compact ? 148.0 : 196.0);
    final isoValue = state.exposureMode == 'S'
        ? 'auto ${state.iso}'
        : '${state.iso}';
    final shutterValue = formatShutterFraction(state.shutterNs);
    return SizedBox(
      key: UiKeys.exposureRail,
      width: railWidth,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          _mcLabel('EXPOSURE'),
          const SizedBox(height: 4),
          Row(
            key: UiKeys.readout('mode'),
            children: [
              for (final value in const ['AE', 'P', 'S', 'M'])
                Expanded(
                  child: Padding(
                    padding: const EdgeInsets.only(right: 2),
                    child: _mcModeChip(
                      value,
                      mode == value,
                      () => _host.setExposureMode(value),
                    ),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 4),
          _mcStepPill(
            key: UiKeys.readout('iso'),
            label: 'ISO',
            value: isoValue,
            onMinus: isoManual
                ? () => _host.setIso(
                    (state.iso - 100).clamp(state.isoMin, state.isoMax).toInt(),
                  )
                : null,
            onPlus: isoManual
                ? () => _host.setIso(
                    (state.iso + 100).clamp(state.isoMin, state.isoMax).toInt(),
                  )
                : null,
            onTap: _openControls,
          ),
          const SizedBox(height: 3),
          _mcStepPill(
            key: UiKeys.readout('shutter'),
            label: 'SHUTTER',
            value: shutterValue,
            onMinus: shutterManual
                ? () => _host.setShutterNs(shutterStop(-1 / 3))
                : null,
            onPlus: shutterManual
                ? () => _host.setShutterNs(shutterStop(1 / 3))
                : null,
            onTap: _openControls,
          ),
          const SizedBox(height: 3),
          _mcCyclePill(
            key: UiKeys.readout('wb'),
            label: 'WB',
            value: state.whiteBalanceMode == 'manual'
                ? '${state.whiteBalanceKelvin}K'
                : humanizeWireValue(state.whiteBalanceMode),
            onPrevious: wbModes.length > 1
                ? () => _host.setWhiteBalanceMode(
                    wbModes[(wbIndex - 1 + wbModes.length) % wbModes.length],
                  )
                : null,
            onNext: wbModes.length > 1
                ? () => _host.setWhiteBalanceMode(
                    wbModes[(wbIndex + 1) % wbModes.length],
                  )
                : null,
            onTap: _openControls,
          ),
          const SizedBox(height: 3),
          _mcCyclePill(
            key: UiKeys.readout('focus'),
            label: 'FOCUS',
            value: _focusModeLabel(state.focusMode),
            onPrevious: focusModes.length > 1
                ? () => _host.setFocusMode(
                    focusModes[(focusIndex - 1 + focusModes.length) %
                        focusModes.length],
                  )
                : null,
            onNext: focusModes.length > 1
                ? () => _host.setFocusMode(
                    focusModes[(focusIndex + 1) % focusModes.length],
                  )
                : null,
            onTap: _openControls,
          ),
          const SizedBox(height: 3),
          Row(
            children: [
              Expanded(
                child: _mcLockChip(
                  key: UiKeys.readout('ae-lock'),
                  label: 'AE-L',
                  locked: state.aeLocked,
                  enabled: state.aeLockAvailable,
                  reason: 'AE lock is available in AE and P',
                  onTap: () => _host.setAeLock(!state.aeLocked),
                ),
              ),
              const SizedBox(width: 3),
              Expanded(
                child: _mcLockChip(
                  key: UiKeys.readout('af-lock'),
                  label: 'AF-L',
                  locked: state.focusLocked,
                  enabled: state.focusLockAvailable,
                  reason: 'This lens cannot hold a focus distance',
                  onTap: () => _host.setFocusLock(!state.focusLocked),
                ),
              ),
            ],
          ),
          const SizedBox(height: 4),
          SizedBox(
            height: 30,
            child: Material(
              color: UiTokens.autoTeal,
              child: InkWell(
                onTap: () => _host.setExposureMode('AE'),
                child: Center(
                  child: Text(
                    'AUTO',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 0.8,
                      color: mode == 'AE'
                          ? Colors.white
                          : Colors.white.withValues(alpha: 0.85),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _mcZoomRail(CameraState state, {required bool compact}) {
    return KeyedSubtree(
      key: UiKeys.rail,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          KeyedSubtree(
            key: UiKeys.zoom,
            child: ValueListenableBuilder<CameraTelemetry?>(
              valueListenable: _telemetry,
              builder: (context, _, _) =>
                  ZoomStopRail(state: state, host: _host, compact: compact),
            ),
          ),
        ],
      ),
    );
  }

  Widget _mcBottomBar(
    CameraState state, {
    required bool compact,
    bool dense = false,
    bool overlay = false,
    double? height,
  }) {
    final tool = dense
        ? 30.0
        : compact
        ? 36.0
        : 42.0;
    final record = dense
        ? 48.0
        : compact
        ? 56.0
        : 66.0;
    return Container(
      key: UiKeys.bottomBar,
      height: height ??
          (dense
              ? 64
              : compact
              ? 82
              : 90),
      color: overlay ? Colors.transparent : UiTokens.background,
      padding: const EdgeInsets.symmetric(horizontal: 6),
      child: Stack(
        alignment: Alignment.center,
        children: [
          Row(
            children: [
              _mcTool(
                key: UiKeys.controls,
                icon: Icons.tune,
                label: 'Camera controls',
                size: tool,
                onTap: _openControls,
              ),
              const SizedBox(width: 6),
              _mcTool(
                key: UiKeys.gallery,
                icon: Icons.video_library_outlined,
                label: 'Clips',
                size: tool,
                onTap: _openClips,
              ),
              const SizedBox(width: 6),
              _mcTool(
                key: UiKeys.flip,
                icon: Icons.cameraswitch_outlined,
                label: 'Switch camera',
                size: tool,
                onTap: _otherFacingCamera(state) == null
                    ? null
                    : () => _host.setCameraId(_otherFacingCamera(state)!),
              ),
              const SizedBox(width: 6),
              _mcTool(
                key: UiKeys.rotate,
                icon: Icons.screen_rotation,
                label: state.isRecording
                    ? 'Stop recording to rotate'
                    : 'Rotate display',
                size: tool,
                onTap: state.isRecording ? null : _host.toggleOrientation,
              ),
              const Spacer(),
              _metadataOverlay(state),
              const SizedBox(width: 8),
              if (state.isRecording) ...[
                _mcTool(
                  key: UiKeys.pause,
                  icon: state.isRecordingPaused
                      ? Icons.play_arrow
                      : Icons.pause,
                  label: state.isRecordingPaused
                      ? 'Resume recording'
                      : 'Pause recording',
                  size: tool,
                  onTap: state.isRecordingPaused
                      ? () => _host.resumeRecording()
                      : () => _host.pauseRecording(),
                ),
                const SizedBox(width: 6),
              ],
              Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  _RecordButton(
                    key: UiKeys.record,
                    size: record,
                    recording: state.isRecording,
                    onPressed: state.isRecording
                        ? () => _host.stopRecording()
                        : () => _host.startRecording(),
                  ),
                  const SizedBox(height: 2),
                  _recordingBadge(state),
                ],
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _singleLensStrip(CameraState state, {required bool compact}) {
    final lenses = state.lensSetLenses;
    if (lenses.isEmpty) return const SizedBox.shrink();
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () {},
      child: Container(
        key: UiKeys.singleLensStrip,
        constraints: BoxConstraints(
          maxWidth: MediaQuery.sizeOf(context).width - 24,
        ),
        padding: EdgeInsets.symmetric(horizontal: compact ? 6 : 8, vertical: 4),
        decoration: BoxDecoration(
          color: Colors.black.withValues(alpha: 0.62),
          borderRadius: BorderRadius.circular(UiTokens.radius),
          border: Border.all(color: UiTokens.glassBorder),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Text(
              'LENS',
              style: TextStyle(
                color: UiTokens.muted,
                fontSize: 8,
                fontWeight: FontWeight.w800,
                letterSpacing: 1,
              ),
            ),
            const SizedBox(width: 8),
            Flexible(
              child: ShootLensRow(
                lenses: lenses,
                single: true,
                activeCameraId: state.cameraId,
                activePhysicalCameraId: state.activePhysicalCameraId,
                editable: !state.isRecording,
                compact: compact,
                onTap: (lens) => _host.selectLens(lens.id),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _vlogProfilesCard(
    CameraState state, {
    required bool compact,
    required double maxHeight,
  }) {
    final active = activeShootProfile(state);
    final selected = state.lensSetLenses.where((lens) => lens.selected).length;
    final vlog = state.lensSetMode == 'set';
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () {},
      child: ConstrainedBox(
        constraints: BoxConstraints(maxHeight: maxHeight),
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: UiTokens.surface.withValues(alpha: 0.96),
            borderRadius: BorderRadius.circular(UiTokens.radius),
            border: Border.all(
              color: UiTokens.panelActive.withValues(alpha: 0.9),
            ),
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(
                color: UiTokens.panelActive,
                padding: const EdgeInsets.fromLTRB(9, 4, 4, 4),
                child: Row(
                  children: [
                    const Text(
                      'VLOG & PROFILES',
                      style: TextStyle(
                        color: UiTokens.onPanel,
                        fontSize: 11,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1.2,
                      ),
                    ),
                    const Spacer(),
                    IconButton(
                      tooltip: 'Close Vlog profiles',
                      padding: EdgeInsets.zero,
                      constraints: const BoxConstraints.tightFor(
                        width: 28,
                        height: 28,
                      ),
                      iconSize: 16,
                      color: UiTokens.onPanel,
                      onPressed: () =>
                          setState(() => _showVlogProfiles = false),
                      icon: const Icon(Icons.close),
                    ),
                  ],
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(10, 7, 10, 0),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text(
                      vlog ? 'VLOG · $selected LENSES' : 'SINGLE LENS',
                      style: const TextStyle(
                        color: UiTokens.accent,
                        fontSize: 10,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 0.8,
                      ),
                    ),
                    const SizedBox(height: 1),
                    Text(
                      '${active.name} · ${active.lensCount} lenses',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        color: UiTokens.text,
                        fontSize: 11,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const SizedBox(height: 2),
                    const Text(
                      'One take across the set. Save profiles in Controls.',
                      style: TextStyle(
                        color: UiTokens.muted,
                        fontSize: 9,
                        height: 1.25,
                      ),
                    ),
                  ],
                ),
              ),
              Flexible(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.fromLTRB(10, 6, 10, 8),
                  child: ShootProfilesPanel(
                    state: state,
                    host: _host,
                    compact: compact,
                  ),
                ),
              ),
              const Divider(height: 1, color: UiTokens.border),
              Align(
                alignment: Alignment.centerLeft,
                child: TextButton.icon(
                  onPressed: () {
                    setState(() => _showVlogProfiles = false);
                    _openControls();
                  },
                  icon: const Icon(Icons.tune, size: 14),
                  label: const Text(
                    'Manage in Controls',
                    style: TextStyle(fontSize: 10),
                  ),
                  style: TextButton.styleFrom(
                    foregroundColor: UiTokens.accent,
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 6,
                    ),
                    minimumSize: Size.zero,
                    tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  String _recordingFormatLabel(CameraState state) {
    final matches = state.recordingModes.where(
      (candidate) => candidate.id == state.recordingMode,
    );
    final mode = matches.isEmpty ? null : matches.first;
    final sizeLabel = switch (mode?.resolution) {
      '8K' => '8K',
      '4K' => '4K',
      '1440' => '1440p',
      '1080' => '1080p',
      '720' => '720p',
      final other => other,
    };
    return mode == null
        ? '${state.previewWidth}×${state.previewHeight} · ${state.frameRate}p'
        : '${sizeLabel ?? mode.resolution} · ${mode.fpsLabel}p';
  }

  Widget _takeCueCard(_TakeCue cue) {
    final accent = switch (cue.kind) {
      _TakeCueKind.recording => UiTokens.danger,
      _TakeCueKind.saving => UiTokens.accent,
      _TakeCueKind.saved => UiTokens.success,
    };
    final title = switch (cue.kind) {
      _TakeCueKind.recording => 'REC',
      _TakeCueKind.saving => 'Saving clip',
      _TakeCueKind.saved => 'Saved',
    };
    final detail = cue.kind == _TakeCueKind.recording
        ? cue.format
        : [
            formatDuration(cue.seconds),
            if (cue.format.isNotEmpty) cue.format,
          ].join(' · ');
    final semantics = switch (cue.kind) {
      _TakeCueKind.recording => 'Recording started',
      _TakeCueKind.saving => 'Saving clip',
      _TakeCueKind.saved => 'Clip saved · $detail',
    };
    return Semantics(
      key: UiKeys.takeCue,
      liveRegion: true,
      label: semantics,
      child: Container(
        constraints: const BoxConstraints(maxWidth: 280),
        padding: const EdgeInsets.fromLTRB(18, 12, 18, 13),
        decoration: BoxDecoration(
          color: Colors.black.withValues(alpha: 0.74),
          borderRadius: BorderRadius.circular(2),
          border: Border.all(color: accent.withValues(alpha: 0.85)),
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                switch (cue.kind) {
                  _TakeCueKind.recording => Container(
                    width: 9,
                    height: 9,
                    decoration: const BoxDecoration(
                      shape: BoxShape.circle,
                      color: UiTokens.danger,
                    ),
                  ),
                  _TakeCueKind.saving => SizedBox(
                    width: 14,
                    height: 14,
                    child: CircularProgressIndicator(
                      strokeWidth: 2,
                      color: accent,
                    ),
                  ),
                  _TakeCueKind.saved => Icon(
                    Icons.check_circle_outline,
                    size: 17,
                    color: accent,
                  ),
                },
                const SizedBox(width: 8),
                Text(
                  title,
                  style: TextStyle(
                    color: accent,
                    fontSize: 15,
                    fontWeight: FontWeight.w800,
                    letterSpacing: 0.6,
                  ),
                ),
              ],
            ),
            if (detail.isNotEmpty) ...[
              const SizedBox(height: 3),
              Text(
                detail,
                textAlign: TextAlign.center,
                style: const TextStyle(
                  color: UiTokens.text,
                  fontSize: 11,
                  fontWeight: FontWeight.w600,
                  fontFeatures: UiTokens.tabular,
                ),
              ),
            ],
            if (cue.fileName != null) ...[
              const SizedBox(height: 2),
              Text(
                cue.fileName!,
                textAlign: TextAlign.center,
                style: const TextStyle(
                  color: UiTokens.muted,
                  fontSize: 9,
                  fontFeatures: UiTokens.tabular,
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }

  Widget _mcLabel(String text) {
    return Text(
      text,
      style: TextStyle(
        fontSize: 9,
        fontWeight: FontWeight.w700,
        letterSpacing: 1.4,
        color: Colors.white.withValues(alpha: 0.75),
      ),
    );
  }

  Widget _mcTool({
    Key? key,
    required IconData icon,
    required String label,
    required double size,
    VoidCallback? onTap,
    bool selected = false,
  }) {
    return Semantics(
      button: true,
      selected: selected,
      label: label,
      child: GlassIconButton(
        key: key,
        icon: icon,
        tooltip: label,
        size: size,
        iconSize: size * 0.46,
        selected: selected,
        onPressed: onTap,
      ),
    );
  }

  Widget _mcLockChip({
    Key? key,
    required String label,
    required bool locked,
    required bool enabled,
    required String reason,
    required VoidCallback onTap,
  }) {
    final color = !enabled
        ? UiTokens.muted
        : locked
        ? UiTokens.accent
        : Colors.white;
    return Semantics(
      key: key,
      button: true,
      selected: locked,
      enabled: enabled,
      label: label == 'AE-L' ? 'AE lock' : 'Focus lock',
      child: Tooltip(
        message: !enabled
            ? reason
            : locked
            ? 'Tap to release'
            : 'Tap to hold',
        child: Material(
          color: locked ? UiTokens.selectedFill : UiTokens.chromeDark,
          child: InkWell(
            onTap: enabled ? onTap : null,
            child: Container(
              height: 24,
              alignment: Alignment.center,
              decoration: BoxDecoration(
                border: Border.all(
                  color: locked
                      ? UiTokens.accent
                      : Colors.white.withValues(alpha: 0.18),
                ),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(
                    locked ? Icons.lock : Icons.lock_open_outlined,
                    size: 10,
                    color: color,
                  ),
                  const SizedBox(width: 3),
                  Text(
                    label,
                    style: TextStyle(
                      fontSize: 9,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 0.4,
                      color: color,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _mcModeChip(String value, bool selected, VoidCallback onTap) {
    return Semantics(
      button: true,
      selected: selected,
      label: 'Exposure mode $value',
      child: Material(
        color: selected ? UiTokens.selectedFill : UiTokens.chromeDark,
        child: InkWell(
          onTap: onTap,
          child: Container(
            height: 26,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              border: Border.all(color: Colors.white.withValues(alpha: 0.18)),
            ),
            child: Text(
              value,
              style: TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w800,
                color: selected ? Colors.white : UiTokens.text,
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _mcStepPill({
    Key? key,
    required String label,
    required String value,
    VoidCallback? onMinus,
    VoidCallback? onPlus,
    required VoidCallback onTap,
  }) {
    return KeyedSubtree(
      key: key,
      child: Row(
        children: [
          _mcStepButton(Icons.remove, onMinus),
          Expanded(
            child: Material(
              color: UiTokens.chrome,
              child: InkWell(
                onTap: onTap,
                child: Container(
                  height: 32,
                  padding: const EdgeInsets.symmetric(horizontal: 6),
                  child: Row(
                    children: [
                      Text(
                        label,
                        style: const TextStyle(
                          fontSize: 8,
                          fontWeight: FontWeight.w700,
                          color: Color(0xFF5A5A5A),
                        ),
                      ),
                      const Spacer(),
                      Text(
                        value,
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w800,
                          fontFeatures: UiTokens.tabular,
                          color: onMinus == null && onPlus == null
                              ? const Color(0xFF8A8A8A)
                              : UiTokens.onChrome,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
          _mcStepButton(Icons.add, onPlus),
        ],
      ),
    );
  }

  Widget _mcStepButton(IconData icon, VoidCallback? onTap) {
    return SizedBox(
      width: 28,
      height: 32,
      child: Material(
        color: UiTokens.chromeDark,
        shape: const CircleBorder(),
        child: InkWell(
          customBorder: const CircleBorder(),
          onTap: onTap,
          child: Icon(
            icon,
            size: 15,
            color: onTap == null
                ? UiTokens.muted.withValues(alpha: 0.35)
                : UiTokens.text,
          ),
        ),
      ),
    );
  }

  Widget _mcCyclePill({
    Key? key,
    required String label,
    required String value,
    VoidCallback? onPrevious,
    VoidCallback? onNext,
    required VoidCallback onTap,
  }) {
    return KeyedSubtree(
      key: key,
      child: Row(
        children: [
          _mcStepButton(Icons.chevron_left, onPrevious),
          Expanded(
            child: Material(
              color: UiTokens.chrome,
              child: InkWell(
                onTap: onTap,
                child: Container(
                  height: 30,
                  padding: const EdgeInsets.symmetric(horizontal: 6),
                  child: Row(
                    children: [
                      Text(
                        label,
                        style: const TextStyle(
                          fontSize: 8,
                          fontWeight: FontWeight.w700,
                          color: Color(0xFF5A5A5A),
                        ),
                      ),
                      const SizedBox(width: 6),
                      Expanded(
                        child: Align(
                          alignment: Alignment.centerRight,
                          child: FittedBox(
                            fit: BoxFit.scaleDown,
                            alignment: Alignment.centerRight,
                            child: Text(
                              value,
                              style: const TextStyle(
                                fontSize: 10,
                                fontWeight: FontWeight.w800,
                                color: UiTokens.onChrome,
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
          _mcStepButton(Icons.chevron_right, onNext),
        ],
      ),
    );
  }

  String _focusModeLabel(String mode) => switch (mode) {
    'continuous' => 'CAF',
    'auto' => 'AF',
    'manual' => 'MF',
    _ => humanizeWireValue(mode).toUpperCase(),
  };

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

  Widget _viewfinderQuality(CameraState state, {bool compact = false}) {
    final output = state.previewOutputWidth > 0
        ? '${state.previewOutputWidth}×${state.previewOutputHeight}'
        : '—';
    final label = switch (state.previewQuality) {
      '1080' => '1080p',
      '720' => '720p',
      _ => 'Full',
    };
    return PopupMenuButton<String>(
      key: UiKeys.viewfinderQuality,
      tooltip: 'Viewfinder quality $label · preview $output',
      color: UiTokens.surfaceRaised,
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
          'Viewfinder Full',
          'Preview $output · recording size',
          state.previewQuality == 'full',
        ),
        _qualityItem(
          '1080',
          'Viewfinder 1080p',
          'Cap the viewfinder at 1080 high',
          state.previewQuality == '1080',
        ),
        _qualityItem(
          '720',
          'Viewfinder 720p',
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
      child: SizedBox(
        width: compact ? 34 : 38,
        height: compact ? 34 : 38,
        child: GlassSurface(
          radius: compact ? 34 : 38,
          tint: UiTokens.chromeDark,
          child: Icon(
            Icons.visibility_outlined,
            size: (compact ? 34 : 38) * 0.46,
            color: UiTokens.text,
          ),
        ),
      ),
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
      child: Texture(
        textureId: _textureId!,
        filterQuality: FilterQuality.medium,
      ),
    );
    if (turns != 0) {
      texture = RotatedBox(quarterTurns: turns, child: texture);
    }

    return Align(
      alignment: Alignment.center,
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
    final dense = MediaQuery.sizeOf(context).height < 480;
    final compact =
        MediaQuery.sizeOf(context).width < 720 ||
        MediaQuery.sizeOf(context).height < 560;

    final preview = SwipeUpDetector(
      onSwipeUp: _openControls,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapUp: (details) {
          final (x, y) = normalize(details.localPosition);
          _focusAt(x, y, turns, details.localPosition);
        },
        onScaleStart: (_) => _scaleStartZoom = state.zoomRatio,
        onScaleUpdate: (details) {
          if (details.pointerCount < 2) {
            final mode = state.focusAreaMode;
            if (mode == 'zone' || mode == 'spot') {
              final (nx, ny) = normalize(details.localFocalPoint);
              final (x, y) = switch (turns % 4) {
                1 => (ny, 1 - nx),
                2 => (1 - nx, 1 - ny),
                3 => (1 - ny, nx),
                _ => (nx, ny),
              };
              setState(() => _focusAreaCenter = Offset(nx, ny));
              _host.setFocusPoint(x, y);
            }
            return;
          }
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
            ValueListenableBuilder<CameraTelemetry?>(
              valueListenable: _telemetry,
              builder: (context, telemetry, _) {
                final recording = telemetry?.isRecording ?? state.isRecording;
                if (!recording) return const SizedBox.shrink();
                return IgnorePointer(
                  child: Container(
                    decoration: BoxDecoration(
                      border: Border.all(color: UiTokens.danger, width: 3),
                    ),
                  ),
                );
              },
            ),
            if (_showGuides)
              IgnorePointer(
                child: CustomPaint(painter: GuidesPainter(_guideType)),
              ),
            if (_showLevel)
              Positioned.fill(
                child: IgnorePointer(
                  child: ValueListenableBuilder<LevelTelemetry?>(
                    valueListenable: _level,
                    builder: (context, level, _) => CustomPaint(
                      painter: LevelPainter(
                        level?.rollDegrees ?? 0,
                        available: level?.available ?? false,
                      ),
                    ),
                  ),
                ),
              ),
            if (state.falseColor)
              const Positioned(
                top: 8,
                right: 8,
                child: IgnorePointer(child: FalseColorLegend()),
              ),
            Positioned.fill(
              child: IgnorePointer(
                child: Center(
                  child: ValueListenableBuilder<_TakeCue?>(
                    valueListenable: _takeCue,
                    builder: (context, cue, _) => AnimatedSwitcher(
                      duration: const Duration(milliseconds: 160),
                      child: cue == null
                          ? const SizedBox.shrink()
                          : KeyedSubtree(
                              key: ValueKey(cue.kind),
                              child: _takeCueCard(cue),
                            ),
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );

    final railWidth = (size.width * (compact ? 0.27 : 0.22)).clamp(132.0, 224.0);
    final zoomWidth = (size.width * 0.10).clamp(68.0, 112.0);
    return Stack(
      fit: StackFit.expand,
      children: [
        preview,
        if (!_sheetOpen)
          Positioned(
            left: 0,
            right: 0,
            top: 6,
            child: Center(child: _toolMenu(state)),
          ),
        if (!_sheetOpen)
          Positioned(
            right: 6,
            top: 6,
            child: _viewfinderQuality(state, compact: true),
          ),
        if (!_sheetOpen)
          Positioned(
            left: 6,
            top: 6,
            width: railWidth,
            height: (_showHistogram || _showWaveform)
                ? size.height * (size.height < 360 ? 0.72 : 0.54)
                : size.height - 12,
            child: FittedBox(
              fit: BoxFit.scaleDown,
              alignment: Alignment.topLeft,
              child: ValueListenableBuilder<CameraTelemetry?>(
                valueListenable: _telemetry,
                builder: (context, _, _) => _mcExposureColumn(
                  state,
                  compact: compact,
                  width: railWidth,
                ),
              ),
            ),
          ),
        if (!_sheetOpen)
          Positioned(
            right: 6,
            top: 48,
            bottom: 6,
            width: zoomWidth,
            child: Align(
              alignment: Alignment.centerRight,
              child: FittedBox(
                fit: BoxFit.scaleDown,
                alignment: Alignment.centerRight,
                child: _mcZoomRail(state, compact: compact),
              ),
            ),
          ),
        if (_showVlogProfiles)
          Positioned(
            top: dense ? 48 : 6,
            right: 104,
            width: math.max(200.0, math.min(300.0, size.width - 116)),
            child: _vlogProfilesCard(
              state,
              compact: compact,
              maxHeight: size.height - (dense ? 54 : 12),
            ),
          ),
        if (!_sheetOpen && state.lensSetMode != 'set')
          Positioned(
            left: 8,
            right: 8,
            bottom: 8,
            child: Center(child: _singleLensStrip(state, compact: compact)),
          ),
        if (!_sheetOpen && (_showHistogram || _showWaveform))
          Positioned(
            left: 8,
            bottom: 8,
            width:
                ((size.height < 360
                            ? (size.width *
                                      ((_showHistogram && _showWaveform)
                                          ? 0.5
                                          : 0.25))
                                  .clamp(110.0, 260.0)
                            : (size.width * 0.36).clamp(120.0, 190.0)) *
                        _monitorScale)
                    .clamp(90.0, size.width * 0.55),
            child: IgnorePointer(
              child: Opacity(
                opacity: _monitorOpacity.clamp(0.3, 1.0),
                child: ValueListenableBuilder<CameraTelemetry?>(
                  valueListenable: _telemetry,
                  builder: (context, _, _) =>
                      _monitorOverlay(state, compact: size.height < 360),
                ),
              ),
            ),
          ),
        if (!_sheetOpen &&
            (state.focusAreaMode == 'wide' ||
                state.focusAreaMode == 'center' ||
                state.focusAreaMode == 'zone' ||
                state.focusAreaMode == 'spot')) ...[
          Builder(
            builder: (context) {
              final fraction = switch (state.focusAreaMode) {
                'wide' => 0.80,
                'center' => 0.18,
                'zone' => 0.30,
                _ => 0.10,
              };
              final side = size.shortestSide * fraction;
              final center = state.focusAreaMode == 'center' ||
                      state.focusAreaMode == 'wide'
                  ? const Offset(0.5, 0.5)
                  : _focusAreaCenter;
              final left = (center.dx * size.width - side / 2)
                  .clamp(0.0, size.width - side);
              final top = (center.dy * size.height - side / 2)
                  .clamp(0.0, size.height - side);
              final color = state.afState == 'focused'
                  ? UiTokens.danger
                  : UiTokens.success;
              return Positioned(
                left: left,
                top: top,
                child: IgnorePointer(
                  child: Container(
                    width: side,
                    height: side,
                    decoration: BoxDecoration(
                      border: Border.all(color: color, width: 2),
                    ),
                  ),
                ),
              );
            },
          ),
        ],
        if (_focusReticle != null)
          Positioned(
            left: (_focusReticle!.dx - 36).clamp(0.0, size.width - 72),
            top: (_focusReticle!.dy - 36).clamp(0.0, size.height - 72),
            child: IgnorePointer(
              child: Container(
                width: 72,
                height: 72,
                decoration: BoxDecoration(
                  border: Border.all(color: UiTokens.accent, width: 2.5),
                  color: Colors.black.withValues(alpha: 0.08),
                ),
              ),
            ),
          ),
      ],
    );
  }

  void _focusAt(double dx, double dy, int turns, Offset reticle) {
    final (x, y) = switch (turns % 4) {
      1 => (dy, 1 - dx),
      2 => (1 - dx, 1 - dy),
      3 => (1 - dy, dx),
      _ => (dx, dy),
    };
    final mode = _state?.focusAreaMode ?? 'wide';
    _host.setFocusPoint(x, y);
    _focusReticleTimer?.cancel();
    if (mode == 'zone' || mode == 'spot') {
      setState(() {
        _focusAreaCenter = Offset(dx, dy);
        _focusReticle = null;
      });
      return;
    }
    if (mode == 'center') {
      setState(() => _focusReticle = null);
      return;
    }
    setState(() => _focusReticle = reticle);
    _focusReticleTimer = Timer(const Duration(milliseconds: 900), () {
      if (mounted) setState(() => _focusReticle = null);
    });
  }

  Widget _monitorOverlay(CameraState state, {bool compact = false}) {
    final chartHeight = (compact ? 30.0 : 44.0) * _monitorScale;
    final histogram = _monitorCard(
      'HISTOGRAM',
      SizedBox(
        height: chartHeight,
        child: CustomPaint(
          painter: HistogramPainter(state.histogram),
          size: Size.infinite,
        ),
      ),
      compact: compact,
    );
    final waveform = _monitorCard(
      'WAVEFORM',
      SizedBox(
        height: chartHeight,
        child: CustomPaint(
          painter: WaveformPainter(
            state.waveform,
            state.waveformColumns,
            state.waveformBins,
          ),
          size: Size.infinite,
        ),
      ),
      compact: compact,
    );
    if (compact && _showHistogram && _showWaveform) {
      return Row(
        key: UiKeys.monitors,
        children: [
          Expanded(child: histogram),
          const SizedBox(width: 3),
          Expanded(child: waveform),
        ],
      );
    }
    return Column(
      key: UiKeys.monitors,
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (_showHistogram) histogram,
        if (_showHistogram && _showWaveform) const SizedBox(height: 4),
        if (_showWaveform) waveform,
      ],
    );
  }

  Widget _monitorCard(String title, Widget child, {bool compact = false}) {
    return Container(
      width: double.infinity,
      padding: compact
          ? const EdgeInsets.all(4)
          : const EdgeInsets.fromLTRB(8, 6, 8, 6),
      decoration: BoxDecoration(
        color: Colors.black.withValues(alpha: 0.62),
        borderRadius: BorderRadius.circular(UiTokens.radius),
        border: Border.all(color: UiTokens.glassBorder),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (!compact) ...[
            Text(
              title,
              style: Theme.of(context).textTheme.labelSmall
                  ?.copyWith(fontSize: 8),
            ),
            const SizedBox(height: 2),
          ],
          child,
        ],
      ),
    );
  }
}

class _StateListener implements SlateCamFlutterApi {
  _StateListener(
    this._onState,
    this._onTelemetry,
    this._onAudio,
    this._onLevel,
  );

  final void Function(CameraState) _onState;
  final void Function(CameraTelemetry) _onTelemetry;
  final void Function(AudioTelemetry) _onAudio;
  final void Function(LevelTelemetry) _onLevel;

  @override
  Future<void> onState(CameraState state) async => _onState(state);

  @override
  Future<void> onTelemetry(CameraTelemetry telemetry) async =>
      _onTelemetry(telemetry);

  @override
  Future<void> onAudio(AudioTelemetry audio) async => _onAudio(audio);

  @override
  Future<void> onLevel(LevelTelemetry level) async => _onLevel(level);
}

enum _TakeCueKind { recording, saving, saved }

class _TakeCue {
  const _TakeCue(
    this.kind, {
    this.seconds = 0,
    this.format = '',
    this.fileName,
  });

  final _TakeCueKind kind;
  final int seconds;
  final String format;
  final String? fileName;
}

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
