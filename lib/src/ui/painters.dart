import 'dart:math' as math;
import 'dart:typed_data';

import 'package:flutter/material.dart';

import 'ui_tokens.dart';

int _analysisCount(Uint8List data, int index) =>
    data[index * 2] | (data[index * 2 + 1] << 8);

class HistogramPainter extends CustomPainter {
  HistogramPainter(this.bins);

  final Uint8List bins;

  @override
  void paint(Canvas canvas, Size size) {
    final count = bins.length ~/ 2;
    if (count == 0) return;
    var peak = 0;
    for (var i = 0; i < count; i++) {
      peak = math.max(peak, _analysisCount(bins, i));
    }
    if (peak == 0) return;
    final barWidth = size.width / count;
    final paint = Paint()..color = UiTokens.accent;
    for (var i = 0; i < count; i++) {
      final height = (_analysisCount(bins, i) / peak) * size.height;
      canvas.drawRect(
        Rect.fromLTWH(
          i * barWidth,
          size.height - height,
          barWidth * 0.8,
          height,
        ),
        paint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant HistogramPainter oldDelegate) =>
      oldDelegate.bins != bins;
}

class WaveformPainter extends CustomPainter {
  WaveformPainter(this.data, this.columns, this.bins);

  final Uint8List data;
  final int columns;
  final int bins;

  @override
  void paint(Canvas canvas, Size size) {
    if (columns <= 0 || bins <= 0 || data.length != columns * bins * 2) return;
    var peak = 0;
    for (var i = 0; i < columns * bins; i++) {
      peak = math.max(peak, _analysisCount(data, i));
    }
    if (peak == 0) return;

    final cellWidth = size.width / columns;
    final cellHeight = size.height / bins;
    final paint = Paint();

    for (var bin = 0; bin < bins; bin++) {
      for (var column = 0; column < columns; column++) {
        final count = _analysisCount(data, bin * columns + column);
        if (count == 0) continue;
        paint.color = UiTokens.accent.withValues(
          alpha: (count / peak).clamp(0.0, 1.0),
        );
        canvas.drawRect(
          Rect.fromLTWH(
            column * cellWidth,
            size.height - (bin + 1) * cellHeight,
            cellWidth,
            cellHeight,
          ),
          paint,
        );
      }
    }
  }

  @override
  bool shouldRepaint(covariant WaveformPainter oldDelegate) => true;
}

enum GuideType { thirds, center, safeArea, crosshair }

extension GuideTypeLabel on GuideType {
  String get label => switch (this) {
    GuideType.thirds => 'Thirds',
    GuideType.center => 'Centre',
    GuideType.safeArea => 'Safe',
    GuideType.crosshair => 'Crosshair',
  };
}

class GuidesPainter extends CustomPainter {
  GuidesPainter(this.type);

  final GuideType type;

  @override
  void paint(Canvas canvas, Size size) {
    final line = Paint()
      ..color = Colors.white.withValues(alpha: 0.35)
      ..strokeWidth = 1;

    switch (type) {
      case GuideType.thirds:
        for (var i = 1; i < 3; i++) {
          final dx = size.width * i / 3;
          final dy = size.height * i / 3;
          canvas.drawLine(Offset(dx, 0), Offset(dx, size.height), line);
          canvas.drawLine(Offset(0, dy), Offset(size.width, dy), line);
        }
      case GuideType.center:
        canvas.drawLine(
          Offset(size.width / 2, 0),
          Offset(size.width / 2, size.height),
          line,
        );
        canvas.drawLine(
          Offset(0, size.height / 2),
          Offset(size.width, size.height / 2),
          line,
        );
      case GuideType.safeArea:
        final inset = size.shortestSide * 0.05;
        canvas.drawRect(
          Rect.fromLTRB(inset, inset, size.width - inset, size.height - inset),
          line,
        );
      case GuideType.crosshair:
        final cx = size.width / 2;
        final cy = size.height / 2;
        final gap = size.shortestSide * 0.04;
        final arm = size.shortestSide * 0.10;
        canvas.drawLine(Offset(cx - gap - arm, cy), Offset(cx - gap, cy), line);
        canvas.drawLine(Offset(cx + gap, cy), Offset(cx + gap + arm, cy), line);
        canvas.drawLine(Offset(cx, cy - gap - arm), Offset(cx, cy - gap), line);
        canvas.drawLine(Offset(cx, cy + gap), Offset(cx, cy + gap + arm), line);
    }
  }

  @override
  bool shouldRepaint(covariant GuidesPainter oldDelegate) =>
      oldDelegate.type != type;
}

class LevelPainter extends CustomPainter {
  LevelPainter(this.rollDegrees, {this.available = true});

  final double rollDegrees;
  final bool available;

  @override
  void paint(Canvas canvas, Size size) {
    if (!available) return;
    final cx = size.width / 2;
    final cy = size.height / 2;
    final level = rollDegrees.abs() < 0.4;
    final color = level
        ? UiTokens.success
        : Colors.white.withValues(alpha: 0.68);

    final shadow = Paint()
      ..color = Colors.black.withValues(alpha: 0.55)
      ..strokeWidth = 4
      ..strokeCap = StrokeCap.round;
    final reference = Paint()
      ..color = Colors.white.withValues(alpha: 0.34)
      ..strokeWidth = 1;
    final referenceStart = Offset(cx - size.width * 0.18, cy);
    final referenceEnd = Offset(cx - size.width * 0.06, cy);
    final referenceStartRight = Offset(cx + size.width * 0.06, cy);
    final referenceEndRight = Offset(cx + size.width * 0.18, cy);
    canvas.drawLine(referenceStart, referenceEnd, shadow);
    canvas.drawLine(referenceStartRight, referenceEndRight, shadow);
    canvas.drawLine(referenceStart, referenceEnd, reference);
    canvas.drawLine(referenceStartRight, referenceEndRight, reference);

    final line = Paint()
      ..color = color
      ..strokeWidth = level ? 2 : 1.7
      ..strokeCap = StrokeCap.round;

    canvas.save();
    canvas.translate(cx, cy);
    canvas.rotate(rollDegrees * math.pi / 180);
    final half = size.width * 0.30;
    final gap = size.width * 0.05;
    canvas.drawLine(Offset(-half, 0), Offset(-gap, 0), shadow);
    canvas.drawLine(Offset(gap, 0), Offset(half, 0), shadow);
    canvas.drawLine(Offset(-half, -4), Offset(-half, 4), shadow);
    canvas.drawLine(Offset(half, -4), Offset(half, 4), shadow);
    canvas.drawLine(Offset(-half, 0), Offset(-gap, 0), line);
    canvas.drawLine(Offset(gap, 0), Offset(half, 0), line);
    canvas.drawLine(Offset(-half, -4), Offset(-half, 4), line);
    canvas.drawLine(Offset(half, -4), Offset(half, 4), line);
    canvas.restore();
  }

  @override
  bool shouldRepaint(covariant LevelPainter oldDelegate) =>
      oldDelegate.rollDegrees != rollDegrees ||
      oldDelegate.available != available;
}
