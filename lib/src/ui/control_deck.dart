import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart';

import '../pigeon/slatecam.g.dart';
import 'painters.dart';
import 'shoot_profiles.dart';
import 'ui_keys.dart';
import 'ui_tokens.dart';
import 'widgets.dart';

const _angleOptions = [45.0, 90.0, 180.0, 270.0, 360.0];

class _RateOption {
  const _RateOption(this.label, this.nominal, {this.ntsc = false});

  final String label;
  final int nominal;
  final bool ntsc;
}

const _frameRateOptions = [
  _RateOption('23.976', 24, ntsc: true),
  _RateOption('24', 24),
  _RateOption('25', 25),
  _RateOption('29.97', 30, ntsc: true),
  _RateOption('30', 30),
  _RateOption('48', 48),
  _RateOption('50', 50),
  _RateOption('59.94', 60, ntsc: true),
  _RateOption('60', 60),
  _RateOption('100', 100),
  _RateOption('120', 120),
  _RateOption('200', 200),
  _RateOption('240', 240),
];

const _gammaOptions = <String, String>{
  'standard': 'Standard',
  'flat': 'Flat',
  'movie': 'Movie',
  'still': 'Still',
  'cine1': 'Cine1',
  'cine2': 'Cine2',
  'cine3': 'Cine3',
  'cine4': 'Cine4',
  'itu709': 'ITU709',
  'itu709_800': 'ITU709(800%)',
  'scinetone': 'S-Cinetone',
};

const _blackGammaRangeOptions = <String, String>{
  'wide': 'Wide',
  'middle': 'Middle',
  'narrow': 'Narrow',
};

const _kneeModeOptions = <String, String>{'auto': 'Auto', 'manual': 'Manual'};

const _kneeSensitivityOptions = <String, String>{
  'high': 'High',
  'mid': 'Mid',
  'low': 'Low',
};

const _colorModeOptions = <String, String>{
  'movie': 'Movie',
  'still': 'Still',
  'cinema': 'Cinema',
  'sgamut_cine': 'S-Gamut/Cine',
  'eos_v5': 'EOS Color v5',
  'pro': 'Pro',
  'itu709_matrix': 'ITU709 Matrix',
  'mono': 'B & W',
  'bt2020': 'BT.2020',
  'bt709': '709',
};

class ControlDeck extends StatefulWidget {
  const ControlDeck({
    super.key,
    required this.state,
    required this.host,
    required this.onClose,
    required this.onCloseCamera,
    required this.onOpenClips,
    required this.showGuides,
    required this.onGuidesChanged,
    required this.guideType,
    required this.onGuideTypeChanged,
    required this.showHistogram,
    required this.monitorScale,
    required this.onMonitorScaleChanged,
    required this.monitorOpacity,
    required this.onMonitorOpacityChanged,
    required this.onHistogramChanged,
    required this.showWaveform,
    required this.onWaveformChanged,
    required this.showLevel,
    required this.onLevelChanged,
    required this.telemetry,
    required this.audio,
    this.sidePanel = false,
  });

  final CameraState state;
  final SlateCamHostApi host;
  final VoidCallback onClose;
  final VoidCallback onCloseCamera;
  final VoidCallback onOpenClips;
  final bool showGuides;
  final ValueChanged<bool> onGuidesChanged;
  final GuideType guideType;
  final ValueChanged<GuideType> onGuideTypeChanged;
  final bool showHistogram;
  final double monitorScale;
  final ValueChanged<double> onMonitorScaleChanged;
  final double monitorOpacity;
  final ValueChanged<double> onMonitorOpacityChanged;
  final ValueChanged<bool> onHistogramChanged;
  final bool showWaveform;
  final ValueChanged<bool> onWaveformChanged;
  final bool showLevel;
  final ValueChanged<bool> onLevelChanged;
  final ValueListenable<CameraTelemetry?> telemetry;
  final ValueListenable<AudioTelemetry?> audio;

  final bool sidePanel;

  @override
  State<ControlDeck> createState() => _ControlDeckState();
}

class _ControlDeckState extends State<ControlDeck> {
  final ScrollController _scrollController = ScrollController();
  double? _isoDraft;
  double? _shutterDraft;
  double? _focusDioptersDraft;
  int _focusPullDurationMs = 2000;
  double? _wbKelvinDraft;
  double? _wbTintDraft;
  final Map<String, double> _profileDrafts = {};
  double? _peakingSensitivityDraft;
  double? _peakingStrengthDraft;
  double? _audioGainDraft;

  CameraState get state => widget.state;

  @override
  void didUpdateWidget(covariant ControlDeck oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.state.iso != state.iso) _isoDraft = null;
    if (oldWidget.state.shutterNs != state.shutterNs) _shutterDraft = null;
    if (oldWidget.state.focusMode != state.focusMode) {
      _focusDioptersDraft = null;
    }
    if (oldWidget.state.whiteBalanceKelvin != state.whiteBalanceKelvin) {
      _wbKelvinDraft = null;
    }
    if (oldWidget.state.whiteBalanceTint != state.whiteBalanceTint) {
      _wbTintDraft = null;
    }
    if (oldWidget.state.profileSettings != state.profileSettings) {
      _profileDrafts.clear();
    }
    if (oldWidget.state.peakingSensitivity != state.peakingSensitivity) {
      _peakingSensitivityDraft = null;
    }
    if (oldWidget.state.peakingStrength != state.peakingStrength) {
      _peakingStrengthDraft = null;
    }
    if (oldWidget.state.audioGainDb != state.audioGainDb) {
      _audioGainDraft = null;
    }
  }

  double get _iso => _isoDraft ?? state.iso.toDouble();
  double get _shutter => _shutterDraft ?? state.shutterNs.toDouble();
  double get _focusDiopters =>
      _focusDioptersDraft ?? state.focusDiopters.toDouble();
  double get _peakingSensitivity =>
      _peakingSensitivityDraft ?? state.peakingSensitivity;
  double get _peakingStrength => _peakingStrengthDraft ?? state.peakingStrength;
  double get _wbKelvin => _wbKelvinDraft ?? state.whiteBalanceKelvin.toDouble();
  double get _wbTint => _wbTintDraft ?? state.whiteBalanceTint.toDouble();
  double get _audioGain => _audioGainDraft ?? state.audioGainDb;

  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () {},
      child: Semantics(
        container: true,
        label: 'Camera controls',
        child: GlassSurface(
          key: UiKeys.sheet,
          borderRadius: widget.sidePanel
              ? const BorderRadius.horizontal(
                  left: Radius.circular(UiTokens.barRadius),
                )
              : const BorderRadius.vertical(
                  top: Radius.circular(UiTokens.barRadius),
                ),
          tint: UiTokens.surface.withValues(alpha: 0.55),
          blurred: false,
          child: Column(
            children: [
              if (!widget.sidePanel) _sheetHandle(),
              _closeDrag(child: _fixedHeader(context)),
              const Divider(height: 1, color: UiTokens.border),
              Expanded(
                child: SingleChildScrollView(
                  key: UiKeys.sheetScroll,
                  controller: _scrollController,
                  padding: const EdgeInsets.fromLTRB(12, 12, 12, 20),
                  child: LayoutBuilder(
                    builder: (context, constraints) {
                      final primary = <Widget>[
                        if (state.recordingError != null)
                          _recordingErrorCard(context),
                        _shootSetCard(context),
                        _modeCard(context),
                        ValueListenableBuilder<CameraTelemetry?>(
                          valueListenable: widget.telemetry,
                          builder: (context, _, _) => _exposureCard(context),
                        ),
                        _focusCard(context),
                      ];
                      final secondary = <Widget>[
                        _audioCard(context),
                        _lookCard(context),
                        _whiteBalanceCard(context),
                      ];
                      final tertiary = <Widget>[
                        _monitorCard(context),
                        _processingCard(context),
                      ];
                      Widget columns;
                      if (constraints.maxWidth < 520) {
                        columns = Column(
                          children: [...primary, ...secondary, ...tertiary],
                        );
                      } else if (constraints.maxWidth >= 720) {
                        final width = (constraints.maxWidth - 16) / 3;
                        columns = Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            SizedBox(
                              width: width,
                              child: Column(children: primary),
                            ),
                            const SizedBox(width: 8),
                            SizedBox(
                              width: width,
                              child: Column(children: secondary),
                            ),
                            const SizedBox(width: 8),
                            SizedBox(
                              width: width,
                              child: Column(children: tertiary),
                            ),
                          ],
                        );
                      } else {
                        final width = (constraints.maxWidth - 8) / 2;
                        columns = Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            SizedBox(
                              width: width,
                              child: Column(children: [...primary]),
                            ),
                            const SizedBox(width: 8),
                            SizedBox(
                              width: width,
                              child: Column(
                                children: [
                                  ...secondary,
                                  _monitorCard(context),
                                  _processingCard(context),
                                ],
                              ),
                            ),
                          ],
                        );
                      }
                      return Column(children: [columns, _deviceCard(context)]);
                    },
                  ),
                ),
              ),
              SafeArea(top: false, child: _footer(context)),
            ],
          ),
        ),
      ),
    );
  }

  Widget _sheetHandle() {
    return GestureDetector(
      key: UiKeys.sheetHandle,
      behavior: HitTestBehavior.opaque,
      onVerticalDragEnd: (details) {
        if ((details.primaryVelocity ?? 0) > 180) widget.onClose();
      },
      child: Padding(
        padding: const EdgeInsets.only(top: 8, bottom: 2),
        child: Center(
          child: Container(
            width: 36,
            height: 4,
            decoration: BoxDecoration(
              color: UiTokens.muted.withValues(alpha: 0.45),
              borderRadius: BorderRadius.circular(999),
            ),
          ),
        ),
      ),
    );
  }

  Widget _closeDrag({required Widget child}) {
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onVerticalDragEnd: (details) {
        if ((details.primaryVelocity ?? 0) > 180) widget.onClose();
      },
      onHorizontalDragEnd: widget.sidePanel
          ? (details) {
              if ((details.primaryVelocity ?? 0) > 180) widget.onClose();
            }
          : null,
      child: child,
    );
  }

  Widget _fixedHeader(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(10, 8, 4, 6),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              KeyedSubtree(key: UiKeys.sheetRecord, child: _recordCircle()),
              const SizedBox(width: 6),
              KeyedSubtree(
                key: UiKeys.chip('shoot', 'single'),
                child: _shootCircle('single', 'S'),
              ),
              const SizedBox(width: 4),
              KeyedSubtree(
                key: UiKeys.chip('shoot', 'set'),
                child: _shootCircle('set', 'V'),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: [
                      for (final id in state.cameraIds)
                        Padding(
                          padding: const EdgeInsets.only(right: 2),
                          child: _lensCircle(id),
                        ),
                    ],
                  ),
                ),
              ),
              GlassIconButton(
                key: UiKeys.gallery,
                icon: Icons.video_library_outlined,
                tooltip: 'Clips',
                size: 36,
                iconSize: 18,
                onPressed: widget.onOpenClips,
              ),
              const SizedBox(width: 4),
              GlassIconButton(
                key: UiKeys.close,
                icon: Icons.keyboard_arrow_down,
                tooltip: 'Close controls',
                size: 36,
                iconSize: 22,
                onPressed: widget.onClose,
              ),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            '${state.lensSetMode == 'set' ? 'VLOG' : 'SINGLE'} · '
            '$_displayWidth×$_displayHeight · '
            '${_currentMode?.fpsLabel ?? state.frameRate} fps · '
            '${_deliveryLabel(state)}',
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 10,
              letterSpacing: 0.3,
              color: UiTokens.muted,
            ),
          ),
        ],
      ),
    );
  }

  Widget _recordCircle() {
    final recording = state.isRecording;
    return Semantics(
      button: true,
      label: recording ? 'stop recording' : 'start recording',
      child: Tooltip(
        message: recording ? 'Stop recording' : 'Record',
        child: Material(
          color: Colors.transparent,
          shape: const CircleBorder(),
          child: InkWell(
            customBorder: const CircleBorder(),
            onTap: recording
                ? () => widget.host.stopRecording()
                : () => widget.host.startRecording(),
            child: Container(
              width: 44,
              height: 44,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: recording ? UiTokens.danger : UiTokens.surfaceRaised,
                border: Border.all(
                  color: recording ? UiTokens.danger : UiTokens.accent,
                  width: 2,
                ),
              ),
              child: Center(
                child: recording
                    ? Container(
                        width: 13,
                        height: 13,
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(2),
                        ),
                      )
                    : Container(
                        width: 16,
                        height: 16,
                        decoration: const BoxDecoration(
                          color: UiTokens.danger,
                          shape: BoxShape.circle,
                        ),
                      ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _shootCircle(String mode, String letter) {
    final selected = state.lensSetMode == mode;
    return Semantics(
      button: true,
      selected: selected,
      label: mode == 'set' ? 'Vlog mode' : 'Single lens mode',
      child: Tooltip(
        message: mode == 'set' ? 'Vlog (multi-lens)' : 'Single lens',
        child: Material(
          color: Colors.transparent,
          shape: const CircleBorder(),
          child: InkWell(
            customBorder: const CircleBorder(),
            onTap: () => widget.host.setLensSetMode(mode),
            child: SizedBox(
              width: 44,
              height: 44,
              child: Center(
                child: Container(
                  width: 34,
                  height: 34,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: selected ? UiTokens.accent : UiTokens.surfaceRaised,
                    border: Border.all(
                      color: selected ? UiTokens.accent : UiTokens.border,
                    ),
                  ),
                  child: Text(
                    letter,
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w900,
                      color: selected ? UiTokens.background : UiTokens.text,
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _lensCircle(String id) {
    final selected = id == state.cameraId;
    return Semantics(
      key: UiKeys.lensCircle(id),
      button: true,
      selected: selected,
      label: 'camera $id',
      child: Tooltip(
        message: _cameraLabel(id),
        child: Material(
          color: Colors.transparent,
          shape: const CircleBorder(),
          child: InkWell(
            customBorder: const CircleBorder(),
            onTap: () => widget.host.setCameraId(id),
            child: SizedBox(
              width: 44,
              height: 44,
              child: Center(
                child: Container(
                  width: 34,
                  height: 34,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: selected ? UiTokens.accent : UiTokens.surfaceRaised,
                    border: Border.all(
                      color: selected ? UiTokens.accent : UiTokens.border,
                    ),
                  ),
                  child: Text(
                    _lensBadge(id),
                    style: TextStyle(
                      fontSize: 10,
                      fontWeight: FontWeight.w900,
                      color: selected ? UiTokens.background : UiTokens.text,
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  String _lensBadge(String id) {
    var facing = '';
    for (final lens in state.lensSetLenses) {
      if (lens.id == id) {
        facing = lens.facing;
        break;
      }
    }
    if (facing.isEmpty) {
      final label = _cameraLabel(id).toLowerCase();
      if (label.contains('front')) {
        facing = 'front';
      } else if (label.contains('back')) {
        facing = 'back';
      }
    }
    final letter = switch (facing) {
      'front' => 'F',
      'back' => 'B',
      _ => 'C',
    };
    return '$letter$id';
  }

  Widget _modeCard(BuildContext context) {
    final current = _currentMode;
    if (current == null) {
      return DeckCard(
        key: UiKeys.card('recording'),
        title: 'Video format',
        tint: UiTokens.cardRecording,
        child: Text(
          'No recording modes reported.',
          style: Theme.of(context).textTheme.bodySmall,
        ),
      );
    }

    final resolution = current.resolution;
    final wide = current.aspect == '16:9';

    final resolutions =
        state.recordingModes
            .where(
              (mode) =>
                  (mode.enabled && mode.aspect == current.aspect) ||
                  mode.resolution == resolution,
            )
            .map((mode) => mode.resolution)
            .toSet()
            .toList()
          ..sort((a, b) => _resolutionRank(a).compareTo(_resolutionRank(b)));

    final aspects = state.recordingModes
        .where((mode) => mode.enabled)
        .map((mode) => mode.aspect)
        .toSet();

    final supportedRates = state.recordingModes
        .where(
          (mode) =>
              mode.enabled &&
              mode.resolution == resolution &&
              (mode.aspect == '16:9') == wide,
        )
        .map((mode) => mode.fpsLabel)
        .toSet()
        .toList();
    final rateReasons = <String, String>{};
    for (final mode in state.recordingModes) {
      if (mode.enabled ||
          mode.reason.isEmpty ||
          mode.resolution != resolution ||
          (mode.aspect == '16:9') != wide) {
        continue;
      }
      rateReasons.putIfAbsent(mode.fpsLabel, () => mode.reason);
    }
    final rateOptions = <_RateOption>[..._frameRateOptions];
    for (final label in supportedRates) {
      if (rateOptions.any((option) => option.label == label)) continue;
      final mode = state.recordingModes.firstWhere(
        (mode) => mode.fpsLabel == label,
      );
      rateOptions.add(_RateOption(label, mode.fps.toInt(), ntsc: mode.ntsc));
    }
    if (rateOptions.every((option) => option.label != current.fpsLabel)) {
      rateOptions.add(
        _RateOption(current.fpsLabel, current.fps.toInt(), ntsc: current.ntsc),
      );
    }
    rateOptions.sort((a, b) {
      final av = a.ntsc ? a.nominal * 1000 / 1001 : a.nominal.toDouble();
      final bv = b.ntsc ? b.nominal * 1000 / 1001 : b.nominal.toDouble();
      return av.compareTo(bv);
    });

    final depths = state.recordingModes
        .where(
          (mode) =>
              mode.enabled &&
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel,
        )
        .map((mode) => mode.bitDepth)
        .toSet();
    final depthOptions = state.recordingModes
        .where(
          (mode) =>
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel,
        )
        .map((mode) => mode.bitDepth)
        .toSet();

    final codecs = state.recordingModes
        .where(
          (mode) =>
              mode.enabled &&
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel &&
              mode.bitDepth == current.bitDepth,
        )
        .map((mode) => mode.codec)
        .toSet();
    final codecOptions = state.recordingModes
        .where(
          (mode) =>
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel &&
              mode.bitDepth == current.bitDepth,
        )
        .map((mode) => mode.codec)
        .toSet();
    final transfers = state.recordingModes
        .where(
          (mode) =>
              mode.enabled &&
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel &&
              mode.bitDepth == current.bitDepth &&
              mode.codec == current.codec,
        )
        .map((mode) => mode.transfer)
        .toSet();
    final transferOptions = state.recordingModes
        .where(
          (mode) =>
              mode.resolution == resolution &&
              mode.aspect == current.aspect &&
              mode.fpsLabel == current.fpsLabel &&
              mode.bitDepth == current.bitDepth &&
              mode.codec == current.codec,
        )
        .map((mode) => mode.transfer)
        .toSet();
    final hlgReason = state.hlgReason.isNotEmpty
        ? state.hlgReason
        : _reasonFor(
            resolution: resolution,
            aspect: current.aspect,
            fpsLabel: current.fpsLabel,
            bitDepth: 10,
            codec: 'hevc',
            transfer: 'hlg',
          );

    return DeckCard(
      key: UiKeys.card('recording'),
      title: 'Video format',
      tint: UiTokens.cardRecording,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (resolutions.length > 1)
            _modeRow('Resolution', [
              for (final family in resolutions)
                modeChip(
                  label: family,
                  tooltip: '$family family, exact size follows the aspect',
                  selected: family == resolution,
                  onTap: () => _selectResolution(family),
                ),
            ]),
          if (aspects.length > 1) ...[
            const SizedBox(height: 4),
            _modeRow('Aspect ratio', [
              modeChip(
                label: _portrait ? '9:16' : '16:9',
                tooltip: _portrait ? 'Vertical 9:16 video' : 'Widescreen 16:9',
                selected: wide,
                onTap: () => _selectAspect(true),
              ),
              modeChip(
                label: '4:3',
                tooltip: 'Open gate 4:3',
                selected: !wide,
                onTap: () => _selectAspect(false),
              ),
            ]),
          ],
          if (rateOptions.length > 1) ...[
            const SizedBox(height: 4),
            _frameRateRow(
              current.fpsLabel,
              rateOptions,
              supported: supportedRates.toSet(),
              reasons: rateReasons,
            ),
          ],
          if (current.fps >= 100)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text(
                'High-speed · 8-bit · ${current.width}×${current.height}',
                style: Theme.of(context).textTheme.labelSmall
                    ?.copyWith(color: UiTokens.muted),
              ),
            ),
          if (depthOptions.length > 1) ...[
            const SizedBox(height: 4),
            _modeRow('Bit depth', [
              for (final bits in [10, 8])
                if (depthOptions.contains(bits))
                  modeChip(
                    label: '$bits-bit',
                    tooltip: depths.contains(bits)
                        ? bits == 10
                              ? '10-bit HEVC, probe-verified'
                              : '8-bit SDR'
                        : _reasonFor(
                                resolution: resolution,
                                aspect: current.aspect,
                                fpsLabel: current.fpsLabel,
                                bitDepth: bits,
                              ) ??
                              '$bits-bit is unavailable at this mode',
                    selected: current.bitDepth == bits,
                    unsupported: !depths.contains(bits),
                    onTap: depths.contains(bits)
                        ? () => _selectBit(bits)
                        : () {},
                  ),
            ]),
            if (!depths.contains(10))
              _gateReasonLine(
                '10-bit unavailable',
                _reasonFor(
                      resolution: resolution,
                      aspect: current.aspect,
                      fpsLabel: current.fpsLabel,
                      bitDepth: 10,
                    ) ??
                    'the active mode has no verified 10-bit path',
              ),
          ],
          if (codecOptions.length > 1) ...[
            const SizedBox(height: 4),
            _modeRow('Codec', [
              for (final codec in ['hevc', 'avc'])
                if (codecOptions.contains(codec))
                  modeChip(
                    label: _codecLabel(codec),
                    tooltip: codecs.contains(codec)
                        ? codec == 'avc'
                              ? 'H.264 (AVC), 8-bit only'
                              : 'H.265 (HEVC)'
                        : _reasonFor(
                                resolution: resolution,
                                aspect: current.aspect,
                                fpsLabel: current.fpsLabel,
                                bitDepth: current.bitDepth,
                                codec: codec,
                              ) ??
                              '${_codecLabel(codec)} is unavailable at this mode',
                    selected: current.codec == codec,
                    unsupported: !codecs.contains(codec),
                    onTap: codecs.contains(codec)
                        ? () => _selectCodec(codec)
                        : () {},
                  ),
            ]),
          ],
          if (transferOptions.length > 1) ...[
            const SizedBox(height: 4),
            _modeRow('Dynamic range', [
              for (final transfer in ['sdr', 'hlg'])
                if (transferOptions.contains(transfer))
                  modeChip(
                    label: _transferLabel(transfer),
                    tooltip: transfers.contains(transfer)
                        ? transfer == 'hlg'
                              ? '10-bit HLG HDR · BT.2020'
                              : 'SDR, BT.709'
                        : transfer == 'hlg'
                        ? (hlgReason ??
                              '10-bit HLG is not verified at this mode')
                        : 'SDR is unavailable at this mode',
                    selected: current.transfer == transfer,
                    unsupported: !transfers.contains(transfer),
                    onTap: transfers.contains(transfer)
                        ? () => _selectTransfer(transfer)
                        : () {},
                  ),
            ]),
            if (!transfers.contains('hlg'))
              _gateReasonLine(
                'HLG unavailable',
                hlgReason ?? '10-bit HLG is not verified at this mode',
              ),
          ],
          if (_tenBitRecommendation(state) != null)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text(
                _tenBitRecommendation(state)!,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: UiTokens.muted),
              ),
            ),
          Padding(
            padding: const EdgeInsets.only(top: 4),
            child: Text(
              'Colour space ${_colorSpaceLabel(current.colorSpace)} · limited range',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          ),
          if (state.bitratePresets.isNotEmpty) ...[
            const SizedBox(height: 4),
            _modeRow('Bitrate', [
              modeChip(
                label: 'VBR',
                tooltip:
                    'System variable bitrate · '
                    '${_formatBitrate(current.bitrate)}',
                selected: state.bitrateMode == 'vbr',
                onTap: () => widget.host.setRecordingBitrate('vbr', 0),
              ),
              for (final bps in state.bitratePresets)
                modeChip(
                  label: '${bps ~/ 1000000}M',
                  tooltip: 'Constant bitrate · ${_formatBitrate(bps)}',
                  selected:
                      state.bitrateMode == 'cbr' && state.bitrateTarget == bps,
                  onTap: () => widget.host.setRecordingBitrate('cbr', bps),
                ),
              if (state.bitrateMode == 'vbr')
                _modeValue(_formatBitrate(state.bitrateTarget)),
            ]),
          ],
          const SizedBox(height: 4),
          _modeRow('Timelapse', [
            for (final interval in const [
              0,
              500,
              1000,
              2000,
              5000,
              10000,
              30000,
            ])
              modeChip(
                label: _timelapseLabel(interval),
                tooltip: interval == 0
                    ? 'Continuous recording'
                    : 'Capture one frame every ${_timelapseLabel(interval)}',
                selected: state.timelapseIntervalMs == interval,
                onTap: () => widget.host.setTimelapseInterval(interval),
              ),
          ]),
          if (state.timelapseIntervalMs > 0)
            Text(
              'Timelapse records video only; audio is off.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          if (state.storageDestinations.length > 1) ...[
            const SizedBox(height: 4),
            _modeRow('Storage', [
              for (final destination in state.storageDestinations)
                modeChip(
                  label: destination.label,
                  tooltip:
                      '${destination.label} · '
                      '${_formatStorageBytes(destination.freeBytes)} free'
                      '${destination.removable ? ' · removable' : ''}',
                  selected: state.storageDestination == destination.id,
                  onTap: () =>
                      widget.host.setStorageDestination(destination.id),
                ),
            ]),
          ],
          if (state.storageDestinations.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text(
                _storageLine(state),
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: UiTokens.muted),
              ),
            ),
        ],
      ),
    );
  }

  Widget _modeValue(String text) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
      decoration: BoxDecoration(
        color: UiTokens.surfaceRaised,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: UiTokens.border),
      ),
      child: Text(
        text,
        style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w700),
      ),
    );
  }

  String _formatBitrate(int bitsPerSecond) {
    if (bitsPerSecond >= 1000000) {
      final mbps = bitsPerSecond / 1000000;
      final text = mbps == mbps.roundToDouble()
          ? mbps.toStringAsFixed(0)
          : mbps.toStringAsFixed(1);
      return '$text Mbps';
    }
    return '${(bitsPerSecond / 1000).round()} kbps';
  }

  Widget _profileIcon(IconData icon, String tooltip, VoidCallback? onPressed) {
    return IconButton(
      tooltip: tooltip,
      visualDensity: VisualDensity.compact,
      padding: EdgeInsets.zero,
      constraints: const BoxConstraints.tightFor(width: 30, height: 30),
      onPressed: onPressed,
      icon: Icon(icon, size: 16),
    );
  }

  Widget _frameRateRow(
    String current,
    List<_RateOption> rates, {
    required Set<String> supported,
    Map<String, String> reasons = const {},
  }) {
    final chips = <Widget>[];
    void addGroup(Iterable<_RateOption> values) {
      final group = values.toList();
      if (group.isEmpty) return;
      if (chips.isNotEmpty) chips.add(_rateDivider());
      for (final rate in group) {
        final ok = supported.contains(rate.label);
        chips.add(
          modeChip(
            label: rate.label,
            tooltip: !ok
                ? reasons[rate.label] ??
                      '${rate.label} fps is not supported at this resolution'
                : rate.nominal >= 100
                ? '${rate.label} fps high-speed · 8-bit'
                : rate.ntsc
                ? '${rate.label} fps NTSC · 1000/1001 timing'
                : rate.nominal >= 48
                ? '${rate.label} fps slow motion'
                : '${rate.label} fps',
            selected: rate.label == current,
            unsupported: !ok,
            onTap: ok ? () => _selectFps(rate) : () {},
          ),
        );
      }
    }

    addGroup(rates.where((rate) => rate.nominal <= 30));
    addGroup(rates.where((rate) => rate.nominal >= 48 && rate.nominal <= 60));
    addGroup(rates.where((rate) => rate.nominal >= 100));
    return _modeRow('Frame rate', chips);
  }

  Widget _rateDivider() {
    return Container(
      width: 1,
      height: 20,
      margin: const EdgeInsets.symmetric(horizontal: 2),
      color: UiTokens.border,
    );
  }

  String? _reasonFor({
    required String resolution,
    required String aspect,
    required String fpsLabel,
    int? bitDepth,
    String? codec,
    String? transfer,
  }) {
    for (final mode in state.recordingModes) {
      if (mode.enabled || mode.reason.isEmpty) continue;
      if (mode.resolution != resolution ||
          mode.aspect != aspect ||
          mode.fpsLabel != fpsLabel) {
        continue;
      }
      if (bitDepth != null && mode.bitDepth != bitDepth) continue;
      if (codec != null && mode.codec != codec) continue;
      if (transfer != null && mode.transfer != transfer) continue;
      return mode.reason;
    }
    return null;
  }

  Widget _gateReasonLine(String label, String reason) {
    return Padding(
      padding: const EdgeInsets.only(top: 4),
      child: Text(
        '$label · $reason',
        style: Theme.of(context).textTheme.bodySmall
            ?.copyWith(color: UiTokens.danger),
      ),
    );
  }

  Widget _modeRow(String label, List<Widget> chips) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        SizedBox(
          width: 62,
          child: Padding(
            padding: const EdgeInsets.only(top: 7),
            child: Text(
              label,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(fontSize: 10),
            ),
          ),
        ),
        Expanded(child: Wrap(spacing: 4, runSpacing: 4, children: chips)),
      ],
    );
  }

  RecordingMode? get _currentMode {
    for (final mode in state.recordingModes) {
      if (mode.id == state.recordingMode) return mode;
    }
    return null;
  }

  void _selectResolution(String resolution) {
    final current = _currentMode;
    final candidates = state.recordingModes
        .where((mode) => mode.enabled && mode.resolution == resolution)
        .toList();
    if (candidates.isEmpty) return;
    widget.host.selectRecordingMode(_bestVariant(candidates, current).id);
  }

  void _selectAspect(bool wide) {
    final current = _currentMode;
    if (current == null) return;
    final target = wide ? '16:9' : '4:3';
    var candidates = state.recordingModes
        .where(
          (mode) =>
              mode.enabled &&
              mode.aspect == target &&
              mode.resolution == current.resolution,
        )
        .toList();
    if (candidates.isEmpty) {
      candidates = state.recordingModes
          .where((mode) => mode.enabled && mode.aspect == target)
          .toList();
    }
    if (candidates.isEmpty) return;
    widget.host.selectRecordingMode(_bestVariant(candidates, current).id);
  }

  RecordingMode _bestVariant(
    List<RecordingMode> candidates,
    RecordingMode? current,
  ) {
    if (current == null) return candidates.first;
    final hasCurrentRate = candidates.any(
      (mode) => mode.fps == current.fps && mode.ntsc == current.ntsc,
    );
    var best = candidates.first;
    var bestScore = -1;
    for (final mode in candidates) {
      var score = 0;
      if (mode.aspect == current.aspect) score += 100;
      if (mode.fps == current.fps && mode.ntsc == current.ntsc) score += 20;
      if (!hasCurrentRate) {
        score += switch (mode.fps) {
          30 => mode.ntsc ? 38 : 40,
          25 => 35,
          24 => mode.ntsc ? 28 : 30,
          _ => 0,
        };
      }
      if (mode.bitDepth == current.bitDepth) score += 5;
      if (mode.ntsc == current.ntsc) score += 2;
      if (mode.codec == current.codec) score += 3;
      if (mode.transfer == current.transfer) score += 1;
      score += 10 - _resolutionRank(mode.resolution);
      if (score > bestScore) {
        best = mode;
        bestScore = score;
      }
    }
    return best;
  }

  void _selectFps(_RateOption rate) {
    final current = _currentMode;
    if (current == null) return;
    _chooseMode(
      current.resolution,
      current.aspect,
      rate.nominal,
      current.bitDepth.toInt(),
      ntsc: rate.ntsc,
      codec: current.codec,
      transfer: current.transfer,
    );
  }

  void _selectBit(int bits) {
    final current = _currentMode;
    if (current == null) return;
    _chooseMode(
      current.resolution,
      current.aspect,
      current.fps.toInt(),
      bits,
      ntsc: current.ntsc,
      codec: bits == 10 ? 'hevc' : current.codec,
      transfer: bits == 8 ? 'sdr' : (current.transfer),
    );
  }

  void _selectCodec(String codec) {
    final current = _currentMode;
    if (current == null) return;
    _chooseMode(
      current.resolution,
      current.aspect,
      current.fps.toInt(),
      current.bitDepth.toInt(),
      ntsc: current.ntsc,
      codec: codec,
      transfer: current.transfer,
    );
  }

  void _selectTransfer(String transfer) {
    final current = _currentMode;
    if (current == null) return;
    final bits = transfer == 'hlg' ? 10 : current.bitDepth.toInt();
    _chooseMode(
      current.resolution,
      current.aspect,
      current.fps.toInt(),
      bits,
      ntsc: current.ntsc,
      codec: transfer == 'hlg' ? 'hevc' : current.codec,
      transfer: transfer,
    );
  }

  String _slug(String value) => value
      .toLowerCase()
      .replaceAll(RegExp(r'[^a-z0-9]+'), '-')
      .replaceAll(RegExp(r'^-|-$'), '');

  String _titleCase(String value) =>
      value.isEmpty ? value : '${value[0].toUpperCase()}${value.substring(1)}';

  String _chipLabel(String value) {
    if (value.endsWith('hz') && value.length > 2) {
      return '${value.substring(0, value.length - 2)} Hz';
    }
    return _titleCase(humanizeWireValue(value));
  }

  String _codecLabel(String codec) => codec == 'avc' ? 'H.264' : 'H.265';

  String _transferLabel(String transfer) =>
      transfer == 'hlg' ? 'HLG · BT.2020' : 'SDR · BT.709';

  String _colorSpaceLabel(String colorSpace) =>
      colorSpace == 'bt2020' ? 'BT.2020' : 'BT.709';

  String _timelapseLabel(int intervalMs) => switch (intervalMs) {
    0 => 'Off',
    500 => '0.5s',
    1000 => '1s',
    2000 => '2s',
    5000 => '5s',
    10000 => '10s',
    30000 => '30s',
    _ => '${(intervalMs / 1000).toStringAsFixed(1)}s',
  };

  String _formatStorageBytes(int bytes) {
    if (bytes <= 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    var value = bytes.toDouble();
    var unit = 0;
    while (value >= 1024 && unit < units.length - 1) {
      value /= 1024;
      unit++;
    }
    final digits = value >= 100
        ? 0
        : value >= 10
        ? 1
        : 2;
    return '${value.toStringAsFixed(digits)} ${units[unit]}';
  }

  String _storageLine(CameraState state) {
    final selected = state.storageDestinations.where(
      (destination) => destination.id == state.storageDestination,
    );
    if (selected.isEmpty) return 'Storage destination unavailable';
    final destination = selected.first;
    return 'Recording to ${destination.label} · '
        '${_formatStorageBytes(destination.freeBytes)} free';
  }

  String _deliveryLabel(CameraState state) {
    final mode = _currentMode;
    if (mode == null) return state.tenBit ? '10-bit' : '8-bit';
    return '${mode.bitDepth}-bit ${_transferLabel(mode.transfer)}';
  }

  String? _tenBitRecommendation(CameraState state) =>
      switch (state.tenBitRecommendedProfile) {
        'hdr10' => 'Device recommends HDR10 · SlateCam records HLG10 or SDR',
        'hlg10' => 'Device recommends HLG10',
        _ => null,
      };

  void _chooseMode(
    String resolution,
    String aspect,
    int nominalFps,
    int bitDepth, {
    bool ntsc = false,
    String? codec,
    String? transfer,
  }) {
    bool matches(RecordingMode mode) =>
        mode.resolution == resolution &&
        mode.aspect == aspect &&
        (codec == null || mode.codec == codec) &&
        (transfer == null || mode.transfer == transfer);

    RecordingMode? exact(int rate, bool rateNtsc, int depth) {
      for (final mode in state.recordingModes) {
        if (mode.enabled &&
            matches(mode) &&
            mode.fps == rate &&
            mode.ntsc == rateNtsc &&
            mode.bitDepth == depth) {
          return mode;
        }
      }
      return null;
    }

    RecordingMode? nearestRate(int depth) {
      RecordingMode? best;
      var bestDelta = 1 << 30;
      for (final mode in state.recordingModes) {
        if (!mode.enabled || !matches(mode) || mode.bitDepth != depth) {
          continue;
        }
        final delta = (mode.fps.toInt() - nominalFps).abs();
        if (delta < bestDelta ||
            (delta == bestDelta &&
                (best == null ||
                    (mode.ntsc == ntsc && best.ntsc != ntsc) ||
                    mode.fps > best.fps))) {
          best = mode;
          bestDelta = delta;
        }
      }
      return best;
    }

    RecordingMode? firstEnabled() {
      for (final mode in state.recordingModes) {
        if (mode.enabled && matches(mode)) return mode;
      }
      return null;
    }

    RecordingMode? first() {
      for (final mode in state.recordingModes) {
        if (matches(mode)) return mode;
      }
      return null;
    }

    final mode =
        exact(nominalFps, ntsc, bitDepth) ??
        exact(nominalFps, ntsc, bitDepth == 10 ? 8 : 10) ??
        nearestRate(bitDepth) ??
        nearestRate(bitDepth == 10 ? 8 : 10) ??
        firstEnabled() ??
        first();
    if (mode != null) widget.host.selectRecordingMode(mode.id);
  }

  bool get _portrait =>
      MediaQuery.orientationOf(context) == Orientation.portrait;

  bool get _verticalFrame => state.previewQuarterTurns.isOdd;

  int get _displayWidth =>
      _verticalFrame ? state.previewHeight : state.previewWidth;

  int get _displayHeight =>
      _verticalFrame ? state.previewWidth : state.previewHeight;

  int _resolutionRank(String resolution) => switch (resolution) {
    '8K' => 0,
    '4K' => 1,
    '1440' => 2,
    '1080' => 3,
    '720' => 4,
    _ => 5,
  };

  Widget _shootSetCard(BuildContext context) {
    final active = activeShootProfile(state);
    final editable = !state.isRecording;
    return DeckCard(
      key: UiKeys.card('lens-set'),
      title: 'Lenses & profiles',
      tint: UiTokens.cardShoot,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          ShootProfilesPanel(state: state, host: widget.host),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: Text(
                  'PROFILE',
                  style: Theme.of(context).textTheme.labelSmall,
                ),
              ),
              _profileIcon(
                Icons.save_outlined,
                'Save current set as profile',
                editable ? _saveShootProfile : null,
              ),
              _profileIcon(
                Icons.drive_file_rename_outline,
                'Rename active profile',
                editable && active.id.isNotEmpty ? _renameShootProfile : null,
              ),
              _profileIcon(
                Icons.delete_outline,
                'Delete active profile',
                editable &&
                        state.shootProfiles.length > 1 &&
                        active.id.isNotEmpty
                    ? _deleteShootProfile
                    : null,
              ),
            ],
          ),
        ],
      ),
    );
  }

  String _exposureModeLabel(String mode) => switch (mode) {
    'AE' => 'Auto',
    'P' => 'P',
    'S' => 'S',
    'M' => 'M',
    _ => mode,
  };

  String _exposureModeTooltip(String mode) => switch (mode) {
    'AE' => 'Automatic exposure (full auto)',
    'P' => 'Program auto: automatic exposure with EV bias',
    'S' => 'Shutter priority: fixed shutter, automatic ISO',
    'M' => 'Manual ISO and shutter speed',
    _ => mode,
  };

  Widget _exposureCard(BuildContext context) {
    final manualIso = state.exposureMode == 'M';
    final manualShutter =
        state.exposureMode == 'S' || state.exposureMode == 'M';
    final isoValueLabel = manualIso ? '${state.iso}' : 'auto · ${state.iso}';
    final shutterValueLabel = manualShutter
        ? formatShutterSummary(state.shutterNs)
        : 'auto · ${formatShutterSummary(state.shutterNs)}';
    final shutterRange = _shutterRange(state);
    final bandLabel = state.antibanding == 'auto'
        ? 'auto'
        : state.antibanding.replaceAll('hz', ' Hz');

    return DeckCard(
      key: UiKeys.card('exposure'),
      title: 'Exposure',
      tint: UiTokens.cardExposure,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          _modeRow('Mode', [
            for (final mode in state.exposureModes)
              modeChip(
                label: _exposureModeLabel(mode),
                tooltip: _exposureModeTooltip(mode),
                selected: state.exposureMode == mode,
                onTap: () => widget.host.setExposureMode(mode),
              ),
          ]),
          _modeRow('AE lock', [
            modeChip(
              label: 'AE-L',
              tooltip: !state.aeLockAvailable
                  ? 'AE lock is available in AE and P'
                  : state.aeLocked
                  ? 'Release AE lock'
                  : 'Freeze exposure at the current values',
              selected: state.aeLocked,
              unsupported: !state.aeLockAvailable,
              onTap: () => widget.host.setAeLock(!state.aeLocked),
            ),
          ]),
          const SizedBox(height: 4),
          LabeledSlider(
            label: 'ISO',
            valueLabel: isoValueLabel,
            value: _iso,
            min: state.isoMin.toDouble(),
            max: state.isoMax.toDouble(),
            enabled: manualIso,
            onChanged: (value) => setState(() => _isoDraft = value),
            onChangeEnd: (value) => widget.host.setIso(value.round()),
          ),
          LabeledSlider(
            label: 'Shutter speed',
            valueLabel: shutterValueLabel,
            value: _shutter,
            min: shutterRange.min,
            max: shutterRange.max,
            divisions: shutterRange.divisions,
            logarithmic: true,
            enabled: manualShutter,
            onChanged: (value) => setState(() => _shutterDraft = value),
            onChangeEnd: (value) => widget.host.setShutterNs(value.round()),
          ),
          Padding(
            padding: const EdgeInsets.only(bottom: 6),
            child: Text(
              'Shutter limit ${formatShutterSummary(state.shutterMaxNs)} · '
              'Anti-banding $bandLabel',
              style: Theme.of(context).textTheme.labelSmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          ),
          Text('SHUTTER ANGLE', style: Theme.of(context).textTheme.labelSmall),
          const SizedBox(height: 4),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final angle in _angleOptionsFor(state))
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    '${angle.toInt()}°',
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected:
                      state.shutterAngle.roundToDouble() == angle &&
                      manualShutter,
                  onSelected: manualShutter
                      ? (_) => widget.host.setShutterAngle(angle)
                      : null,
                ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _audioCard(BuildContext context) {
    final inputs = state.audioInputs;
    final selected = inputs.where((input) => input.key == state.audioInputKey);
    final input = selected.isEmpty ? null : selected.first;
    final channels = state.audioChannels == 1 ? 'mono' : 'stereo';
    final rate = state.audioSampleRate >= 1000
        ? '${(state.audioSampleRate / 1000).round()} kHz'
        : '${state.audioSampleRate} Hz';
    final locked = state.isRecording;
    return DeckCard(
      key: UiKeys.card('audio'),
      title: 'Audio input',
      tint: UiTokens.cardAudio,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Text('SOURCE', style: Theme.of(context).textTheme.labelSmall),
              const Spacer(),
              IconButton(
                tooltip: 'Rescan audio inputs',
                visualDensity: VisualDensity.compact,
                onPressed: widget.host.refreshAudioInputs,
                icon: const Icon(Icons.refresh, size: 16),
              ),
            ],
          ),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final option in inputs)
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    option.name,
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: option.key == state.audioInputKey,
                  onSelected: locked
                      ? null
                      : (_) => widget.host.setAudioInput(option.key),
                ),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            '$rate · $channels · ${input?.type ?? 'platform default'}'
            '${state.audioSource == null ? '' : ' · ${state.audioSource}'}',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          if (locked)
            Text(
              'Input is locked while recording; gain remains adjustable.',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          if (!state.audioPermissionGranted) ...[
            const SizedBox(height: 4),
            Row(
              children: [
                const Expanded(
                  child: Text(
                    'Microphone permission is not granted.',
                    style: TextStyle(color: UiTokens.danger, fontSize: 11),
                  ),
                ),
                TextButton(
                  onPressed: widget.host.requestCameraPermissions,
                  child: const Text('Grant', style: TextStyle(fontSize: 11)),
                ),
              ],
            ),
          ] else if (state.audioError != null) ...[
            const SizedBox(height: 4),
            Text(
              state.audioError!,
              style: const TextStyle(color: UiTokens.danger, fontSize: 11),
            ),
          ] else
            Text(
              state.isRecording
                  ? 'Recording · meter shows post-gain level'
                  : state.audioAvailable
                  ? 'Input level'
                  : 'Audio input inactive',
              style: TextStyle(
                fontSize: 11,
                color: state.audioAvailable ? UiTokens.muted : UiTokens.danger,
              ),
            ),
          const SizedBox(height: 8),
          ValueListenableBuilder<AudioTelemetry?>(
            valueListenable: widget.audio,
            builder: (context, level, _) =>
                _AudioMeter(level: level, active: state.audioAvailable),
          ),
          LabeledSlider(
            label: 'Gain',
            valueLabel:
                '${_audioGain >= 0 ? '+' : ''}${_audioGain.toStringAsFixed(1)} dB',
            value: _audioGain.clamp(-12.0, 24.0),
            min: -12,
            max: 24,
            divisions: 72,
            onChanged: (value) => setState(() => _audioGainDraft = value),
            onChangeEnd: (value) => widget.host.setAudioGain(value),
          ),
          const SizedBox(height: 6),
          _chipGroup(
            'Peak limiter',
            const ['on', 'off'],
            state.audioLimiter ? 'on' : 'off',
            (value) => widget.host.setAudioLimiter(value == 'on'),
          ),
        ],
      ),
    );
  }

  Widget _lookCard(BuildContext context) {
    final settings = state.profileSettings;
    final profileIndex = state.pictureProfiles.indexWhere(
      (profile) => profile.id == state.profile,
    );
    final activeProfile = profileIndex >= 0
        ? state.pictureProfiles[profileIndex]
        : null;
    final editable = activeProfile != null && !activeProfile.builtIn;
    return DeckCard(
      key: UiKeys.card('look'),
      title: 'Look',
      tint: UiTokens.cardPicture,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('LOOK PRESET', style: Theme.of(context).textTheme.labelSmall),
          const SizedBox(height: 4),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final profile in state.pictureProfiles)
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    profile.name,
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: profile.id == state.profile,
                  onSelected: (_) => widget.host.setProfile(profile.id),
                ),
              ActionChip(
                avatar: const Icon(Icons.add, size: 14),
                visualDensity: VisualDensity.compact,
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                label: const Text('New', style: TextStyle(fontSize: 10)),
                onPressed: _createPictureProfile,
              ),
            ],
          ),
          if (state.profile == 'slatelook')
            Text(
              'S-Cinetone-inspired look: soft shoulder, gentle knee, warm skin.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            )
          else if (state.profile == 'standard')
            Text(
              'Camera look: no creative processing.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            )
          else if (editable)
            Text(
              'Custom look. Changes save automatically.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            )
          else
            Text(
              'Preset look. Pick a user profile to edit every control.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          const Divider(height: 12, color: UiTokens.border),
          Row(
            children: [
              Expanded(
                child: Text(
                  'CREATIVE LUT',
                  style: Theme.of(context).textTheme.labelSmall,
                ),
              ),
              IconButton(
                tooltip: 'Reload LUTs',
                visualDensity: VisualDensity.compact,
                padding: EdgeInsets.zero,
                constraints: const BoxConstraints.tightFor(
                  width: 26,
                  height: 26,
                ),
                onPressed: widget.host.reloadLuts,
                icon: const Icon(Icons.refresh, size: 15),
              ),
            ],
          ),
          const SizedBox(height: 2),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final lut in state.luts)
                ChoiceChip(
                  key: UiKeys.chip('creative-lut', lut),
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    lut == 'none'
                        ? 'None'
                        : lut.startsWith('lut:')
                        ? lut.substring(4)
                        : lut,
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: state.creativeLut == lut,
                  onSelected: state.profile == 'standard'
                      ? null
                      : (_) => widget.host.setCreativeLut(lut),
                ),
            ],
          ),
          if (state.profile == 'standard')
            Text(
              'Pick a look profile to apply a creative LUT.',
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          const SizedBox(height: 4),
          Row(
            children: [
              ActionChip(
                avatar: const Icon(Icons.upload_file, size: 14),
                visualDensity: VisualDensity.compact,
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                label: const Text(
                  'Import .cube',
                  style: TextStyle(fontSize: 10),
                ),
                onPressed: state.lutImporting
                    ? null
                    : () => widget.host.importLut(),
              ),
            ],
          ),
          if (state.lutImporting)
            const Padding(
              padding: EdgeInsets.only(top: 4),
              child: LinearProgressIndicator(minHeight: 2),
            ),
          if (state.lutError != null)
            Text(
              state.lutError!,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.danger),
            ),
          const Divider(height: 12, color: UiTokens.border),
          Text('MONITOR LUT', style: Theme.of(context).textTheme.labelSmall),
          const SizedBox(height: 2),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final lut in state.luts)
                ChoiceChip(
                  key: UiKeys.chip('monitor-lut', lut),
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    lut == 'none'
                        ? 'Off'
                        : lut.startsWith('lut:')
                        ? lut.substring(4)
                        : lut,
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: state.monitorLut == lut,
                  onSelected: (_) => widget.host.setMonitorLut(lut),
                ),
            ],
          ),
          Text(
            'Preview only. The recording keeps the creative LUT.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: UiTokens.muted),
          ),
          if (editable) ...[
            const Divider(height: 10, color: UiTokens.border),
            Row(
              children: [
                Expanded(
                  child: Text(
                    'CUSTOM PROFILE',
                    style: Theme.of(context).textTheme.labelSmall,
                  ),
                ),
                IconButton(
                  tooltip: 'Rename profile',
                  visualDensity: VisualDensity.compact,
                  padding: EdgeInsets.zero,
                  constraints: const BoxConstraints.tightFor(
                    width: 26,
                    height: 26,
                  ),
                  onPressed: _renamePictureProfile,
                  icon: const Icon(Icons.edit_outlined, size: 15),
                ),
                IconButton(
                  tooltip: 'Delete profile',
                  visualDensity: VisualDensity.compact,
                  padding: EdgeInsets.zero,
                  constraints: const BoxConstraints.tightFor(
                    width: 26,
                    height: 26,
                  ),
                  onPressed: _deletePictureProfile,
                  icon: const Icon(Icons.delete_outline, size: 15),
                ),
              ],
            ),
            _profileSlider(
              context,
              key: 'blackLevel',
              label: 'Black level',
              value: settings.blackLevel,
              min: -15,
              max: 15,
              divisions: 30,
              onCommit: (value) => _patchProfile(blackLevel: value.round()),
              onReset: () => _resetProfileParameter('blackLevel'),
            ),
            _profileChoiceGroup(
              'Gamma',
              _gammaOptions,
              settings.gamma,
              (value) => _patchProfile(gamma: value),
              onReset: () => _resetProfileParameter('gamma'),
            ),
            _profileChoiceGroup(
              'Black gamma range',
              _blackGammaRangeOptions,
              settings.blackGammaRange,
              (value) => _patchProfile(blackGammaRange: value),
              onReset: () => _resetProfileParameter('blackGammaRange'),
            ),
            _profileSlider(
              context,
              key: 'blackGammaLevel',
              label: 'Black gamma level',
              value: settings.blackGammaLevel,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) =>
                  _patchProfile(blackGammaLevel: value.round()),
              onReset: () => _resetProfileParameter('blackGammaLevel'),
            ),
            _profileChoiceGroup(
              'Knee mode',
              _kneeModeOptions,
              settings.kneeMode,
              (value) => _patchProfile(kneeMode: value),
              onReset: () => _resetProfileParameter('kneeMode'),
            ),
            if (settings.kneeMode == 'auto') ...[
              _profileSlider(
                context,
                key: 'kneeAutoMaxPoint',
                label: 'Knee max point',
                value: settings.kneeAutoMaxPoint,
                min: 90,
                max: 100,
                divisions: 10,
                suffix: '%',
                onCommit: (value) =>
                    _patchProfile(kneeAutoMaxPoint: value.round()),
                onReset: () => _resetProfileParameter('kneeAutoMaxPoint'),
              ),
              _profileChoiceGroup(
                'Knee sensitivity',
                _kneeSensitivityOptions,
                settings.kneeAutoSensitivity,
                (value) => _patchProfile(kneeAutoSensitivity: value),
                onReset: () => _resetProfileParameter('kneeAutoSensitivity'),
              ),
            ] else ...[
              _profileSlider(
                context,
                key: 'kneePoint',
                label: 'Knee point',
                value: settings.kneePoint,
                min: 75,
                max: 105,
                divisions: 30,
                suffix: '%',
                onCommit: (value) => _patchProfile(kneePoint: value.round()),
                onReset: () => _resetProfileParameter('kneePoint'),
              ),
              _profileSlider(
                context,
                key: 'kneeSlope',
                label: 'Knee slope',
                value: settings.kneeSlope,
                min: -5,
                max: 5,
                divisions: 10,
                onCommit: (value) => _patchProfile(kneeSlope: value.round()),
                onReset: () => _resetProfileParameter('kneeSlope'),
              ),
            ],
            _profileChoiceGroup(
              'Color mode',
              _colorModeOptions,
              settings.colorMode,
              (value) => _patchProfile(colorMode: value),
              onReset: () => _resetProfileParameter('colorMode'),
            ),
            _profileSlider(
              context,
              key: 'saturation',
              label: 'Saturation',
              value: settings.saturation,
              min: -32,
              max: 32,
              divisions: 64,
              onCommit: (value) => _patchProfile(saturation: value.round()),
              onReset: () => _resetProfileParameter('saturation'),
            ),
            _profileSlider(
              context,
              key: 'colorPhase',
              label: 'Color phase',
              value: settings.colorPhase,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorPhase: value.round()),
              onReset: () => _resetProfileParameter('colorPhase'),
            ),
            Text('COLOR DEPTH', style: Theme.of(context).textTheme.labelSmall),
            _profileSlider(
              context,
              key: 'colorDepthR',
              label: 'R',
              value: settings.colorDepthR,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthR: value.round()),
              onReset: () => _resetProfileParameter('colorDepthR'),
            ),
            _profileSlider(
              context,
              key: 'colorDepthG',
              label: 'G',
              value: settings.colorDepthG,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthG: value.round()),
              onReset: () => _resetProfileParameter('colorDepthG'),
            ),
            _profileSlider(
              context,
              key: 'colorDepthB',
              label: 'B',
              value: settings.colorDepthB,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthB: value.round()),
              onReset: () => _resetProfileParameter('colorDepthB'),
            ),
            _profileSlider(
              context,
              key: 'colorDepthC',
              label: 'C',
              value: settings.colorDepthC,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthC: value.round()),
              onReset: () => _resetProfileParameter('colorDepthC'),
            ),
            _profileSlider(
              context,
              key: 'colorDepthM',
              label: 'M',
              value: settings.colorDepthM,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthM: value.round()),
              onReset: () => _resetProfileParameter('colorDepthM'),
            ),
            _profileSlider(
              context,
              key: 'colorDepthY',
              label: 'Y',
              value: settings.colorDepthY,
              min: -7,
              max: 7,
              divisions: 14,
              onCommit: (value) => _patchProfile(colorDepthY: value.round()),
              onReset: () => _resetProfileParameter('colorDepthY'),
            ),
            TextButton.icon(
              style: TextButton.styleFrom(
                visualDensity: VisualDensity.compact,
                padding: const EdgeInsets.symmetric(horizontal: 4),
              ),
              onPressed: _resetAllProfileParameters,
              icon: const Icon(Icons.restart_alt, size: 15),
              label: const Text(
                'Reset all parameters',
                style: TextStyle(fontSize: 11),
              ),
            ),
          ],
        ],
      ),
    );
  }

  Widget _whiteBalanceCard(BuildContext context) {
    return DeckCard(
      key: UiKeys.card('white-balance'),
      title: 'White balance',
      tint: UiTokens.cardPicture,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final mode in state.whiteBalanceModes)
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    _titleCase(humanizeWireValue(mode)),
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: mode == state.whiteBalanceMode,
                  onSelected: (_) => widget.host.setWhiteBalanceMode(mode),
                ),
              if (state.manualWhiteBalanceSupported)
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text('Manual', style: const TextStyle(fontSize: 10)),
                  selected: state.whiteBalanceMode == 'manual',
                  onSelected: (_) => widget.host.setManualWhiteBalance(
                    state.whiteBalanceKelvin,
                    state.whiteBalanceTint,
                  ),
                ),
            ],
          ),
          if (state.manualWhiteBalanceSupported) ...[
            const SizedBox(height: 2),
            LabeledSlider(
              label: 'Temperature',
              valueLabel: '${_wbKelvin.round()} K',
              value: _wbKelvin.clamp(2000.0, 10000.0),
              min: 2000,
              max: 10000,
              divisions: 80,
              onChanged: (value) => setState(() => _wbKelvinDraft = value),
              onChangeEnd: (value) => widget.host.setManualWhiteBalance(
                value.round(),
                _wbTint.round(),
              ),
            ),
            LabeledSlider(
              label: 'Tint',
              valueLabel: _wbTint.round() > 0
                  ? '+${_wbTint.round()}'
                  : '${_wbTint.round()}',
              value: _wbTint.clamp(-100.0, 100.0),
              min: -100,
              max: 100,
              divisions: 40,
              onChanged: (value) => setState(() => _wbTintDraft = value),
              onChangeEnd: (value) => widget.host.setManualWhiteBalance(
                _wbKelvin.round(),
                value.round(),
              ),
            ),
          ],
        ],
      ),
    );
  }

  void _resetProfileParameter(String key) {
    _profileDrafts.remove(key);
    setState(() {});
    widget.host.resetProfileParameter(key);
  }

  void _resetAllProfileParameters() {
    _profileDrafts.clear();
    setState(() {});
    widget.host.resetProfile();
  }

  void _patchProfile({
    int? blackLevel,
    String? gamma,
    String? blackGammaRange,
    int? blackGammaLevel,
    String? kneeMode,
    int? kneeAutoMaxPoint,
    String? kneeAutoSensitivity,
    int? kneePoint,
    int? kneeSlope,
    String? colorMode,
    int? saturation,
    int? colorPhase,
    int? colorDepthR,
    int? colorDepthG,
    int? colorDepthB,
    int? colorDepthC,
    int? colorDepthM,
    int? colorDepthY,
  }) {
    final s = state.profileSettings;
    _profileDrafts.clear();
    widget.host.setProfileSettings(
      ProfileSettings(
        blackLevel: blackLevel ?? s.blackLevel,
        gamma: gamma ?? s.gamma,
        blackGammaRange: blackGammaRange ?? s.blackGammaRange,
        blackGammaLevel: blackGammaLevel ?? s.blackGammaLevel,
        kneeMode: kneeMode ?? s.kneeMode,
        kneeAutoMaxPoint: kneeAutoMaxPoint ?? s.kneeAutoMaxPoint,
        kneeAutoSensitivity: kneeAutoSensitivity ?? s.kneeAutoSensitivity,
        kneePoint: kneePoint ?? s.kneePoint,
        kneeSlope: kneeSlope ?? s.kneeSlope,
        colorMode: colorMode ?? s.colorMode,
        saturation: saturation ?? s.saturation,
        colorPhase: colorPhase ?? s.colorPhase,
        colorDepthR: colorDepthR ?? s.colorDepthR,
        colorDepthG: colorDepthG ?? s.colorDepthG,
        colorDepthB: colorDepthB ?? s.colorDepthB,
        colorDepthC: colorDepthC ?? s.colorDepthC,
        colorDepthM: colorDepthM ?? s.colorDepthM,
        colorDepthY: colorDepthY ?? s.colorDepthY,
      ),
    );
  }

  Widget _profileSlider(
    BuildContext context, {
    required String key,
    required String label,
    required int value,
    required double min,
    required double max,
    int? divisions,
    String suffix = '',
    required void Function(double value) onCommit,
    VoidCallback? onReset,
  }) {
    final draft = _profileDrafts[key];
    return LabeledSlider(
      label: label,
      valueLabel: '${draft?.round() ?? value}$suffix',
      value: draft ?? value.toDouble(),
      min: min,
      max: max,
      divisions: divisions,
      onReset: onReset,
      onChanged: (next) => setState(() => _profileDrafts[key] = next),
      onChangeEnd: (next) {
        _profileDrafts.remove(key);
        setState(() => onCommit(next));
      },
    );
  }

  Widget _profileChoiceGroup(
    String label,
    Map<String, String> options,
    String selected,
    ValueChanged<String> onSelected, {
    VoidCallback? onReset,
  }) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 6),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  label.toUpperCase(),
                  style: Theme.of(context).textTheme.labelSmall,
                ),
              ),
              if (onReset != null)
                IconButton(
                  tooltip: 'Reset $label to default',
                  visualDensity: VisualDensity.compact,
                  padding: EdgeInsets.zero,
                  constraints: const BoxConstraints.tightFor(
                    width: 22,
                    height: 22,
                  ),
                  onPressed: onReset,
                  icon: const Icon(Icons.restart_alt, size: 14),
                ),
            ],
          ),
          const SizedBox(height: 4),
          Wrap(
            spacing: 4,
            runSpacing: 4,
            children: [
              for (final entry in options.entries)
                ChoiceChip(
                  visualDensity: VisualDensity.compact,
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  label: Text(
                    entry.value,
                    style: const TextStyle(fontSize: 10),
                  ),
                  selected: entry.key == selected,
                  onSelected: (_) => onSelected(entry.key),
                ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _monitorCard(BuildContext context) {
    return DeckCard(
      key: UiKeys.card('monitoring'),
      title: 'Monitoring',
      tint: UiTokens.cardMonitor,
      child: Column(
        children: [
          Wrap(
            spacing: 4,
            runSpacing: 4,
            children: [
              _toggleChip(
                'Guides',
                Icons.grid_3x3,
                widget.showGuides,
                widget.onGuidesChanged,
              ),
              _toggleChip(
                'Zebra',
                Icons.warning_amber_rounded,
                state.zebra,
                widget.host.setZebra,
              ),
              _toggleChip(
                'Level',
                Icons.horizontal_rule,
                widget.showLevel,
                widget.onLevelChanged,
                enabled: state.levelSupported,
                tooltip: state.levelSupported
                    ? 'Gravity level and horizon'
                    : 'This device has no rotation sensor',
              ),
              _toggleChip(
                'False color',
                Icons.palette_outlined,
                state.falseColor,
                widget.host.setFalseColor,
              ),
              _toggleChip(
                'Focus peaking',
                Icons.center_focus_strong,
                state.peaking,
                (value) => widget.host.setPeaking(
                  value,
                  _peakingSensitivity,
                  _peakingStrength,
                ),
              ),
              _toggleChip(
                'Histogram',
                Icons.bar_chart,
                widget.showHistogram,
                widget.onHistogramChanged,
              ),
              _toggleChip(
                'Waveform',
                Icons.show_chart,
                widget.showWaveform,
                widget.onWaveformChanged,
              ),
            ],
          ),
          if (widget.showHistogram || widget.showWaveform) ...[
            const SizedBox(height: 4),
            LabeledSlider(
              key: UiKeys.monitorSize,
              label: 'Monitor size',
              valueLabel: '${(widget.monitorScale * 100).round()}%',
              value: widget.monitorScale,
              min: 0.75,
              max: 1.25,
              divisions: 10,
              onChanged: widget.onMonitorScaleChanged,
            ),
            LabeledSlider(
              key: UiKeys.monitorOpacity,
              label: 'Monitor opacity',
              valueLabel: '${(widget.monitorOpacity * 100).round()}%',
              value: widget.monitorOpacity,
              min: 0.3,
              max: 1.0,
              divisions: 14,
              onChanged: widget.onMonitorOpacityChanged,
            ),
          ],
          if (widget.showGuides) ...[
            const SizedBox(height: 4),
            _modeRow('Guide type', [
              for (final type in GuideType.values)
                modeChip(
                  label: type.label,
                  tooltip: type.label == 'Safe'
                      ? 'Safe area (5% inset)'
                      : '${type.label} guide',
                  selected: type == widget.guideType,
                  onTap: () => widget.onGuideTypeChanged(type),
                ),
            ]),
          ],
          if (state.zebra) ...[
            const SizedBox(height: 4),
            _modeRow('Zebra threshold', [
              for (final percent in const [70, 80, 90, 95, 100])
                modeChip(
                  label: '$percent',
                  tooltip: '$percent IRE and above',
                  selected: (state.zebraThreshold * 100).round() == percent,
                  onTap: () => widget.host.setZebraThreshold(percent / 100.0),
                ),
            ]),
          ],
          if (state.peaking) ...[
            const SizedBox(height: 4),
            LabeledSlider(
              label: 'Peaking sensitivity',
              valueLabel: '${(_peakingSensitivity * 100).round()}%',
              value: _peakingSensitivity,
              min: 0,
              max: 1,
              onChanged: (value) =>
                  setState(() => _peakingSensitivityDraft = value),
              onChangeEnd: (value) =>
                  widget.host.setPeaking(true, value, _peakingStrength),
            ),
            LabeledSlider(
              label: 'Peaking strength',
              valueLabel: '${(_peakingStrength * 100).round()}%',
              value: _peakingStrength,
              min: 0.1,
              max: 1,
              onChanged: (value) =>
                  setState(() => _peakingStrengthDraft = value),
              onChangeEnd: (value) =>
                  widget.host.setPeaking(true, _peakingSensitivity, value),
            ),
          ],
        ],
      ),
    );
  }

  Widget _toggleChip(
    String label,
    IconData icon,
    bool selected,
    ValueChanged<bool>? onChanged, {
    bool enabled = true,
    String? tooltip,
  }) {
    final chip = FilterChip(
      visualDensity: VisualDensity.compact,
      materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
      avatar: Icon(
        icon,
        size: 13,
        color: selected ? UiTokens.accent : UiTokens.muted,
      ),
      label: Text(
        label,
        style: const TextStyle(fontSize: 10, shadows: UiTokens.textShadow),
      ),
      selected: selected,
      onSelected: enabled ? onChanged : null,
      selectedColor: UiTokens.accent.withValues(alpha: 0.18),
      checkmarkColor: UiTokens.accent,
    );
    if (tooltip == null) return chip;
    return Tooltip(message: tooltip, child: chip);
  }

  Widget _focusCard(BuildContext context) {
    final modes = state.focusModes;
    final focusMax = state.focusMax <= 0 ? 1.0 : state.focusMax;
    final focusValue = _focusDiopters.clamp(0.0, focusMax);
    final stabilizationOptions = <String>[
      for (final mode in const ['off', 'ois', 'eis', 'gyro'])
        if (state.stabilizationModes.contains(mode) ||
            (mode == 'ois' && !state.oisSupported) ||
            (mode == 'eis' && !state.eisSupported))
          mode,
    ];
    return DeckCard(
      key: UiKeys.card('focus'),
      title: 'Focus & stabilization',
      tint: UiTokens.cardFocus,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (modes.isEmpty)
            Text(
              'This camera did not report focus modes.',
              style: Theme.of(context).textTheme.bodySmall,
            )
          else
            _focusModeGroup(modes),
          if (state.focusMode == 'continuous' &&
              state.focusAreaModes.isNotEmpty) ...[
            const SizedBox(height: 4),
            Text('FOCUS AREA', style: Theme.of(context).textTheme.labelSmall),
            const SizedBox(height: 4),
            Wrap(
              spacing: 4,
              runSpacing: 4,
              children: [
                for (final area in const ['wide', 'center', 'zone', 'spot'])
                  modeChip(
                    label: _focusAreaLabel(area),
                    tooltip: state.focusAreaModes.contains(area)
                        ? _focusAreaTooltip(area)
                        : state.focusAreaReason,
                    selected: state.focusAreaMode == area,
                    unsupported: !state.focusAreaModes.contains(area),
                    onTap: state.focusAreaModes.contains(area)
                        ? () => widget.host.setFocusAreaMode(area)
                        : () {},
                  ),
              ],
            ),
            if (!state.focusAreaAvailable && state.focusAreaReason.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  state.focusAreaReason,
                  style: Theme.of(context).textTheme.bodySmall
                      ?.copyWith(color: UiTokens.muted),
                ),
              ),
          ],
          if (modes.isNotEmpty)
            _modeRow('AF lock', [
              modeChip(
                label: 'AF-L',
                tooltip: !state.focusLockAvailable
                    ? 'This lens cannot hold a focus distance'
                    : state.focusLocked
                    ? 'Release focus lock'
                    : 'Freeze the lens at its current distance',
                selected: state.focusLocked,
                unsupported: !state.focusLockAvailable,
                onTap: () => widget.host.setFocusLock(!state.focusLocked),
              ),
            ]),
          if (state.focusLocked)
            Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Text(
                'Lens frozen at ${formatDiopters(state.focusDiopters)}. '
                'Tap the frame to refocus and re-lock, or AF-L to resume '
                '${_focusModeLabel(state.focusMode)}.',
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: UiTokens.accent),
              ),
            ),
          if (state.focusMode == 'manual') ...[
            const SizedBox(height: 4),
            Row(
              children: [
                Text('MF', style: Theme.of(context).textTheme.labelSmall),
                Expanded(
                  child: Slider(
                    value: focusValue,
                    max: focusMax,
                    onChanged: (value) {
                      setState(() => _focusDioptersDraft = value);
                      widget.host.setFocusDiopters(value);
                    },
                  ),
                ),
                SizedBox(
                  width: 46,
                  child: Text(
                    formatDiopters(focusValue),
                    textAlign: TextAlign.end,
                    style: const TextStyle(fontSize: 10),
                  ),
                ),
              ],
            ),
            const Divider(height: 14, color: UiTokens.border),
            Text('FOCUS PULL', style: Theme.of(context).textTheme.labelSmall),
            const SizedBox(height: 4),
            Wrap(
              spacing: 4,
              runSpacing: 4,
              children: [
                modeChip(
                  label: state.focusPullA == null
                      ? 'Set A'
                      : 'A ${formatDiopters(state.focusPullA!)}',
                  tooltip: 'Store the current focus as point A',
                  selected: false,
                  onTap: () => widget.host.setFocusPullPoint('a'),
                ),
                modeChip(
                  label: state.focusPullB == null
                      ? 'Set B'
                      : 'B ${formatDiopters(state.focusPullB!)}',
                  tooltip: 'Store the current focus as point B',
                  selected: false,
                  onTap: () => widget.host.setFocusPullPoint('b'),
                ),
                for (final duration in const [500, 1000, 2000, 5000])
                  modeChip(
                    label: duration == 500 ? '0.5s' : '${duration ~/ 1000}s',
                    tooltip: 'Focus pull duration ${duration ~/ 1000}s',
                    selected: _focusPullDurationMs == duration,
                    onTap: () =>
                        setState(() => _focusPullDurationMs = duration),
                  ),
              ],
            ),
            const SizedBox(height: 4),
            Wrap(
              spacing: 4,
              runSpacing: 4,
              children: [
                modeChip(
                  label: state.focusPullRunning ? 'Pulling' : 'Start pull',
                  tooltip: 'Run the marked A→B focus pull',
                  selected: state.focusPullRunning,
                  onTap: state.focusPullRunning
                      ? () {}
                      : () => widget.host.startFocusPull(_focusPullDurationMs),
                ),
                if (state.focusPullRunning)
                  modeChip(
                    label: 'Cancel',
                    tooltip: 'Stop the focus pull',
                    selected: false,
                    onTap: widget.host.cancelFocusPull,
                  ),
              ],
            ),
            if (state.focusPullRunning)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: LinearProgressIndicator(
                  value: state.focusPullProgress.clamp(0.0, 1.0),
                  minHeight: 2,
                ),
              )
            else if (state.focusPullA == null || state.focusPullB == null)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  'Set A and B, then run the pull.',
                  style: Theme.of(context).textTheme.bodySmall
                      ?.copyWith(color: UiTokens.muted),
                ),
              ),
          ],
          if (stabilizationOptions.length > 1) ...[
            const Divider(height: 14, color: UiTokens.border),
            Text(
              'STABILIZATION',
              style: Theme.of(context).textTheme.labelSmall,
            ),
            const SizedBox(height: 4),
            Wrap(
              spacing: 4,
              runSpacing: 4,
              children: [
                for (final mode in stabilizationOptions)
                  Builder(
                    builder: (context) {
                      final available = state.stabilizationModes.contains(mode);
                      return modeChip(
                        label: _stabilizationLabel(mode),
                        tooltip: available
                            ? _stabilizationTooltip(mode)
                            : 'This lens does not advertise ${mode.toUpperCase()}',
                        selected: state.stabilizationMode == mode,
                        unsupported: !available,
                        onTap: available
                            ? () => widget.host.setStabilizationMode(mode)
                            : () {},
                      );
                    },
                  ),
              ],
            ),
            if (state.stabilizationMode == 'gyro')
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  'OIS/EIS are off; gyro stabilisation is active.',
                  style: Theme.of(context).textTheme.bodySmall
                      ?.copyWith(color: UiTokens.muted),
                ),
              ),
          ],
        ],
      ),
    );
  }

  Widget _focusModeGroup(List<String> modes) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('FOCUS MODE', style: Theme.of(context).textTheme.labelSmall),
        const SizedBox(height: 4),
        Wrap(
          spacing: 4,
          runSpacing: 4,
          children: [
            for (final mode in modes)
              modeChip(
                label: _focusModeLabel(mode),
                tooltip: _focusModeTooltip(mode),
                selected: state.focusMode == mode,
                onTap: () => widget.host.setFocusMode(mode),
              ),
          ],
        ),
      ],
    );
  }

  String _focusModeLabel(String mode) => switch (mode) {
    'manual' => 'MF',
    'single' => 'AF',
    'continuous' => 'CAF',
    _ => humanizeWireValue(mode).toUpperCase(),
  };

  String _focusModeTooltip(String mode) => switch (mode) {
    'manual' => 'Manual lens distance',
    'single' => 'One-shot autofocus; taps re-trigger it',
    'continuous' => 'Continuous autofocus for video',
    _ => humanizeWireValue(mode),
  };

  String _focusAreaLabel(String area) => switch (area) {
    'wide' => 'Wide',
    'center' => 'Center',
    'zone' => 'Zone',
    'spot' => 'Spot',
    _ => area,
  };

  String _focusAreaTooltip(String area) => switch (area) {
    'wide' => 'Continuous focus over the full frame',
    'center' => 'Fixed centre focus area',
    'zone' => 'Drag the medium focus area on the viewfinder',
    'spot' => 'Drag the small focus area on the viewfinder',
    _ => area,
  };

  String _stabilizationLabel(String mode) => switch (mode) {
    'ois' => 'OIS',
    'eis' => 'EIS',
    'gyro' => 'Gyro',
    _ => 'Off',
  };

  String _stabilizationTooltip(String mode) => switch (mode) {
    'ois' => 'Optical image stabilisation from the lens',
    'eis' => 'Electronic stabilisation from the camera HAL',
    'gyro' => 'Software gyro crop stabilisation; OIS and EIS are disabled',
    _ => 'No stabilisation',
  };

  Widget _processingCard(BuildContext context) {
    return DeckCard(
      key: UiKeys.card('processing'),
      title: 'Image processing',
      tint: UiTokens.cardProcessing,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _chipGroup(
            'Sharpening',
            state.edgeModes,
            state.edgeMode,
            widget.host.setEdgeMode,
          ),
          const SizedBox(height: 8),
          if (state.shadingSupported)
            _chipGroup(
              'Shading correction',
              const ['on', 'off'],
              state.shadingCorrection ? 'on' : 'off',
              (value) => widget.host.setShadingCorrection(value == 'on'),
            )
          else
            Text(
              'SHADING CORRECTION · not offered by this sensor',
              style: Theme.of(context).textTheme.labelSmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          const SizedBox(height: 8),
          _chipGroup(
            'Noise reduction',
            state.noiseReductionModes,
            state.noiseReduction,
            widget.host.setNoiseReduction,
          ),
          if (state.hotPixelModes.isNotEmpty) ...[
            const SizedBox(height: 8),
            _chipGroup(
              'Hot-pixel correction',
              state.hotPixelModes,
              state.hotPixelMode,
              widget.host.setHotPixelMode,
            ),
          ],
          if (state.aberrationModes.isNotEmpty) ...[
            const SizedBox(height: 8),
            _chipGroup(
              'Chromatic aberration',
              state.aberrationModes,
              state.aberrationMode,
              widget.host.setAberrationMode,
            ),
          ],
          if (state.distortionModes.isNotEmpty) ...[
            const SizedBox(height: 8),
            _chipGroup(
              'Distortion correction',
              state.distortionModes,
              state.distortionMode,
              widget.host.setDistortionMode,
            ),
          ],
          const SizedBox(height: 8),
          _chipGroup(
            'Anti-banding',
            state.antibandingModes,
            state.antibanding,
            widget.host.setAntibanding,
          ),
        ],
      ),
    );
  }

  Widget _chipGroup(
    String label,
    List<String> values,
    String selected,
    ValueChanged<String> onSelected,
  ) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          label.toUpperCase(),
          style: Theme.of(context).textTheme.labelSmall,
        ),
        const SizedBox(height: 4),
        Wrap(
          spacing: 4,
          runSpacing: 4,
          children: [
            for (final value in values)
              ChoiceChip(
                key: UiKeys.chip(_slug(label), value),
                visualDensity: VisualDensity.compact,
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                label: Text(
                  _chipLabel(value),
                  style: const TextStyle(
                    fontSize: 10,
                    shadows: UiTokens.textShadow,
                  ),
                ),
                selected: value == selected,
                onSelected: (_) => onSelected(value),
              ),
          ],
        ),
      ],
    );
  }

  Widget _deviceCard(BuildContext context) {
    return DeckCard(
      key: UiKeys.card('device'),
      title: 'Diagnostics',
      tint: UiTokens.cardDevice,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _infoRow('Device key', state.deviceKey),
          _infoRow('Database', 'v${state.deviceDatabaseVersion}'),
          _infoRow(
            'Color calibration',
            state.deviceCalibrationActive
                ? (state.deviceCalibrationSource ?? 'measured matrix')
                : 'identity · no measured data',
          ),
          _infoRow(
            'Quirks',
            state.deviceQuirks.isEmpty ? 'none' : state.deviceQuirks.join(', '),
          ),
          _infoRow(
            'Report',
            state.deviceReportReady
                ? _reportStatus(state.deviceReportAtMs)
                : 'not scanned',
          ),
          if (state.deviceReportPath != null)
            _infoRow('Report file', state.deviceReportPath!),
          if (state.deviceReportError != null) ...[
            const SizedBox(height: 6),
            Text(
              state.deviceReportError!,
              style: const TextStyle(fontSize: 11, color: UiTokens.danger),
            ),
          ],
          const Divider(height: 16, color: UiTokens.border),
          Material(
            type: MaterialType.transparency,
            child: SwitchListTile(
              contentPadding: EdgeInsets.zero,
              dense: true,
              title: const Text('Keep report history'),
              subtitle: const Text(
                'The scan always works locally. This keeps timestamped archive '
                'copies; nothing is uploaded automatically.',
              ),
              value: state.deviceReportOptIn,
              onChanged: (value) => widget.host.setDeviceReportOptIn(value),
            ),
          ),
          Row(
            children: [
              Expanded(
                child: FilledButton.tonalIcon(
                  key: UiKeys.reportRun,
                  onPressed: state.deviceReportRunning
                      ? null
                      : () {
                          widget.onClose();
                          widget.host.runDeviceReport();
                        },
                  icon: state.deviceReportRunning
                      ? const SizedBox(
                          width: 14,
                          height: 14,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Icon(Icons.analytics_outlined, size: 16),
                  label: Text(
                    state.deviceReportRunning
                        ? 'Scanning…'
                        : state.deviceReportReady
                        ? 'Scan again'
                        : 'Scan device',
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: OutlinedButton.icon(
                  key: UiKeys.reportExport,
                  onPressed:
                      state.deviceReportReady && !state.deviceReportRunning
                      ? () => widget.host.shareDeviceReport()
                      : null,
                  icon: const Icon(Icons.ios_share, size: 16),
                  label: const Text('Export'),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            state.deviceReportReady
                ? 'Export opens the system share sheet with probe.json. '
                      'Attach it to a bug report for camera or encoder analysis.'
                : 'The scan unlocks Vlog, shoot profiles and verified '
                      '10-bit. Export becomes available when it finishes.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(fontSize: 10),
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  key: UiKeys.reportReload,
                  onPressed: () => widget.host.reloadDeviceDatabase(),
                  child: const Text('Reload database'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: widget.onCloseCamera,
                  icon: const Icon(Icons.videocam_off_outlined, size: 16),
                  label: const Text('Close camera'),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  String _reportStatus(int? atMs) {
    if (atMs == null || atMs <= 0) return 'ready';
    final at = DateTime.fromMillisecondsSinceEpoch(atMs);
    final elapsed = DateTime.now().difference(at);
    if (elapsed.inMinutes < 1) return 'ready · just now';
    if (elapsed.inHours < 1) return 'ready · ${elapsed.inMinutes}m ago';
    if (elapsed.inDays < 1) return 'ready · ${elapsed.inHours}h ago';
    if (elapsed.inDays < 30) return 'ready · ${elapsed.inDays}d ago';
    return 'ready · ${at.year}-${at.month.toString().padLeft(2, '0')}-'
        '${at.day.toString().padLeft(2, '0')}';
  }

  Widget _recordingErrorCard(BuildContext context) {
    return DeckCard(
      key: UiKeys.card('recording-error'),
      title: 'Recording error',
      tint: UiTokens.danger,
      child: Text(
        state.recordingError!,
        style: const TextStyle(color: UiTokens.danger, fontSize: 12),
      ),
    );
  }

  Widget _footer(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.fromLTRB(14, 6, 14, 10),
      child: Text(
        'SLATECAM · DB v${state.deviceDatabaseVersion}',
        textAlign: TextAlign.center,
        style: Theme.of(context).textTheme.bodySmall?.copyWith(fontSize: 9),
      ),
    );
  }

  PictureProfileInfo? get _activePictureProfile {
    for (final profile in state.pictureProfiles) {
      if (profile.id == state.profile) return profile;
    }
    return null;
  }

  Future<void> _createPictureProfile() async {
    final customCount = state.pictureProfiles
        .where((profile) => !profile.builtIn)
        .length;
    final name = await _askProfileName(
      'New picture profile',
      'Look ${customCount + 1}',
    );
    if (name != null) await widget.host.createPictureProfile(name);
  }

  Future<void> _renamePictureProfile() async {
    final active = _activePictureProfile;
    if (active == null || active.builtIn) return;
    final name = await _askProfileName('Rename picture profile', active.name);
    if (name != null) await widget.host.renamePictureProfile(active.id, name);
  }

  Future<void> _deletePictureProfile() async {
    final active = _activePictureProfile;
    if (active == null || active.builtIn) return;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Delete picture profile?'),
        content: Text('“${active.name}” will be removed.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed == true) await widget.host.deletePictureProfile(active.id);
  }

  Future<String?> _askProfileName(String title, String initial) async {
    final name = await showDialog<String>(
      context: context,
      builder: (context) => _ProfileNameDialog(title: title, initial: initial),
    );
    if (name == null || name.isEmpty) return null;
    return name;
  }

  Future<void> _saveShootProfile() async {
    final name = await _askProfileName(
      'Save shoot profile',
      'Profile ${state.shootProfiles.length + 1}',
    );
    if (name != null) widget.host.saveShootProfile(name);
  }

  Future<void> _renameShootProfile() async {
    final current = state.shootProfiles.firstWhere(
      (profile) => profile.id == state.activeShootProfile,
      orElse: () => ShootProfile(id: '', name: '', lensCount: 0),
    );
    if (current.id.isEmpty) return;
    final name = await _askProfileName('Rename shoot profile', current.name);
    if (name != null) widget.host.renameShootProfile(current.id, name);
  }

  Future<void> _deleteShootProfile() async {
    final profiles = state.shootProfiles;
    if (profiles.length <= 1) return;
    final current = profiles.firstWhere(
      (profile) => profile.id == state.activeShootProfile,
      orElse: () => profiles.first,
    );
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Delete shoot profile?'),
        content: Text('“${current.name}” will be removed.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed == true) widget.host.deleteShootProfile(current.id);
  }

  String _cameraLabel(String id) {
    final index = state.cameraIds.indexOf(id);
    if (index >= 0 && index < state.cameraLabels.length) {
      return state.cameraLabels[index];
    }
    return 'camera $id';
  }

  Widget _infoRow(String label, String value) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 92,
            child: Text(
              label,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: UiTokens.muted),
            ),
          ),
          Expanded(
            child: Text(
              value,
              style: Theme.of(context).textTheme.bodySmall,
              textAlign: TextAlign.right,
            ),
          ),
        ],
      ),
    );
  }

  double _shutterCeiling(CameraState state) => state.shutterMaxNs.toDouble();

  List<double> _angleOptionsFor(CameraState state) {
    final fps = state.frameRate <= 0 ? 30 : state.frameRate;
    final maxNs = state.shutterMaxNs;
    if (maxNs <= 0) return _angleOptions;
    final maxAngle = 360.0 * maxNs * fps / 1e9;
    final fitting = _angleOptions
        .where((angle) => angle <= maxAngle + 0.5)
        .toList();
    return fitting.isEmpty ? [_angleOptions.first] : fitting;
  }

  ({double min, double max, int? divisions}) _shutterRange(CameraState state) =>
      (
        min: state.shutterMinNs.toDouble(),
        max: _shutterCeiling(state),
        divisions: null,
      );
}

class _ProfileNameDialog extends StatefulWidget {
  const _ProfileNameDialog({required this.title, required this.initial});

  final String title;
  final String initial;

  @override
  State<_ProfileNameDialog> createState() => _ProfileNameDialogState();
}

class _ProfileNameDialogState extends State<_ProfileNameDialog> {
  late final TextEditingController _controller = TextEditingController(
    text: widget.initial,
  );

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _submit() => Navigator.of(context).pop(_controller.text.trim());

  @override
  Widget build(BuildContext context) {
    return Dialog(
      alignment: Alignment.topCenter,
      insetPadding: const EdgeInsets.fromLTRB(24, 16, 24, 16),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 460),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 10, 8, 10),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Expanded(
                child: TextField(
                  controller: _controller,
                  autofocus: true,
                  maxLength: 24,
                  textInputAction: TextInputAction.done,
                  decoration: InputDecoration(
                    labelText: widget.title,
                    isDense: true,
                    counterText: '',
                  ),
                  onSubmitted: (_) => _submit(),
                ),
              ),
              const SizedBox(width: 4),
              TextButton(
                onPressed: () => Navigator.of(context).pop(),
                child: const Text('Cancel'),
              ),
              FilledButton(onPressed: _submit, child: const Text('Save')),
            ],
          ),
        ),
      ),
    );
  }
}

class _AudioMeter extends StatefulWidget {
  const _AudioMeter({required this.level, required this.active});

  final AudioTelemetry? level;
  final bool active;

  @override
  State<_AudioMeter> createState() => _AudioMeterState();
}

class _AudioMeterState extends State<_AudioMeter> {
  static const _floor = -120.0;

  double _holdL = _floor;
  double _holdR = _floor;
  DateTime? _clipUntil;
  DateTime? _silentSince;

  @override
  void didUpdateWidget(covariant _AudioMeter oldWidget) {
    super.didUpdateWidget(oldWidget);
    final level = widget.level;
    if (level == null || !widget.active) {
      _holdL = _floor;
      _holdR = _floor;
      _clipUntil = null;
      _silentSince = null;
      return;
    }
    _holdL = math.max(level.peakDbL, _holdL - 0.6);
    _holdR = math.max(level.peakDbR, _holdR - 0.6);
    if (level.clipped) {
      _clipUntil = DateTime.now().add(const Duration(seconds: 2));
    }
    final silent = level.peakDbL <= -60 && level.peakDbR <= -60;
    if (silent) {
      _silentSince ??= DateTime.now();
    } else {
      _silentSince = null;
    }
  }

  bool get _clipped {
    final until = _clipUntil;
    return until != null && DateTime.now().isBefore(until);
  }

  @override
  Widget build(BuildContext context) {
    final level = widget.level;
    final active = widget.active && level != null;
    final peakL = active ? level.peakDbL : _floor;
    final peakR = active ? level.peakDbR : _floor;
    final rmsL = active ? level.rmsDbL : _floor;
    final rmsR = active ? level.rmsDbR : _floor;
    final clipped = active && _clipped;
    final silent =
        active &&
        _silentSince != null &&
        DateTime.now().difference(_silentSince!) > const Duration(seconds: 2);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
              decoration: BoxDecoration(
                color: clipped ? UiTokens.danger : UiTokens.surfaceRaised,
                borderRadius: BorderRadius.circular(3),
                border: Border.all(
                  color: clipped ? UiTokens.danger : UiTokens.border,
                ),
              ),
              child: Text(
                'CLIP',
                style: TextStyle(
                  fontSize: 8,
                  letterSpacing: 0.8,
                  color: clipped ? Colors.black : UiTokens.muted,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ),
            const Spacer(),
            Text(
              silent
                  ? 'SILENT INPUT'
                  : active
                  ? 'dBFS'
                  : 'NO SIGNAL',
              style: Theme.of(context).textTheme.labelSmall,
            ),
          ],
        ),
        const SizedBox(height: 4),
        _MeterBar(
          label: 'L',
          peakDb: peakL,
          rmsDb: rmsL,
          holdDb: active ? _holdL : _floor,
        ),
        const SizedBox(height: 3),
        _MeterBar(
          label: 'R',
          peakDb: peakR,
          rmsDb: rmsR,
          holdDb: active ? _holdR : _floor,
        ),
        const SizedBox(height: 2),
        const Padding(
          padding: EdgeInsets.only(left: 16),
          child: Row(
            children: [
              Text('-60', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
              Spacer(),
              Text('-40', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
              Spacer(),
              Text('-20', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
              Spacer(),
              Text('-12', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
              Spacer(),
              Text('-6', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
              Spacer(),
              Text('0', style: TextStyle(fontSize: 8, color: UiTokens.muted)),
            ],
          ),
        ),
        if (silent)
          const Padding(
            padding: EdgeInsets.only(top: 4),
            child: Text(
              'No signal on this input. Choose another microphone or check the connection.',
              style: TextStyle(color: UiTokens.accent, fontSize: 10),
            ),
          ),
      ],
    );
  }
}

class _MeterBar extends StatelessWidget {
  const _MeterBar({
    required this.label,
    required this.peakDb,
    required this.rmsDb,
    required this.holdDb,
  });

  final String label;
  final double peakDb;
  final double rmsDb;
  final double holdDb;

  static double _fraction(double db) =>
      ((db.clamp(-60.0, 0.0) + 60.0) / 60.0).clamp(0.0, 1.0);

  @override
  Widget build(BuildContext context) {
    final peak = _fraction(peakDb);
    final rms = _fraction(rmsDb);
    final hold = _fraction(holdDb);
    return Row(
      children: [
        SizedBox(
          width: 14,
          child: Text(
            label,
            style: const TextStyle(
              fontSize: 9,
              color: UiTokens.muted,
              fontWeight: FontWeight.w700,
            ),
          ),
        ),
        Expanded(
          child: SizedBox(
            height: 11,
            child: ClipRRect(
              borderRadius: BorderRadius.circular(2),
              child: LayoutBuilder(
                builder: (context, constraints) {
                  final width = constraints.maxWidth;
                  return Stack(
                    fit: StackFit.expand,
                    children: [
                      Container(
                        decoration: const BoxDecoration(
                          gradient: LinearGradient(
                            colors: [
                              Color(0xFF4CC38A),
                              Color(0xFF4CC38A),
                              Color(0xFFE8B44A),
                              Color(0xFFE5484D),
                            ],
                            stops: [0.0, 0.62, 0.84, 1.0],
                          ),
                        ),
                      ),
                      Positioned(
                        left: width * peak,
                        right: 0,
                        top: 0,
                        bottom: 0,
                        child: const ColoredBox(color: UiTokens.surface),
                      ),
                      if (peak > 0)
                        Positioned(
                          left: (width * rms - 1).clamp(0.0, width - 2),
                          top: 0,
                          bottom: 0,
                          child: const SizedBox(
                            width: 2,
                            child: ColoredBox(color: Colors.white70),
                          ),
                        ),
                      if (hold > 0)
                        Positioned(
                          left: (width * hold - 1).clamp(0.0, width - 2),
                          top: 0,
                          bottom: 0,
                          child: const SizedBox(
                            width: 2,
                            child: ColoredBox(color: Colors.white),
                          ),
                        ),
                    ],
                  );
                },
              ),
            ),
          ),
        ),
        const SizedBox(width: 4),
        SizedBox(
          width: 30,
          child: Text(
            peakDb <= -60 ? '—' : peakDb.toStringAsFixed(0),
            textAlign: TextAlign.right,
            style: const TextStyle(
              fontSize: 9,
              color: UiTokens.muted,
              fontFeatures: [FontFeature.tabularFigures()],
            ),
          ),
        ),
      ],
    );
  }
}
