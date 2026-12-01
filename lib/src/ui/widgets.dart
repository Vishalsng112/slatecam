import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'ui_tokens.dart';

/// Translucent material used by every floating surface.
///
/// The tint stays light enough that the live viewfinder remains readable
/// through the panel. [blurred] is on for chrome that sits directly over the
/// preview; cards inside the control sheet turn it off to avoid stacking
/// backdrop filters.
class GlassSurface extends StatelessWidget {
  const GlassSurface({
    super.key,
    required this.child,
    this.radius = UiTokens.radius,
    this.borderRadius,
    this.padding = EdgeInsets.zero,
    this.margin = EdgeInsets.zero,
    this.tint = UiTokens.glassTint,
    this.borderColor = UiTokens.glassBorder,
    this.blurSigma = 20,
    this.blurred = false,
  });

  final Widget child;
  final double radius;
  final BorderRadius? borderRadius;
  final EdgeInsetsGeometry padding;
  final EdgeInsetsGeometry margin;
  final Color tint;
  final Color borderColor;
  final double blurSigma;
  final bool blurred;

  @override
  Widget build(BuildContext context) {
    final radiusValue = borderRadius ?? BorderRadius.circular(radius);
    // mcpro surfaces are flat and opaque. A transparent tint is still allowed
    // for the profile-tuning deck, where the preview must show through.
    final transparent = tint.a == 0;
    final surface = DecoratedBox(
      decoration: BoxDecoration(
        color: transparent ? null : tint,
        borderRadius: radiusValue,
        border: Border.all(color: borderColor),
      ),
      child: Padding(padding: padding, child: child),
    );
    return Padding(padding: margin, child: surface);
  }
}

/// Compact glass pill for labels and one-tap readouts.
class GlassPill extends StatelessWidget {
  const GlassPill({
    super.key,
    required this.child,
    this.onTap,
    this.padding = const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
    this.radius = 999,
    this.tint = UiTokens.glassTint,
    this.blurred = false,
    this.selected = false,
  });

  final Widget child;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry padding;
  final double radius;
  final Color tint;
  final bool blurred;
  final bool selected;

  @override
  Widget build(BuildContext context) {
    final body = GlassSurface(
      radius: radius,
      padding: padding,
      tint: selected ? UiTokens.selectedFill : tint,
      blurred: false,
      child: child,
    );
    if (onTap == null) return body;
    return Material(
      color: Colors.transparent,
      borderRadius: BorderRadius.circular(radius),
      child: InkWell(
        borderRadius: BorderRadius.circular(radius),
        onTap: onTap,
        child: body,
      ),
    );
  }
}

/// Round glass action. Keeps a 44 dp touch target and a semantic label.
class GlassIconButton extends StatelessWidget {
  const GlassIconButton({
    super.key,
    required this.icon,
    required this.tooltip,
    this.onPressed,
    this.size = 44,
    this.iconSize = 20,
    this.selected = false,
    this.color,
  });

  final IconData icon;
  final String tooltip;
  final VoidCallback? onPressed;
  final double size;
  final double iconSize;
  final bool selected;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final enabled = onPressed != null;
    final foreground =
        color ??
        (selected
            ? UiTokens.onChrome
            : enabled
            ? UiTokens.text
            : UiTokens.muted.withValues(alpha: 0.5));
    return Semantics(
      button: true,
      enabled: enabled,
      selected: selected,
      label: tooltip,
      child: Tooltip(
        message: tooltip,
        child: SizedBox(
          width: size,
          height: size,
          child: Material(
            color: Colors.transparent,
            shape: const CircleBorder(),
            child: InkWell(
              customBorder: const CircleBorder(),
              onTap: onPressed,
              child: GlassSurface(
                radius: size,
                tint: selected ? UiTokens.selectedFill : UiTokens.chromeDark,
                child: Icon(icon, size: iconSize, color: foreground),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class DeckCard extends StatelessWidget {
  const DeckCard({
    super.key,
    required this.title,
    required this.child,
    this.trailing,
    this.tint,
  });

  final String title;
  final Widget child;
  final Widget? trailing;

  /// Section accent. Used as a thin stripe and for the title, never as a full
  /// card wash: the sheet stays one calm Material surface.
  final Color? tint;

  @override
  Widget build(BuildContext context) {
    final accent = tint ?? UiTokens.accent;
    final titleStyle = Theme.of(context).textTheme.labelMedium?.copyWith(
      color: UiTokens.onPanel,
      fontWeight: FontWeight.w700,
      letterSpacing: 0.8,
    );
    return Semantics(
      container: true,
      label: '$title settings',
      child: Container(
        width: double.infinity,
        margin: const EdgeInsets.only(bottom: 2),
        decoration: BoxDecoration(
          color: UiTokens.surface.withValues(alpha: 0.55),
          borderRadius: BorderRadius.circular(UiTokens.radius),
          border: Border.all(
            color: UiTokens.panelActive.withValues(alpha: 0.7),
          ),
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(UiTokens.radius),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              // The amber header is the mcpro accordion cue: it names the
              // section and is the only place a card spends colour.
              Container(
                color: UiTokens.panelActive,
                padding: const EdgeInsets.fromLTRB(10, 6, 6, 6),
                child: Row(
                  children: [
                    Container(
                      width: 3,
                      height: 12,
                      margin: const EdgeInsets.only(right: 7),
                      color: accent,
                    ),
                    Expanded(
                      child: Text(title.toUpperCase(), style: titleStyle),
                    ),
                    ?trailing,
                  ],
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(10, 10, 10, 10),
                child: child,
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Focal-length lens circle shared by the Controls sheet shoot card and the
/// viewfinder shoot card. A single implementation keeps the tap, selection and
/// accessibility behaviour identical in both places.
class ShootLensCircle extends StatelessWidget {
  const ShootLensCircle({
    super.key,
    required this.label,
    required this.tooltip,
    required this.selected,
    this.semanticLabel,
    this.enabled = true,
    this.onTap,
    this.size = 50,
    this.circleSize = 42,
    this.accent = UiTokens.accent,
  });

  final String label;
  final String tooltip;
  final bool selected;
  final String? semanticLabel;
  final bool enabled;
  final VoidCallback? onTap;
  final double size;
  final double circleSize;
  final Color accent;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      selected: selected,
      enabled: enabled,
      label: semanticLabel ?? tooltip,
      child: Tooltip(
        message: tooltip,
        child: Material(
          color: Colors.transparent,
          shape: const CircleBorder(),
          child: InkWell(
            customBorder: const CircleBorder(),
            onTap: enabled ? onTap : null,
            child: SizedBox(
              width: size,
              height: size,
              child: Center(
                child: Container(
                  width: circleSize,
                  height: circleSize,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: selected
                        ? UiTokens.selectedFill
                        : UiTokens.chromeDark,
                    border: Border.all(
                      color: selected
                          ? UiTokens.selectedFill
                          : Colors.white.withValues(alpha: 0.22),
                    ),
                  ),
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Text(
                      label,
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        fontSize: 10,
                        height: 1.05,
                        fontWeight: FontWeight.w800,
                        color: selected
                            ? UiTokens.background
                            : enabled
                            ? UiTokens.text
                            : UiTokens.muted.withValues(alpha: 0.5),
                      ),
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
}

/// Detects a one-finger upward swipe without entering the gesture arena.
///
/// The viewfinder already uses a scale recognizer for pinch zoom, and the shoot
/// card contains horizontal lists; both can win a vertical drag before a plain
/// `GestureDetector` sees it. A raw pointer listener receives the swipe anyway,
/// so the Controls sheet opens reliably from either surface.
class SwipeUpDetector extends StatefulWidget {
  const SwipeUpDetector({
    super.key,
    required this.child,
    required this.onSwipeUp,
    this.minDistance = 60,
    this.enabled = true,
  });

  final Widget child;
  final VoidCallback onSwipeUp;

  /// Vertical distance in logical pixels before the swipe counts.
  final double minDistance;
  final bool enabled;

  @override
  State<SwipeUpDetector> createState() => _SwipeUpDetectorState();
}

class _SwipeUpDetectorState extends State<SwipeUpDetector> {
  int? _pointer;
  Offset? _start;
  double _dx = 0;
  double _dy = 0;
  bool _multi = false;

  @override
  Widget build(BuildContext context) {
    return Listener(
      behavior: HitTestBehavior.translucent,
      onPointerDown: _down,
      onPointerMove: _move,
      onPointerUp: _end,
      onPointerCancel: _end,
      child: widget.child,
    );
  }

  void _down(PointerDownEvent event) {
    if (_pointer != null) {
      _multi = true;
      return;
    }
    _pointer = event.pointer;
    _start = event.position;
    _dx = 0;
    _dy = 0;
    _multi = false;
  }

  void _move(PointerMoveEvent event) {
    if (event.pointer != _pointer) return;
    final start = _start;
    if (start == null) return;
    _dx = event.position.dx - start.dx;
    _dy = event.position.dy - start.dy;
  }

  void _end(PointerEvent event) {
    if (event.pointer != _pointer) return;
    final dy = _dy;
    final dx = _dx;
    final multi = _multi;
    _pointer = null;
    _start = null;
    _multi = false;
    _dx = 0;
    _dy = 0;
    if (!widget.enabled || multi) return;
    if (dy < -widget.minDistance && dy.abs() > dx.abs() * 1.2) {
      widget.onSwipeUp();
    }
  }
}

class LabeledSlider extends StatelessWidget {
  const LabeledSlider({
    super.key,
    required this.label,
    required this.valueLabel,
    required this.value,
    required this.min,
    required this.max,
    this.divisions,
    this.onChanged,
    this.onChangeEnd,
    this.onReset,
    this.enabled = true,
    this.logarithmic = false,
  });

  final String label;
  final String valueLabel;
  final double value;
  final double min;
  final double max;
  final int? divisions;
  final ValueChanged<double>? onChanged;
  final ValueChanged<double>? onChangeEnd;

  /// Shows a small reset-to-default action when provided.
  final VoidCallback? onReset;
  final bool enabled;

  /// Maps the track logarithmically so positive ranges with a wide span (for
  /// example 1/8000 s to 1/50 s) give each stop equal travel.
  final bool logarithmic;

  @override
  Widget build(BuildContext context) {
    final clamped = value.clamp(min, max).toDouble();
    final logSpan = logarithmic && min > 0 && max > min;
    final sliderValue = logSpan
        ? (math.log(clamped / min) / math.log(max / min)).clamp(0.0, 1.0)
        : (max == min ? min : clamped);
    double toValue(double slider) =>
        logSpan ? min * math.pow(max / min, slider).toDouble() : slider;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Expanded(
              child: Text(label, style: Theme.of(context).textTheme.bodyMedium),
            ),
            if (onReset != null)
              IconButton(
                tooltip: 'Reset to default',
                visualDensity: VisualDensity.compact,
                padding: EdgeInsets.zero,
                constraints: const BoxConstraints.tightFor(
                  width: 22,
                  height: 22,
                ),
                onPressed: onReset,
                icon: const Icon(Icons.restart_alt, size: 14),
              ),
            Text(
              valueLabel,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(fontFeatures: UiTokens.tabular),
              textAlign: TextAlign.right,
            ),
          ],
        ),
        Slider(
          min: logSpan ? 0 : min,
          max: logSpan ? 1 : (max == min ? min + 1 : max),
          value: sliderValue,
          divisions: divisions,
          onChanged: enabled
              ? (slider) => onChanged?.call(toValue(slider))
              : null,
          onChangeEnd: enabled
              ? (slider) => onChangeEnd?.call(toValue(slider))
              : null,
        ),
      ],
    );
  }
}

class ReadoutText extends StatelessWidget {
  const ReadoutText({
    super.key,
    required this.label,
    required this.value,
    required this.onTap,
  });

  final String label;
  final String value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: '$label $value',
      child: InkWell(
        borderRadius: BorderRadius.circular(6),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 2, vertical: 2),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.baseline,
            textBaseline: TextBaseline.alphabetic,
            children: [
              SizedBox(
                width: 52,
                child: Text(
                  label,
                  style: const TextStyle(
                    color: UiTokens.muted,
                    fontSize: 9,
                    fontWeight: FontWeight.w600,
                    letterSpacing: 0.4,
                  ),
                ),
              ),
              const SizedBox(width: 6),
              Text(
                value,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  color: UiTokens.text,
                  fontSize: 11,
                  fontWeight: FontWeight.w700,
                  fontFeatures: UiTokens.tabular,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class StatusPill extends StatelessWidget {
  const StatusPill({
    super.key,
    required this.child,
    this.color = UiTokens.muted,
    this.icon,
  });

  final Widget child;
  final Color color;
  final IconData? icon;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
      decoration: BoxDecoration(
        color: Color.alphaBlend(
          color.withValues(alpha: 0.14),
          UiTokens.glassTint,
        ),
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: color.withValues(alpha: 0.30)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: 12, color: color),
            const SizedBox(width: 4),
          ],
          child,
        ],
      ),
    );
  }
}

/// Compact mode badge for the capture carousel: `4K 16:9 · 24p` /
/// `1080p 16:9 · 30p`. Industry names stay familiar without vendor phrasing.
String recordingModeBadge(RecordingMode mode) {
  final size = switch (mode.resolution) {
    '8K' => '8K',
    '4K' => '4K',
    '1440' => '1440p',
    '1080' => '1080p',
    '720' => '720p',
    _ => mode.resolution,
  };
  final depth = mode.bitDepth == 10 ? ' · 10-bit' : '';
  return '$size ${mode.aspect} · ${mode.fpsLabel}p$depth';
}

String humanizeWireValue(String value) =>
    value.replaceAll('_', ' ').replaceAll('-', ' ');

/// Compact selectable chip used by the deck and the Vlog profiles card.
Widget modeChip({
  required String label,
  required String tooltip,
  required bool selected,
  required VoidCallback onTap,
  bool unsupported = false,
}) {
  return Tooltip(
    message: tooltip,
    child: ChoiceChip(
      visualDensity: VisualDensity.compact,
      materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
      labelPadding: EdgeInsets.zero,
      label: Text(
        label,
        style: TextStyle(
          fontSize: 10,
          shadows: UiTokens.textShadow,
          color: unsupported ? UiTokens.danger : null,
        ),
      ),
      selected: selected && !unsupported,
      onSelected: unsupported ? null : (_) => onTap(),
      selectedColor: UiTokens.accent.withValues(alpha: 0.25),
      backgroundColor: unsupported
          ? UiTokens.danger.withValues(alpha: 0.08)
          : null,
      side: unsupported
          ? BorderSide(color: UiTokens.danger.withValues(alpha: 0.75))
          : null,
    ),
  );
}

String formatDuration(int seconds) {
  final minutes = (seconds ~/ 60).toString().padLeft(2, '0');
  final remainder = (seconds % 60).toString().padLeft(2, '0');
  return '$minutes:$remainder';
}

String formatShutterMs(int nanoseconds) =>
    '${(nanoseconds / 1000000).toStringAsFixed(2)} ms';

String formatShutterFraction(int nanoseconds) {
  if (nanoseconds <= 0) return '—';
  final denominator = (1e9 / nanoseconds).round();
  return '1/$denominator';
}

String formatShutterSummary(int nanoseconds) =>
    '${formatShutterFraction(nanoseconds)} · ${formatShutterMs(nanoseconds)}';

String formatDiopters(double value) => '${value.toStringAsFixed(2)} D';

/// Short focal label shared by the deck, capture chrome and shoot-mode screen.
String lensFocalLabel(LensSetLens lens) {
  final match = RegExp(r'(\d+)mm').firstMatch(lens.label);
  if (match != null) return '${match.group(1)}mm';
  final digits = RegExp(r'\d+').firstMatch(lens.label)?.group(0);
  return digits != null ? '${digits}mm' : lens.role;
}

/// The false-colour bands painted by the shader, with the same RGB values.
/// It is preview-only and never reaches the encoder.
class FalseColorLegend extends StatelessWidget {
  const FalseColorLegend({super.key});

  static const bands = <(String, Color)>[
    ('0–2', Color(0xFF590080)),
    ('2–15', Color(0xFF001AE6)),
    ('15–40', Color(0xFF00CC00)),
    ('40–55', Color(0xFFE6E600)),
    ('55–75', Color(0xFFFF6600)),
    ('75+', Color(0xFFFF0000)),
  ];

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.fromLTRB(6, 4, 6, 5),
      decoration: BoxDecoration(
        color: Colors.black.withValues(alpha: 0.62),
        borderRadius: BorderRadius.circular(6),
        border: Border.all(color: UiTokens.border),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            'FALSE COLOUR · IRE',
            style: TextStyle(
              fontSize: 7,
              fontWeight: FontWeight.w800,
              letterSpacing: 0.6,
              color: UiTokens.muted,
            ),
          ),
          const SizedBox(height: 3),
          for (final (label, color) in bands)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 1),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Container(
                    width: 9,
                    height: 7,
                    decoration: BoxDecoration(
                      color: color,
                      borderRadius: BorderRadius.circular(1),
                    ),
                  ),
                  const SizedBox(width: 4),
                  Text(
                    label,
                    style: const TextStyle(
                      fontSize: 8,
                      fontWeight: FontWeight.w600,
                      color: UiTokens.text,
                    ),
                  ),
                ],
              ),
            ),
        ],
      ),
    );
  }
}
