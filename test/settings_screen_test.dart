import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:slatecam/src/pigeon/slatecam.g.dart';
import 'package:slatecam/src/ui/settings_screen.dart';

import 'support/camera_state_fixture.dart';

class _FakeHost extends SlateCamHostApi {
  String? destination;

  @override
  dynamic noSuchMethod(Invocation invocation) => null;

  @override
  Future<String> appVersion() async => '1.2.0 (12000)';

  @override
  Future<void> setStorageDestination(String id) async {
    destination = id;
  }
}

void main() {
  testWidgets('settings shows storage, diagnostics, about and help', (
    tester,
  ) async {
    final state = cameraStateFixture();
    final host = _FakeHost();
    await tester.binding.setSurfaceSize(const Size(800, 1800));
    addTearDown(() => tester.binding.setSurfaceSize(null));
    await tester.pumpWidget(
      MaterialApp(
        home: SettingsScreen(
          host: host,
          stateListenable: ValueNotifier<CameraState?>(state),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('SETTINGS'), findsOneWidget);
    expect(find.text('STORAGE'), findsOneWidget);
    expect(find.text('DIAGNOSTICS'), findsOneWidget);
    expect(find.text('ABOUT'), findsOneWidget);
    expect(find.text('HELP'), findsOneWidget);
    expect(find.text('PRIVACY'), findsOneWidget);
    expect(find.text('1.2.0 (12000)'), findsOneWidget);
    expect(find.textContaining('Swipe up'), findsOneWidget);
  });

  testWidgets('settings selects an external storage destination', (
    tester,
  ) async {
    final state = cameraStateFixture();
    state.storageDestinations = [
      StorageDestination(
        id: 'external_primary',
        label: 'Internal',
        freeBytes: 200000000000,
        totalBytes: 512000000000,
        removable: false,
      ),
      StorageDestination(
        id: 'usb-1',
        label: 'USB drive',
        freeBytes: 64000000000,
        totalBytes: 128000000000,
        removable: true,
      ),
    ];
    final host = _FakeHost();
    await tester.pumpWidget(
      MaterialApp(
        home: SettingsScreen(
          host: host,
          stateListenable: ValueNotifier<CameraState?>(state),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('USB drive'));
    await tester.pump();
    expect(host.destination, 'usb-1');
  });
}
