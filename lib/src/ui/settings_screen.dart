import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'ui_tokens.dart';
import 'widgets.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({
    super.key,
    required this.host,
    required this.stateListenable,
  });

  final SlateCamHostApi host;
  final ValueListenable<CameraState?> stateListenable;

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  late final Future<String> _version = widget.host.appVersion();

  Future<void> _scan() async {
    await widget.host.runDeviceReport();
    _snack('Device scan started.');
  }

  Future<void> _export() async {
    final shared = await widget.host.shareDeviceReport();
    if (!shared) _snack('No report is available to export.', danger: true);
  }

  Future<void> _reloadDatabase() async {
    await widget.host.reloadDeviceDatabase();
    _snack('Device database reloaded.');
  }

  void _snack(String message, {bool danger = false}) {
    if (!mounted) return;
    ScaffoldMessenger.maybeOf(context)?.showSnackBar(
      SnackBar(
        content: Text(
          message,
          style: TextStyle(color: danger ? UiTokens.danger : UiTokens.success),
        ),
        backgroundColor: UiTokens.surfaceRaised,
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: UiTokens.background,
      body: SafeArea(
        child: Column(
          children: [
            _header(context),
            Expanded(
              child: ValueListenableBuilder<CameraState?>(
                valueListenable: widget.stateListenable,
                builder: (context, state, _) {
                  if (state == null) {
                    return const Center(
                      child: CircularProgressIndicator(strokeWidth: 2),
                    );
                  }
                  return ListView(
                    padding: const EdgeInsets.fromLTRB(12, 4, 12, 16),
                    children: [
                      _storageCard(context, state),
                      const SizedBox(height: 8),
                      _diagnosticsCard(context, state),
                      const SizedBox(height: 8),
                      _aboutCard(context, state),
                      const SizedBox(height: 8),
                      _helpCard(context),
                      const SizedBox(height: 8),
                      _privacyCard(context),
                    ],
                  );
                },
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _header(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(8, 6, 8, 6),
      child: Row(
        children: [
          IconButton(
            tooltip: 'Back',
            onPressed: () => Navigator.of(context).pop(),
            icon: const Icon(Icons.arrow_back, size: 20),
          ),
          const SizedBox(width: 4),
          const Text(
            'SETTINGS',
            style: TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.4,
            ),
          ),
          const Spacer(),
          Text(
            'SlateCam',
            style: TextStyle(color: UiTokens.muted, fontSize: 11),
          ),
        ],
      ),
    );
  }

  Widget _storageCard(BuildContext context, CameraState state) {
    final selected = state.storageDestinations.where(
      (destination) => destination.id == state.storageDestination,
    );
    return DeckCard(
      title: 'Storage',
      tint: UiTokens.cardRecording,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'RECORDING DESTINATION',
            style: Theme.of(context).textTheme.labelSmall,
          ),
          const SizedBox(height: 4),
          Wrap(
            spacing: 4,
            runSpacing: 4,
            children: [
              for (final destination in state.storageDestinations)
                modeChip(
                  label: destination.label,
                  tooltip:
                      '${destination.label} · '
                      '${_formatBytes(destination.freeBytes)} free',
                  selected: destination.id == state.storageDestination,
                  onTap: () =>
                      widget.host.setStorageDestination(destination.id),
                ),
            ],
          ),
          if (selected.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text(
                '${_formatBytes(selected.first.freeBytes)} free · '
                '${selected.first.removable ? 'removable' : 'built-in'}',
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: UiTokens.muted),
              ),
            ),
          const SizedBox(height: 6),
          Text(
            'The library lists Movies/SlateCam from every mounted volume. '
            'Changing the destination does not move existing clips.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: UiTokens.muted),
          ),
        ],
      ),
    );
  }

  Widget _diagnosticsCard(BuildContext context, CameraState state) {
    return DeckCard(
      title: 'Diagnostics',
      tint: UiTokens.cardDevice,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _line('Device', state.deviceKey),
          _line('Camera', state.cameraId),
          _line('Database', 'v${state.deviceDatabaseVersion}'),
          _line(
            'Report',
            state.deviceReportReady
                ? 'ready · ${_formatDate(state.deviceReportAtMs)}'
                : 'not scanned',
          ),
          if (state.deviceQuirks.isNotEmpty)
            _line('Quirks', state.deviceQuirks.join(', ')),
          const SizedBox(height: 6),
          Wrap(
            spacing: 4,
            runSpacing: 4,
            children: [
              ActionChip(
                avatar: const Icon(Icons.search, size: 14),
                label: const Text(
                  'Scan device',
                  style: TextStyle(fontSize: 10),
                ),
                onPressed: state.deviceReportRunning ? null : _scan,
              ),
              ActionChip(
                avatar: const Icon(Icons.ios_share, size: 14),
                label: const Text(
                  'Export report',
                  style: TextStyle(fontSize: 10),
                ),
                onPressed: state.deviceReportReady ? _export : null,
              ),
              ActionChip(
                avatar: const Icon(Icons.refresh, size: 14),
                label: const Text(
                  'Reload database',
                  style: TextStyle(fontSize: 10),
                ),
                onPressed: _reloadDatabase,
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _aboutCard(BuildContext context, CameraState state) {
    return DeckCard(
      title: 'About',
      tint: UiTokens.cardShoot,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          FutureBuilder<String>(
            future: _version,
            builder: (context, snapshot) =>
                _line('Version', snapshot.data ?? 'reading…'),
          ),
          _line('Device database', 'v${state.deviceDatabaseVersion}'),
          _line('Mode', 'Local capture only'),
          const SizedBox(height: 4),
          Text(
            'SlateCam is a field monitor and recorder. Clips stay in '
            'Movies/SlateCam; the app never uploads them.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: UiTokens.muted),
          ),
        ],
      ),
    );
  }

  Widget _helpCard(BuildContext context) {
    return DeckCard(
      title: 'Help',
      tint: UiTokens.cardMonitor,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('GESTURES', style: Theme.of(context).textTheme.labelSmall),
          _line('Tap image', 'Focus at that point (CAF/AF) or ignore in MF'),
          _line('Pinch image', 'Zoom the active lens'),
          _line('Swipe up', 'Open the Controls deck'),
          _line('Swipe down', 'Close the Controls deck'),
          const SizedBox(height: 8),
          Text('RECORDING', style: Theme.of(context).textTheme.labelSmall),
          _line('Exposure column', 'Mode, ISO, shutter, WB, focus, locks'),
          _line('Top tools', 'Torch, guides, monitors, Vlog, rotate, settings'),
          _line('Record ring', 'Start/stop; pause beside it freezes the take'),
          _line('Clips', 'Review, rename, frame-step, share or delete'),
          const SizedBox(height: 4),
          Text(
            'The preview is the product. Zebra, false colour, guides, peaking '
            'and monitors never reach the recorded file.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: UiTokens.muted),
          ),
        ],
      ),
    );
  }

  Widget _privacyCard(BuildContext context) {
    return DeckCard(
      title: 'Privacy',
      tint: UiTokens.cardPicture,
      child: Text(
        'Clips and probe reports stay on this device. Nothing is uploaded. '
        'Analytics on the project site count downloads only; the app has no '
        'network client for footage or reports.',
        style: Theme.of(context).textTheme.bodySmall
            ?.copyWith(color: UiTokens.muted),
      ),
    );
  }

  Widget _line(String label, String value) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 108,
            child: Text(
              label,
              style: const TextStyle(color: UiTokens.muted, fontSize: 10),
            ),
          ),
          Expanded(
            child: Text(
              value,
              style: const TextStyle(fontSize: 11),
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ],
      ),
    );
  }

  String _formatDate(int? milliseconds) {
    if (milliseconds == null || milliseconds <= 0) return 'unknown';
    final date = DateTime.fromMillisecondsSinceEpoch(milliseconds);
    String two(int value) => value.toString().padLeft(2, '0');
    return '${date.year}-${two(date.month)}-${two(date.day)}';
  }

  String _formatBytes(int bytes) {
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
}
