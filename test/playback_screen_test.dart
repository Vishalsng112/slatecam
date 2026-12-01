import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/pigeon/slatecam.g.dart';
import 'package:slatecam/src/ui/playback_screen.dart';

class _FakeHost extends SlateCamHostApi {
  _FakeHost(this.clips);

  final List<MediaClip> clips;
  final List<String> deleted = [];
  String? renamedId;
  String? renamedName;

  @override
  dynamic noSuchMethod(Invocation invocation) => null;

  @override
  Future<List<MediaClip>> listMediaClips() async => List.of(clips);

  @override
  Future<MediaStorageInfo> mediaStorageInfo() async =>
      MediaStorageInfo(freeBytes: 1000000000, totalBytes: 2000000000);

  @override
  Future<bool> deleteMediaClip(String id) async {
    deleted.add(id);
    clips.removeWhere((clip) => clip.id == id);
    return true;
  }

  @override
  Future<String?> renameMediaClip(String id, String name) async {
    renamedId = id;
    renamedName = name.endsWith('.mp4') ? name : '$name.mp4';
    return renamedName;
  }

  @override
  Future<double> mediaClipFrameRate(String id) async => 30;
}

MediaClip _clip(String id) => MediaClip(
  id: id,
  volume: 'external_primary',
  name: '$id.mp4',
  uri: 'content://media/$id',
  durationMs: 2000,
  sizeBytes: 1000000,
  width: 1920,
  height: 1080,
  dateAddedMs: 1000000000000,
);

Future<void> _pump(WidgetTester tester, _FakeHost host) async {
  await tester.pumpWidget(MaterialApp(home: PlaybackScreen(host: host)));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('long press selects a clip and shows the selection count', (
    tester,
  ) async {
    final host = _FakeHost([_clip('a'), _clip('b')]);
    await _pump(tester, host);

    await tester.longPress(find.text('a.mp4'));
    await tester.pumpAndSettle();

    expect(find.text('1 selected'), findsOneWidget);
    expect(find.byTooltip('Delete selected'), findsOneWidget);
  });

  testWidgets('select all and delete removes every selected clip', (
    tester,
  ) async {
    final host = _FakeHost([_clip('a'), _clip('b')]);
    await _pump(tester, host);

    await tester.tap(find.byTooltip('Select clips'));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Select all'));
    await tester.pumpAndSettle();

    expect(find.text('2 selected'), findsOneWidget);

    await tester.tap(find.byTooltip('Delete selected'));
    await tester.pumpAndSettle();
    expect(find.text('Delete 2 clips?'), findsOneWidget);

    await tester.tap(find.widgetWithText(FilledButton, 'Delete'));
    await tester.pumpAndSettle();

    expect(host.deleted, ['a', 'b']);
    expect(find.text('No clips yet'), findsOneWidget);
  });

  testWidgets('rename sends the sanitized name through the host', (
    tester,
  ) async {
    final host = _FakeHost([_clip('a')]);
    await _pump(tester, host);

    await tester.tap(find.text('a.mp4'));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Rename'));
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField), 'New take');
    await tester.tap(find.widgetWithText(FilledButton, 'Rename'));
    await tester.pumpAndSettle();

    expect(host.renamedId, 'a');
    expect(host.renamedName, 'New take.mp4');
  });

  testWidgets('cancel exits selection without deleting', (tester) async {
    final host = _FakeHost([_clip('a')]);
    await _pump(tester, host);

    await tester.longPress(find.text('a.mp4'));
    await tester.pumpAndSettle();
    await tester.tap(find.byIcon(Icons.close));
    await tester.pumpAndSettle();

    expect(find.text('1 clip'), findsOneWidget);
    expect(host.deleted, isEmpty);
  });
}
