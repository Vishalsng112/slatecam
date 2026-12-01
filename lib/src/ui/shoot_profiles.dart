import 'package:flutter/material.dart';

import '../pigeon/slatecam.g.dart';
import 'ui_tokens.dart';
import 'widgets.dart';

/// Active shoot profile, falling back to the implicit Default profile.
ShootProfile activeShootProfile(CameraState state) =>
    state.shootProfiles.firstWhere(
      (profile) => profile.id == state.activeShootProfile,
      orElse: () => ShootProfile(id: '', name: 'Default', lensCount: 0),
    );

/// Single/Vlog selector shared by the deck card and the viewfinder card.
class ShootModeChips extends StatelessWidget {
  const ShootModeChips({
    super.key,
    required this.mode,
    required this.onChanged,
  });

  final String mode;
  final ValueChanged<String> onChanged;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        modeChip(
          label: 'Single',
          tooltip: 'Record with the active lens only',
          selected: mode == 'single',
          onTap: () => onChanged('single'),
        ),
        const SizedBox(width: 4),
        modeChip(
          label: 'Vlog',
          tooltip: 'A Vlog set of at least two lenses shares one recording mode',
          selected: mode == 'set',
          onTap: () => onChanged('set'),
        ),
      ],
    );
  }
}

/// Focal-length circles for a Vlog lens set.
///
/// In Single mode a circle switches the active lens; in Vlog mode it toggles
/// membership. The caller owns the native action.
class ShootLensRow extends StatelessWidget {
  const ShootLensRow({
    super.key,
    required this.lenses,
    required this.single,
    required this.activeCameraId,
    required this.activePhysicalCameraId,
    required this.editable,
    required this.onTap,
    this.compact = false,
  });

  final List<LensSetLens> lenses;
  final bool single;
  final String activeCameraId;
  final String? activePhysicalCameraId;
  final bool editable;
  final ValueChanged<LensSetLens> onTap;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final focalCounts = <String, int>{};
    for (final lens in lenses) {
      final focal = lensFocalLabel(lens);
      focalCounts[focal] = (focalCounts[focal] ?? 0) + 1;
    }
    return Wrap(
      spacing: compact ? 4 : 8,
      runSpacing: compact ? 4 : 8,
      children: [
        for (final lens in lenses)
          _ShootLensCircle(
            lens: lens,
            single: single,
            activeCameraId: activeCameraId,
            activePhysicalCameraId: activePhysicalCameraId,
            editable: editable,
            withFacing: (focalCounts[lensFocalLabel(lens)] ?? 0) > 1,
            compact: compact,
            onTap: () => onTap(lens),
          ),
      ],
    );
  }
}

class _ShootLensCircle extends StatelessWidget {
  const _ShootLensCircle({
    required this.lens,
    required this.single,
    required this.activeCameraId,
    required this.activePhysicalCameraId,
    required this.editable,
    required this.withFacing,
    required this.compact,
    required this.onTap,
  });

  final LensSetLens lens;
  final bool single;
  final String activeCameraId;
  final String? activePhysicalCameraId;
  final bool editable;
  final bool withFacing;
  final bool compact;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final focal = lensFocalLabel(lens);
    final facing = switch (lens.facing) {
      'front' => 'F',
      'back' => 'B',
      _ => 'C',
    };
    final label = withFacing ? '$facing$focal' : focal;
    final highlighted = single
        ? lens.id == activeCameraId || lens.id == activePhysicalCameraId
        : lens.selected;
    return ShootLensCircle(
      label: label,
      tooltip: lens.label,
      semanticLabel: single
          ? 'switch to lens ${lens.label}'
          : 'shoot lens ${lens.label}',
      selected: highlighted,
      enabled: editable,
      onTap: onTap,
      size: compact ? 40 : 50,
      circleSize: compact ? 34 : 42,
    );
  }
}

/// Saved shoot profiles, with the active one selected.
class ShootProfileChips extends StatelessWidget {
  const ShootProfileChips({
    super.key,
    required this.profiles,
    required this.activeId,
    required this.editable,
    required this.onApply,
    this.compact = false,
  });

  final List<ShootProfile> profiles;
  final String activeId;
  final bool editable;
  final ValueChanged<String> onApply;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: 6,
      runSpacing: 6,
      children: [
        for (final profile in profiles)
          ChoiceChip(
            visualDensity: VisualDensity.compact,
            materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
            label: Text(
              '${profile.name} · ${profile.lensCount}',
              style: TextStyle(fontSize: compact ? 9 : 10),
            ),
            selected: profile.id == activeId,
            onSelected: editable ? (_) => onApply(profile.id) : null,
            selectedColor: UiTokens.accent.withValues(alpha: 0.25),
          ),
      ],
    );
  }
}

/// Mode, lens-set and profile controls shared by the deck and the card.
///
/// Save/rename/delete stay in the Controls deck; this panel only chooses the
/// mode, lens membership and active profile.
class ShootProfilesPanel extends StatelessWidget {
  const ShootProfilesPanel({
    super.key,
    required this.state,
    required this.host,
    this.compact = false,
  });

  final CameraState state;
  final SlateCamHostApi host;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final lenses = state.lensSetLenses;
    final single = state.lensSetMode != 'set';
    final editable = !state.isRecording;
    final selectedCount = lenses.where((lens) => lens.selected).length;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        ShootModeChips(
          mode: state.lensSetMode,
          onChanged: host.setLensSetMode,
        ),
        const SizedBox(height: 6),
        if (lenses.isEmpty)
          Text(
            'Run a device report to discover lenses.',
            style: Theme.of(context).textTheme.bodySmall,
          )
        else
          ShootLensRow(
            lenses: lenses,
            single: single,
            activeCameraId: state.cameraId,
            activePhysicalCameraId: state.activePhysicalCameraId,
            editable: editable,
            compact: compact,
            onTap: (lens) {
              if (single) {
                host.selectLens(lens.id);
              } else {
                host.setLensInSet(lens.id, !lens.selected);
              }
            },
          ),
        const SizedBox(height: 4),
        Text(
          state.isRecording
              ? 'Stop recording to edit the Vlog set or profiles.'
              : single
              ? 'Single: tap a lens to switch the active camera.'
              : 'Vlog: tap a lens to include or exclude it. One recording '
                    'mode is shared by the selected lenses.',
          style: Theme.of(
            context,
          ).textTheme.bodySmall?.copyWith(fontSize: compact ? 9 : 10),
        ),
        if (!single && selectedCount < 2) ...[
          const SizedBox(height: 3),
          const Text(
            'Vlog needs at least two lenses.',
            style: TextStyle(
              color: UiTokens.danger,
              fontSize: 9,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
        if (state.shootProfiles.isNotEmpty) ...[
          const SizedBox(height: 8),
          ShootProfileChips(
            profiles: state.shootProfiles,
            activeId: state.activeShootProfile,
            editable: editable,
            compact: compact,
            onApply: host.applyShootProfile,
          ),
        ],
      ],
    );
  }
}
