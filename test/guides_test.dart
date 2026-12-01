import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/ui/painters.dart';

Future<int> _paint(CustomPainter painter) async {
  final recorder = ui.PictureRecorder();
  final canvas = Canvas(recorder);
  painter.paint(canvas, const Size(120, 80));
  final image = await recorder.endRecording().toImage(120, 80);
  final data = await image.toByteData();
  final bytes = data!.buffer.asUint8List();
  var painted = 0;
  for (var index = 3; index < bytes.length; index += 4) {
    if (bytes[index] > 0) painted++;
  }
  return painted;
}

Future<int> _paintedPixels(GuideType type) => _paint(GuidesPainter(type));

Future<int> _greenPixels(CustomPainter painter) async {
  final recorder = ui.PictureRecorder();
  final canvas = Canvas(recorder);
  painter.paint(canvas, const Size(120, 80));
  final image = await recorder.endRecording().toImage(120, 80);
  final data = await image.toByteData();
  final bytes = data!.buffer.asUint8List();
  var green = 0;
  for (var index = 0; index + 3 < bytes.length; index += 4) {
    final r = bytes[index];
    final g = bytes[index + 1];
    final b = bytes[index + 2];
    if (g > 140 && r < 120 && b < 160) green++;
  }
  return green;
}

void main() {
  test('every guide type paints something', () async {
    for (final type in GuideType.values) {
      expect(
        await _paintedPixels(type),
        greaterThan(0),
        reason: '${type.label} guide drew no pixels',
      );
    }
  });

  test('level painter draws level and rolled horizons', () async {
    expect(await _paint(LevelPainter(0)), greaterThan(0));
    expect(await _paint(LevelPainter(12)), greaterThan(0));
    expect(LevelPainter(0).shouldRepaint(LevelPainter(12)), isTrue);
    expect(LevelPainter(0).shouldRepaint(LevelPainter(0)), isFalse);
  });

  test('level turns green only at level', () async {
    expect(await _greenPixels(LevelPainter(0)), greaterThan(0));
    expect(await _greenPixels(LevelPainter(12)), 0);
  });

  test('guides repaint only when the type changes', () {
    final thirds = GuidesPainter(GuideType.thirds);
    expect(thirds.shouldRepaint(GuidesPainter(GuideType.thirds)), isFalse);
    expect(thirds.shouldRepaint(GuidesPainter(GuideType.safeArea)), isTrue);
  });
}
