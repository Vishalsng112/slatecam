import 'package:flutter/widgets.dart';

/// Stable widget keys for automation.
///
/// Every interactive surface in the camera UI is reachable by a key with a
/// dotted, lowercase identifier. Tests and AI agents should prefer these over
/// text or position lookups: the chrome can be restyled without renaming a
/// key, while the workflow stays deterministic.
abstract final class UiKeys {
  const UiKeys._();

  // Capture chrome.
  static const capture = Key('capture');
  static const launch = Key('capture.launch');
  static const launchOpen = Key('capture.launch.open');
  static const preview = Key('capture.preview');
  static const topBar = Key('capture.top');
  static const bottomBar = Key('capture.bottom');
  static const formatPill = Key('capture.format');
  static const readouts = Key('capture.readouts');
  static const recBadge = Key('capture.rec');
  static const controls = Key('capture.controls');
  static const record = Key('capture.record');
  static const gallery = Key('capture.gallery');
  static const flip = Key('capture.flip');
  static const rotate = Key('capture.rotate');
  static const viewfinderQuality = Key('capture.vf-quality');
  static const analysis = Key('capture.analysis');
  static const monitors = Key('capture.monitors');
  static const zoom = Key('capture.zoom');
  static const shootMode = Key('capture.shoot');
  static const lenses = Key('capture.lenses');
  static const shootSingle = Key('capture.shoot.single');
  static const shootSet = Key('capture.shoot.set');

  static Key lens(String id) => ValueKey('capture.lens.$id');
  static Key recordingMode(String id) => ValueKey('capture.mode.$id');
  static Key readout(String id) => ValueKey('capture.readout.$id');

  // Control sheet.
  static const sheet = Key('deck');
  static const sheetHandle = Key('deck.handle');
  static const close = Key('deck.close');
  static const sheetRecord = Key('deck.record');
  static const sheetScroll = Key('deck.scroll');
  static Key card(String id) => ValueKey('deck.card.$id');
  static Key chip(String group, String value) =>
      ValueKey('deck.chip.$group.$value');
  static Key lensCircle(String id) => ValueKey('deck.lens.$id');
  static const modePrevious = Key('deck.mode.previous');
  static const modeNext = Key('deck.mode.next');
}
