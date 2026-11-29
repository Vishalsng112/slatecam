import 'dart:ui' as ui;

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
    // A BoxDecoration paints either its colour or its gradient, never both.
    // Bake the translucent tint into the gradient so the panel keeps its
    // material density while still showing the preview behind it. A fully
    // transparent tint skips the wash entirely: only the hairline remains.
    final transparent = tint.a == 0;
    final surface = DecoratedBox(
      decoration: BoxDecoration(
        borderRadius: radiusValue,
        border: Border.all(color: borderColor),
        gradient: transparent
            ? null
            : LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  Color.alphaBlend(UiTokens.glassHighlight, tint),
                  tint,
                  Color.alphaBlend(
                    Colors.black.withValues(alpha: 0.12),
                    tint,
                  ),
                ],
                stops: const [0, 0.55, 1],
              ),
      ),
      child: Padding(padding: padding, child: child),
    );
    final content = blurred
        ? ClipRRect(
            borderRadius: radiusValue,
            child: BackdropFilter(
              filter: ui.ImageFilter.blur(
                sigmaX: blurSigma,
                sigmaY: blurSigma,
                tileMode: TileMode.clamp,
              ),
              child: surface,
            ),
          )
        : surface;
    return Padding(padding: margin, child: content);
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
      tint: selected ? UiTokens.accent.withValues(alpha: 0.20) : tint,
      blurred: blurred,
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
            ? UiTokens.onAccent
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
                tint: selected
                    ? UiTokens.accent.withValues(alpha: 0.82)
                    : UiTokens.glassTint,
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
    final accent = tint ?? UiTokens.muted;
    final titleStyle = Theme.of(context).textTheme.labelSmall
        ?.copyWith(color: accent, letterSpacing: 0.6);
    return Semantics(
      container: true,
      label: '$title settings',
      child: Container(
        width: double.infinity,
        margin: const EdgeInsets.only(bottom: 10),
        decoration: BoxDecoration(
          color: Colors.transparent,
          borderRadius: BorderRadius.circular(UiTokens.radius),
          border: Border.all(color: UiTokens.glassBorder),
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(UiTokens.radius),
          child: IntrinsicHeight(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Container(width: 3, color: accent.withValues(alpha: 0.75)),
                Expanded(
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(10, 10, 10, 10),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Expanded(
                              child: Text(
                                title.toUpperCase(),
                                style: titleStyle,
                              ),
                            ),
                            ?trailing,
                          ],
                        ),
                        const SizedBox(height: 8),
                        child,
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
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

  @override
  Widget build(BuildContext context) {
    final clamped = value.clamp(min, max).toDouble();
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
          min: min,
          max: max == min ? min + 1 : max,
          value: max == min ? min : clamped,
          divisions: divisions,
          onChanged: enabled ? onChanged : null,
          onChangeEnd: enabled ? onChangeEnd : null,
        ),
      ],
    );
  }
}

class ReadoutChip extends StatelessWidget {
  const ReadoutChip({
    super.key,
    required this.label,
    required this.value,
    required this.onTap,
    this.icon,
    this.accent = false,
  });

  final String label;
  final String value;
  final VoidCallback onTap;
  final IconData? icon;
  final bool accent;

  @override
  Widget build(BuildContext context) {
    final color = accent ? UiTokens.accent : UiTokens.text;
    return Semantics(
      button: true,
      label: '$label $value',
      child: GlassPill(
        onTap: onTap,
        radius: 14,
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (icon != null) ...[
              Icon(icon, size: 13, color: UiTokens.muted),
              const SizedBox(width: 6),
            ],
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  label,
                  style: const TextStyle(
                    color: UiTokens.muted,
                    fontSize: 9,
                    fontWeight: FontWeight.w600,
                    letterSpacing: 0.4,
                  ),
                ),
                Text(
                  value,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    color: color,
                    fontSize: 12,
                    fontWeight: FontWeight.w700,
                    fontFeatures: UiTokens.tabular,
                  ),
                ),
              ],
            ),
          ],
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

/// Compact mode badge for the capture carousel: `4K · 30` / `1080p · 24`.
String recordingModeBadge(RecordingMode mode) {
  final size = switch (mode.resolution) {
    '8K' => '8K',
    '4K' => '4K',
    '1440' => '1440',
    '1080' => '1080p',
    '720' => '720p',
    _ => mode.resolution,
  };
  final depth = mode.bitDepth == 10 ? ' · 10b' : '';
  return '$size ${mode.aspect} · ${mode.fps.toInt()}$depth';
}

String humanizeWireValue(String value) =>
    value.replaceAll('_', ' ').replaceAll('-', ' ');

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
