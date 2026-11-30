import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'ui_keys.dart';
import 'ui_tokens.dart';
import 'widgets.dart';

/// Full-screen shoot-mode chooser.
///
/// Two modes only: **Single** (one active lens) and **Vlog** (the multi-lens set
/// formerly called "Lens set"). Vlog keeps a set of lenses ready for a
/// continuous take; the circles below include or exclude them. The screen reads
/// live [CameraState] from the caller's notifier, so counts and selections
/// update without closing it.
class ShootModeScreen extends StatelessWidget {
  const ShootModeScreen({
    super.key,
    required this.state,
    required this.host,
    required this.onClose,
  });

  final CameraState state;
  final SlateCamHostApi host;
  final VoidCallback onClose;

  @override
  Widget build(BuildContext context) {
    final vlog = state.lensSetMode == 'set';
    final editable = !state.isRecording;
    final lenses = state.lensSetLenses;
    final selectedCount = lenses.where((lens) => lens.selected).length;
    final wide = MediaQuery.sizeOf(context).width >= 700;
    return Material(
      key: UiKeys.shootMode,
      color: UiTokens.background,
      child: SafeArea(
        child: Column(
          children: [
            _header(context),
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
                child: Center(
                  child: ConstrainedBox(
                    constraints: const BoxConstraints(maxWidth: 760),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        _modeCards(context, vlog, wide),
                        const SizedBox(height: 18),
                        _sectionTitle('LENSES'),
                        const SizedBox(height: 4),
                        Text(
                          state.isRecording
                              ? 'Stop recording to change lenses or mode.'
                              : vlog
                              ? 'Tap to include or exclude. Amber circles are in '
                                    'the Vlog set.'
                              : 'Tap a lens to make it the active camera.',
                          style: const TextStyle(
                            fontSize: 11,
                            color: UiTokens.muted,
                            height: 1.35,
                          ),
                        ),
                        const SizedBox(height: 10),
                        if (lenses.isEmpty)
                          const Text(
                            'Run a device report to discover lenses.',
                            style: TextStyle(color: UiTokens.muted, fontSize: 12),
                          )
                        else
                          _lensWrap(lenses, vlog, editable),
                        if (vlog && selectedCount < 2 && lenses.isNotEmpty) ...[
                          const SizedBox(height: 10),
                          Container(
                            padding: const EdgeInsets.all(9),
                            decoration: BoxDecoration(
                              border: Border.all(color: UiTokens.accent),
                            ),
                            child: const Text(
                              'Vlog needs at least two lenses in the set.',
                              style: TextStyle(
                                color: UiTokens.accent,
                                fontSize: 11,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ),
                        ],
                        if (state.shootProfiles.isNotEmpty) ...[
                          const SizedBox(height: 20),
                          _sectionTitle('SHOOT PROFILES'),
                          const SizedBox(height: 8),
                          Wrap(
                            spacing: 6,
                            runSpacing: 6,
                            children: [
                              for (final profile in state.shootProfiles)
                                ChoiceChip(
                                  label: Text(
                                    '${profile.name} · ${profile.lensCount}',
                                    style: const TextStyle(fontSize: 11),
                                  ),
                                  selected:
                                      profile.id == state.activeShootProfile,
                                  onSelected: editable
                                      ? (_) => host.applyShootProfile(profile.id)
                                      : null,
                                ),
                            ],
                          ),
                        ],
                      ],
                    ),
                  ),
                ),
              ),
            ),
            _footer(context),
          ],
        ),
      ),
    );
  }

  Widget _header(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
      child: Row(
        children: [
          Container(width: 3, height: 16, color: UiTokens.accent),
          const SizedBox(width: 8),
          const Text(
            'SHOOT MODE',
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.6,
              color: UiTokens.text,
            ),
          ),
          const Spacer(),
          IconButton(
            key: UiKeys.close,
            tooltip: 'Close shoot mode',
            onPressed: onClose,
            icon: const Icon(Icons.close, size: 20),
          ),
        ],
      ),
    );
  }

  Widget _modeCards(BuildContext context, bool vlog, bool wide) {
    final single = _modeCard(
      key: UiKeys.chip('shoot', 'single'),
      title: 'SINGLE',
      subtitle: 'One lens at a time. Tap any lens to switch.',
      icon: Icons.camera_alt_outlined,
      selected: !vlog,
      onTap: () => host.setLensSetMode('single'),
    );
    final vlogCard = _modeCard(
      key: UiKeys.chip('shoot', 'set'),
      title: 'VLOG',
      subtitle: 'Keep a lens set ready for a continuous multi-lens take.',
      icon: Icons.movie_filter_outlined,
      selected: vlog,
      onTap: () => host.setLensSetMode('set'),
    );
    if (!wide) {
      return Column(
        children: [single, const SizedBox(height: 10), vlogCard],
      );
    }
    return Row(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(child: single),
        const SizedBox(width: 10),
        Expanded(child: vlogCard),
      ],
    );
  }

  Widget _modeCard({
    required Key key,
    required String title,
    required String subtitle,
    required IconData icon,
    required bool selected,
    required VoidCallback onTap,
  }) {
    return Semantics(
      button: true,
      selected: selected,
      label: '$title shoot mode',
      child: Material(
        key: key,
        color: selected ? UiTokens.panelDeep : UiTokens.surface,
        child: InkWell(
          onTap: onTap,
          child: Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              border: Border.all(
                color: selected ? UiTokens.accent : UiTokens.border,
                width: selected ? 2 : 1,
              ),
            ),
            child: Row(
              children: [
                Icon(
                  icon,
                  size: 30,
                  color: selected ? UiTokens.accent : UiTokens.muted,
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        title,
                        style: TextStyle(
                          fontSize: 15,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 1.0,
                          color: selected
                              ? UiTokens.onPanel
                              : UiTokens.text,
                        ),
                      ),
                      const SizedBox(height: 3),
                      Text(
                        subtitle,
                        style: TextStyle(
                          fontSize: 11,
                          height: 1.3,
                          color: selected
                              ? UiTokens.onPanel.withValues(alpha: 0.85)
                              : UiTokens.muted,
                        ),
                      ),
                    ],
                  ),
                ),
                if (selected)
                  const Icon(
                    Icons.check_circle,
                    color: UiTokens.accent,
                    size: 20,
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _sectionTitle(String text) {
    return Text(
      text,
      style: const TextStyle(
        fontSize: 10,
        fontWeight: FontWeight.w800,
        letterSpacing: 1.4,
        color: UiTokens.accent,
      ),
    );
  }

  Widget _lensWrap(List<LensSetLens> lenses, bool vlog, bool editable) {
    final counts = <String, int>{};
    for (final lens in lenses) {
      final label = lensFocalLabel(lens);
      counts[label] = (counts[label] ?? 0) + 1;
    }
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: [
        for (final lens in lenses)
          Builder(
            builder: (context) {
              final focal = lensFocalLabel(lens);
              final label = counts[focal]! > 1
                  ? '${switch (lens.facing) {
                      'front' => 'F',
                      'back' => 'B',
                      _ => 'C',
                    }}$focal'
                  : focal;
              final selected = vlog
                  ? lens.selected
                  : lens.id == state.cameraId ||
                        lens.id == state.activePhysicalCameraId;
              return ShootLensCircle(
                key: UiKeys.lensCircle(lens.id),
                label: label,
                tooltip: vlog
                    ? '${lens.label} · ${lens.selected ? 'in' : 'out of'} Vlog'
                    : lens.label,
                semanticLabel: vlog
                    ? 'toggle ${lens.label} in the Vlog set'
                    : 'switch to ${lens.label}',
                selected: selected,
                enabled: editable,
                size: 56,
                circleSize: 48,
                onTap: editable
                    ? () => vlog
                          ? host.setLensInSet(lens.id, !lens.selected)
                          : host.selectLens(lens.id)
                    : null,
              );
            },
          ),
      ],
    );
  }

  Widget _footer(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 12),
      child: Row(
        children: [
          const Expanded(
            child: Text(
              'Mode changes apply to the next take.',
              style: TextStyle(fontSize: 10, color: UiTokens.muted),
            ),
          ),
          FilledButton(
            onPressed: onClose,
            style: FilledButton.styleFrom(
              backgroundColor: UiTokens.accent,
              foregroundColor: UiTokens.onAccent,
              shape: const RoundedRectangleBorder(),
            ),
            child: const Text('Done'),
          ),
        ],
      ),
    );
  }
}
