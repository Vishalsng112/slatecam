import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'ui_tokens.dart';
import 'widgets.dart';

/// Lens + zoom control driven entirely by the probe report.
///
/// The rail is a single vertical strip: min/max zoom at the ends, lens switch
/// points marked on the track, and the current zoom printed inside the thumb.
/// Lens names are no longer repeated above the bar.
class ZoomPlugin extends StatelessWidget {
  const ZoomPlugin({
    super.key,
    required this.state,
    required this.host,
    this.compact = false,
  });

  final CameraState state;
  final SlateCamHostApi host;

  /// Short landscape rail; keeps the control proportionate on phone screens.
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final lenses = state.lenses.where((lens) => lens.facing == 'back').toList();
    final canZoom = state.zoomMax > state.zoomMin + 0.01;
    if (!canZoom) return const SizedBox.shrink();

    final logicalActive = lenses.any(
      (lens) => lens.logical && lens.id == state.cameraId,
    );
    final activePhysical = _activePhysical(lenses);
    final base = logicalActive ? 1.0 : (activePhysical?.zoomRatio ?? 1.0);
    final min = state.zoomMin * base;
    final max = state.zoomMax * base;
    final value = (state.zoomRatio * base).clamp(min, max).toDouble();
    final marks = _lensMarks(lenses, min, max);

    return GlassSurface(
      radius: 26,
      padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 10),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            _formatZoom(max),
            textAlign: TextAlign.center,
            style: TextStyle(
              color: UiTokens.text,
              fontSize: 10,
              fontWeight: FontWeight.w700,
              fontFeatures: [FontFeature.tabularFigures()],
              shadows: [
                Shadow(
                  color: Colors.black.withValues(alpha: 0.9),
                  blurRadius: 4,
                ),
              ],
            ),
          ),
          const SizedBox(height: 5),
          RotatedBox(
            quarterTurns: 3,
            child: SizedBox(
              width: compact ? 92 : 156,
              height: 48,
              child: _ZoomTrack(
                min: min,
                max: max,
                value: value,
                valueLabel: _formatZoom(value),
                marks: marks,
                onChanged: (effective) {
                  final ratio = (effective / base).clamp(
                    state.zoomMin,
                    state.zoomMax,
                  );
                  host.setZoom(ratio.toDouble());
                },
              ),
            ),
          ),
          const SizedBox(height: 5),
          Text(
            _formatZoom(min),
            textAlign: TextAlign.center,
            style: TextStyle(
              color: UiTokens.text,
              fontSize: 10,
              fontWeight: FontWeight.w700,
              fontFeatures: [FontFeature.tabularFigures()],
              shadows: [
                Shadow(
                  color: Colors.black.withValues(alpha: 0.9),
                  blurRadius: 4,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  LensOption? _activePhysical(List<LensOption> lenses) {
    for (final lens in lenses) {
      if (!lens.logical && lens.id == state.cameraId) return lens;
    }
    return null;
  }

  /// Absolute ratios of every lens stop inside the current zoom range.
  List<double> _lensMarks(List<LensOption> lenses, double min, double max) {
    final seen = <int>{};
    final marks = <double>[];
    for (final lens in lenses) {
      final ratio = lens.logical ? lens.stopRatio : lens.zoomRatio;
      if (ratio < min - 0.01 || ratio > max + 0.01) continue;
      final key = (ratio * 100).round();
      if (seen.add(key)) marks.add(ratio.clamp(min, max).toDouble());
    }
    marks.sort();
    return marks;
  }

  String _formatZoom(double value) {
    if (value < 1.0) return '${value.toStringAsFixed(2)}×';
    if (value < 10.0) return '${value.toStringAsFixed(1)}×';
    return '${value.round()}×';
  }
}

/// A full-width zoom strip with a large thumb.
///
/// The whole 48 lp area is an opaque drag target: a tap or drag anywhere jumps
/// the thumb there, so there is no tiny track or separate hit box to miss. The
/// thumb follows the finger during a gesture and holds the requested value until
/// the camera ramp catches up.
class _ZoomTrack extends StatefulWidget {
  const _ZoomTrack({
    required this.min,
    required this.max,
    required this.value,
    required this.valueLabel,
    required this.marks,
    required this.onChanged,
  });

  final double min;
  final double max;
  final double value;
  final String valueLabel;
  final List<double> marks;
  final ValueChanged<double> onChanged;

  @override
  State<_ZoomTrack> createState() => _ZoomTrackState();
}

class _ZoomTrackState extends State<_ZoomTrack> {
  double? _dragValue;

  double get _shown =>
      (_dragValue ?? widget.value).clamp(widget.min, widget.max);

  @override
  void didUpdateWidget(covariant _ZoomTrack oldWidget) {
    super.didUpdateWidget(oldWidget);
    final drag = _dragValue;
    if (drag != null && (widget.value - drag).abs() <= 0.01) {
      _dragValue = null;
    }
  }

  double _fraction(double value) {
    if (widget.max <= widget.min || widget.min <= 0) return 0;
    return (math.log(value / widget.min) / math.log(widget.max / widget.min))
        .clamp(0.0, 1.0)
        .toDouble();
  }

  double _valueAt(double fraction) {
    if (widget.max <= widget.min || widget.min <= 0) return widget.min;
    return widget.min *
        math.pow(widget.max / widget.min, fraction.clamp(0.0, 1.0));
  }

  void _seek(Offset local, double width) {
    if (width <= 0 || widget.max <= widget.min) return;
    final fraction = (local.dx / width).clamp(0.0, 1.0);
    final value = _valueAt(fraction);
    setState(() => _dragValue = value);
    widget.onChanged(value);
  }

  void _step(double direction) {
    // A constant ratio per step feels even across a 0.6-10x rail.
    final factor = math.pow(widget.max / widget.min, 1 / 20).toDouble();
    final value = (widget.value * (direction > 0 ? factor : 1 / factor)).clamp(
      widget.min,
      widget.max,
    );
    setState(() => _dragValue = value);
    widget.onChanged(value);
  }

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final width = constraints.maxWidth;
        final fraction = _fraction(_shown);
        const thumbSize = 32.0;
        final trackWidth = (width - thumbSize).clamp(0.0, double.infinity);
        return Semantics(
          label: 'Zoom',
          value: widget.valueLabel,
          onIncrease: () => _step(1),
          onDecrease: () => _step(-1),
          child: GestureDetector(
            behavior: HitTestBehavior.opaque,
            onTapDown: (details) => _seek(details.localPosition, width),
            onHorizontalDragStart: (details) =>
                _seek(details.localPosition, width),
            onHorizontalDragUpdate: (details) =>
                _seek(details.localPosition, width),
            child: SizedBox(
              height: 48,
              child: Stack(
                children: [
                  Positioned(
                    left: thumbSize / 2,
                    right: thumbSize / 2,
                    top: 21,
                    height: 6,
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: Colors.black.withValues(alpha: 0.55),
                        borderRadius: BorderRadius.circular(3),
                      ),
                    ),
                  ),
                  Positioned(
                    left: thumbSize / 2,
                    top: 21,
                    height: 6,
                    width: fraction * trackWidth,
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: UiTokens.accent,
                        borderRadius: BorderRadius.circular(3),
                      ),
                    ),
                  ),
                  for (final mark in widget.marks)
                    Positioned(
                      left: thumbSize / 2 + _fraction(mark) * trackWidth - 1,
                      top: 14,
                      width: 2,
                      height: 20,
                      child: DecoratedBox(
                        decoration: BoxDecoration(
                          color: UiTokens.text.withValues(alpha: 0.55),
                          borderRadius: BorderRadius.circular(1),
                        ),
                      ),
                    ),
                  Positioned(
                    left: fraction * trackWidth,
                    top: (48 - thumbSize) / 2,
                    width: thumbSize,
                    height: thumbSize,
                    child: Container(
                      alignment: Alignment.center,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        color: UiTokens.accent,
                        border: Border.all(
                          color: UiTokens.background,
                          width: 2,
                        ),
                        boxShadow: [
                          BoxShadow(
                            color: Colors.black.withValues(alpha: 0.35),
                            blurRadius: 6,
                          ),
                        ],
                      ),
                      child: RotatedBox(
                        quarterTurns: 1,
                        child: FittedBox(
                          fit: BoxFit.scaleDown,
                          child: Text(
                            widget.valueLabel,
                            maxLines: 1,
                            style: const TextStyle(
                              color: Colors.black,
                              fontSize: 8,
                              fontWeight: FontWeight.w900,
                              fontFeatures: [FontFeature.tabularFigures()],
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        );
      },
    );
  }
}

/// Named zoom stops with a continuous slider between them.
///
/// The stops are circular quick presets; the slider covers every value between
/// the lens limits (log scale, so 1×–2× gets as much travel as 2×–4×). The
/// active/nearest stop fills amber. All native calls stay in this widget.
class ZoomStopRail extends StatefulWidget {
  const ZoomStopRail({
    super.key,
    required this.state,
    required this.host,
    this.compact = false,
  });

  final CameraState state;
  final SlateCamHostApi host;
  final bool compact;

  @override
  State<ZoomStopRail> createState() => _ZoomStopRailState();
}

class _ZoomStopRailState extends State<ZoomStopRail> {
  double? _draft;

  CameraState get state => widget.state;

  double get _min => state.zoomMin <= 0 ? 1.0 : state.zoomMin;
  double get _max => state.zoomMax < _min ? _min : state.zoomMax;
  double get _value => (_draft ?? state.zoomRatio).clamp(_min, _max);

  /// Log travel: 1×–2× gets as much slider room as 2×–4×.
  double get _fraction {
    if (_max <= _min) return 0;
    return (math.log(_value / _min) / math.log(_max / _min)).clamp(0.0, 1.0);
  }

  List<double> get _stops {
    final candidates = <double>[
      _min,
      if (1.0 > _min && 1.0 < _max) 1.0,
      if (1.5 > _min && 1.5 < _max) 1.5,
      if (2.0 > _min && 2.0 < _max) 2.0,
      if (4.0 > _min && 4.0 < _max) 4.0,
      if (10.0 > _min && 10.0 < _max) 10.0,
      _max,
    ];
    final unique = <double>[];
    for (final value in candidates) {
      if (unique.every((other) => (other - value).abs() > 0.01)) {
        unique.add(value);
      }
    }
    return unique;
  }

  String _label(double value) {
    final text = value >= 10
        ? value.toStringAsFixed(0)
        : value.toStringAsFixed(value % 1 == 0 ? 0 : 1);
    return '×$text';
  }

  @override
  void didUpdateWidget(covariant ZoomStopRail oldWidget) {
    super.didUpdateWidget(oldWidget);
    // The native readout caught up with the gesture: release the local draft so
    // the thumb tracks the authoritative zoom again.
    if (oldWidget.state.zoomRatio != state.zoomRatio && _draft != null) {
      if ((state.zoomRatio - _draft!).abs() < 0.02) _draft = null;
    }
  }

  @override
  Widget build(BuildContext context) {
    // Vlog uses the selected back-lens set as one absolute zoom scale so the
    // rail includes wide through tele stops; front lenses are not integrated.
    if (widget.state.lensSetMode == 'set' &&
        _vlogLensStops(widget.state).isNotEmpty) {
      return _VlogZoomRail(
        state: widget.state,
        host: widget.host,
        compact: widget.compact,
      );
    }
    final stops = _stops;
    // The slider puts the minimum at the bottom and the maximum at the top, so
    // the preset circles use the same order (highest value highest on screen).
    final ordered = stops.reversed.toList();
    final circle = widget.compact ? 36.0 : 40.0;
    // 44 lp is the minimum comfortable touch lane; the visible track stays slim
    // inside it so a near miss still grabs the slider instead of the preview.
    final sliderWidth = widget.compact ? 44.0 : 48.0;
    final sliderHeight = stops.length * (circle + 3);
    return GestureDetector(
      // The rail sits on top of the preview's tap-to-focus surface. The stops
      // and the slider win their own gestures; this opaque no-op keeps taps in
      // the padding and gaps between them from focusing the camera.
      behavior: HitTestBehavior.opaque,
      excludeFromSemantics: true,
      onTap: () {},
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          _ZoomReadout(label: _label(_value), width: sliderWidth),
          const SizedBox(height: 6),
          Row(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.center,
            children: [
              Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  for (final stop in ordered) ...[
                    _ZoomStopCircle(
                      label: _label(stop),
                      diameter: circle,
                      selected: (stop - _value).abs() < 0.06,
                      onTap: () {
                        setState(() => _draft = null);
                        widget.host.setZoom(stop);
                      },
                    ),
                    if (stop != ordered.last) const SizedBox(height: 3),
                  ],
                ],
              ),
              const SizedBox(width: 6),
              SizedBox(
                width: sliderWidth,
                height: sliderHeight,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    // Dark groove behind the track keeps the thin line legible
                    // over a bright sky or a white wall.
                    Positioned(
                      left: (sliderWidth - 12) / 2,
                      top: 0,
                      bottom: 0,
                      width: 12,
                      child: DecoratedBox(
                        decoration: BoxDecoration(
                          color: Colors.black.withValues(alpha: 0.38),
                          borderRadius: BorderRadius.circular(6),
                        ),
                      ),
                    ),
                    RotatedBox(
                      quarterTurns: 3,
                      child: SliderTheme(
                        data: SliderTheme.of(context).copyWith(
                          trackHeight: 6,
                          thumbShape: const RoundSliderThumbShape(
                            enabledThumbRadius: 9,
                            elevation: 0,
                            pressedElevation: 0,
                          ),
                          overlayShape: const RoundSliderOverlayShape(
                            overlayRadius: 20,
                          ),
                          activeTrackColor: UiTokens.accent,
                          inactiveTrackColor: Colors.white.withValues(
                            alpha: 0.32,
                          ),
                          thumbColor: UiTokens.chrome,
                          overlayColor: UiTokens.accent.withValues(alpha: 0.2),
                          showValueIndicator: ShowValueIndicator.never,
                        ),
                        child: Slider(
                          min: 0,
                          max: 1,
                          value: _fraction,
                          onChanged: (fraction) {
                            final zoom = _min * math.pow(_max / _min, fraction);
                            setState(() => _draft = zoom.toDouble());
                            widget.host.setZoom(zoom.toDouble());
                          },
                          onChangeEnd: (_) => setState(() => _draft = null),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// Current zoom readout, aligned over the slider and visually distinct from
/// the circular preset stops: translucent black fill, amber outline and text.
class _ZoomReadout extends StatelessWidget {
  const _ZoomReadout({required this.label, required this.width});

  final String label;
  final double width;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      container: true,
      excludeSemantics: true,
      label: 'Current zoom $label',
      child: Container(
        width: width,
        height: 26,
        alignment: Alignment.center,
        decoration: BoxDecoration(
          color: Colors.black.withValues(alpha: 0.38),
          borderRadius: BorderRadius.circular(4),
          border: Border.all(color: UiTokens.accent, width: 1.2),
        ),
        child: FittedBox(
          fit: BoxFit.scaleDown,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 4),
            child: Text(
              label,
              style: const TextStyle(
                color: UiTokens.accent,
                fontSize: 12,
                fontWeight: FontWeight.w800,
                fontFeatures: UiTokens.tabular,
                shadows: UiTokens.textShadow,
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// One selected back lens on Vlog's absolute zoom scale.
class _VlogLensStop {
  const _VlogLensStop({
    required this.lens,
    required this.base,
    this.logicalId,
    this.logicalStop,
  });

  final LensSetLens lens;
  final double base;
  final String? logicalId;
  final double? logicalStop;
}

/// Absolute stops of the selected back lenses, lowest first.
List<_VlogLensStop> _vlogLensStops(CameraState state) {
  final selected = state.lensSetLenses.where(
    (lens) => lens.selected && lens.facing == 'back',
  );
  final stops = <_VlogLensStop>[];
  for (final lens in selected) {
    for (final option in state.lenses) {
      if (option.logical && option.physicalCameraId == lens.id) {
        stops.add(
          _VlogLensStop(
            lens: lens,
            base: option.zoomRatio,
            logicalId: option.id,
            logicalStop: option.stopRatio,
          ),
        );
        break;
      }
      if (!option.logical && option.id == lens.id) {
        stops.add(_VlogLensStop(lens: lens, base: option.zoomRatio));
        break;
      }
    }
  }
  stops.sort((a, b) => a.base.compareTo(b.base));
  final unique = <_VlogLensStop>[];
  for (final stop in stops) {
    if (unique.every((other) => (other.base - stop.base).abs() > 0.01)) {
      unique.add(stop);
    }
  }
  return unique;
}

/// Vlog's integrated back-lens zoom rail.
///
/// The rail is absolute (0.6×, 1×, 2×…), not relative to the active lens. A
/// lens stop switches the physical lens and then applies the requested digital
/// offset; a digital stop stays on the highest lens at or below the value.
class _VlogZoomRail extends StatefulWidget {
  const _VlogZoomRail({
    required this.state,
    required this.host,
    this.compact = false,
  });

  final CameraState state;
  final SlateCamHostApi host;
  final bool compact;

  @override
  State<_VlogZoomRail> createState() => _VlogZoomRailState();
}

class _VlogZoomRailState extends State<_VlogZoomRail> {
  double? _dragValue;
  String? _pendingLens;
  double? _pendingValue;
  double _maxCache = 0;

  CameraState get state => widget.state;

  List<_VlogLensStop> get _stops => _vlogLensStops(state);

  double get _min => _stops.isEmpty ? 1 : _stops.first.base;

  double get _max {
    if (_stops.isEmpty) return 1;
    return math.max(
      _maxCache,
      math.max(_stops.last.base * state.zoomMax, _stops.last.base),
    );
  }

  @override
  void initState() {
    super.initState();
    _rememberMax();
  }

  void _rememberMax() {
    final stops = _vlogLensStops(state);
    if (stops.isEmpty) return;
    final candidate = stops.last.base * state.zoomMax;
    if (candidate > _maxCache) _maxCache = candidate;
  }

  _VlogLensStop? _activeStop(List<_VlogLensStop> stops) {
    if (stops.isEmpty) return null;
    final id = state.activePhysicalCameraId ?? state.cameraId;
    for (final stop in stops) {
      if (stop.lens.id == id || stop.lens.id == state.cameraId) return stop;
    }
    for (final stop in stops) {
      if (stop.logicalId != null && stop.logicalId == state.cameraId) {
        return stop;
      }
    }
    return stops.first;
  }

  String _label(double value) {
    if (value >= 10 || value % 1 == 0) {
      return '×${value.toStringAsFixed(0)}';
    }
    return '×${value.toStringAsFixed(1)}';
  }

  double _fraction(double value) {
    if (_max <= _min) return 0;
    return (math.log(value / _min) / math.log(_max / _min))
        .clamp(0.0, 1.0)
        .toDouble();
  }

  double _valueAt(double fraction) =>
      _min * math.pow(_max / _min, fraction.clamp(0.0, 1.0));

  double _activeValue(_VlogLensStop active) {
    final logical = state.lenses.any(
      (lens) => lens.logical && lens.id == state.cameraId,
    );
    if (logical) {
      return math.max(state.zoomRatio, active.base).clamp(_min, _max);
    }
    return (state.zoomRatio * active.base).clamp(_min, _max);
  }

  _VlogLensStop _stopFor(double target) {
    final stops = _stops;
    var chosen = stops.first;
    for (final stop in stops) {
      if (stop.base <= target + 0.001) chosen = stop;
    }
    return chosen;
  }

  double _relative(_VlogLensStop stop, double target) {
    final logical = state.lenses.any(
      (lens) => lens.logical && lens.id == state.cameraId,
    );
    if (logical) return target;
    return target / stop.base;
  }

  void _select(_VlogLensStop stop, double target) {
    final active = _activeStop(_stops);
    if (active?.lens.id == stop.lens.id) {
      setState(() => _dragValue = target);
      widget.host.setZoom(_relative(stop, target));
      return;
    }
    _pendingLens = stop.lens.id;
    _pendingValue = target;
    setState(() => _dragValue = target);
    widget.host.selectLens(stop.lens.id);
  }

  @override
  void didUpdateWidget(covariant _VlogZoomRail oldWidget) {
    super.didUpdateWidget(oldWidget);
    _rememberMax();
    final pending = _pendingValue;
    final pendingLens = _pendingLens;
    if (pending != null && pendingLens != null) {
      final stops = _vlogLensStops(state);
      final active = _activeStop(stops);
      if (active?.lens.id == pendingLens) {
        _pendingLens = null;
        _pendingValue = null;
        widget.host.setZoom(_relative(active!, pending));
      }
    }
    final drag = _dragValue;
    if (drag != null && _pendingValue == null) {
      final active = _activeStop(_stops);
      if (active != null &&
          (_activeValue(active) - drag).abs() < 0.03) {
        _dragValue = null;
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final stops = _stops;
    if (stops.isEmpty) return const SizedBox.shrink();
    final active = _activeStop(stops)!;
    final quick = <double>[
      for (final stop in stops) stop.base,
      for (final value in const [1.5, 2.0, 4.0, 10.0])
        if (value > _min && value < _max) value,
      _max,
    ];
    quick.sort();
    final ordered = <double>[];
    for (final value in quick) {
      if (ordered.every((other) => (other - value).abs() > 0.01)) {
        ordered.add(value);
      }
    }
    ordered.sort((a, b) => b.compareTo(a));
    final value = (_dragValue ?? _activeValue(active)).clamp(_min, _max);
    final circle = widget.compact ? 36.0 : 40.0;
    final sliderWidth = widget.compact ? 44.0 : 48.0;
    final sliderHeight = ordered.length * (circle + 3);
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () {},
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          _ZoomReadout(label: _label(value), width: sliderWidth),
          const SizedBox(height: 6),
          Row(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.center,
            children: [
              Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  for (final stop in ordered) ...[
                    _ZoomStopCircle(
                      label: _label(stop),
                      diameter: circle,
                      selected: (stop - value).abs() < 0.06,
                      onTap: () => _select(_stopFor(stop), stop),
                    ),
                    if (stop != ordered.last) const SizedBox(height: 3),
                  ],
                ],
              ),
              const SizedBox(width: 6),
              SizedBox(
                width: sliderWidth,
                height: sliderHeight,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    Positioned(
                      left: (sliderWidth - 12) / 2,
                      top: 0,
                      bottom: 0,
                      width: 12,
                      child: DecoratedBox(
                        decoration: BoxDecoration(
                          color: Colors.black.withValues(alpha: 0.38),
                          borderRadius: BorderRadius.circular(6),
                        ),
                      ),
                    ),
                    RotatedBox(
                      quarterTurns: 3,
                      child: SliderTheme(
                        data: SliderTheme.of(context).copyWith(
                          trackHeight: 6,
                          thumbShape: const RoundSliderThumbShape(
                            enabledThumbRadius: 9,
                            elevation: 0,
                            pressedElevation: 0,
                          ),
                          overlayShape: const RoundSliderOverlayShape(
                            overlayRadius: 20,
                          ),
                          activeTrackColor: UiTokens.accent,
                          inactiveTrackColor: Colors.white.withValues(
                            alpha: 0.32,
                          ),
                          thumbColor: UiTokens.chrome,
                          overlayColor: UiTokens.accent.withValues(alpha: 0.2),
                          showValueIndicator: ShowValueIndicator.never,
                        ),
                        child: Slider(
                          min: 0,
                          max: 1,
                          value: _fraction(value),
                          onChanged: (fraction) {
                            final target = _valueAt(fraction);
                            final stop = _stopFor(target);
                            setState(() => _dragValue = target);
                            if (_activeStop(stops)?.lens.id == stop.lens.id) {
                              widget.host.setZoom(_relative(stop, target));
                            }
                          },
                          onChangeEnd: (fraction) {
                            final target = _valueAt(fraction);
                            _select(_stopFor(target), target);
                          },
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _ZoomStopCircle extends StatelessWidget {
  const _ZoomStopCircle({
    required this.label,
    required this.diameter,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final double diameter;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      selected: selected,
      label: 'Zoom $label',
      child: Material(
        color: selected ? UiTokens.selectedFill : UiTokens.chrome,
        shape: const CircleBorder(),
        child: InkWell(
          customBorder: const CircleBorder(),
          onTap: onTap,
          child: Container(
            width: diameter,
            height: diameter,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              border: Border.all(
                color: Colors.white.withValues(alpha: selected ? 0.5 : 0.25),
              ),
            ),
            child: FittedBox(
              fit: BoxFit.scaleDown,
              child: Padding(
                padding: const EdgeInsets.all(3),
                child: Text(
                  label,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w800,
                    fontFeatures: UiTokens.tabular,
                    color: selected ? Colors.white : UiTokens.onChrome,
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
