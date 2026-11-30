import 'package:flutter/material.dart';

/// Shared visual tokens for the camera chrome.
///
/// The language is the mcpro24fps "field monitor" language: true black canvas,
/// flat square controls, light chrome on black, and a single warm amber accent.
/// The settings panel is the only large colour surface (deep amber with white
/// rows), so opening it is unmistakable. See `mcpro_ui.md` at the repository
/// root for the on-device study behind these values.
class UiTokens {
  const UiTokens._();

  static const background = Color(0xFF000000);
  static const surface = Color(0xFF141414);
  static const surfaceRaised = Color(0xFF1C1C1C);
  static const surfaceGlass = Color(0x99141414);
  static const border = Color(0x3DFFFFFF);

  /// Chrome fills. Values sit on light pills; tools sit on dark disks.
  static const chrome = Color(0xFFC8C8C8);
  static const chromeDark = Color(0xB34A4A4A);
  static const onChrome = Color(0xFF111111);

  /// Settings panel.
  static const panel = Color(0xFFA35D0F);
  static const panelDeep = Color(0xFF9E5906);
  static const panelActive = Color(0xFFC76F07);
  static const panelRow = Color(0xFFA35D0F);
  static const panelRowAlt = Color(0xFF9A5304);
  static const onPanel = Color(0xFFFFFFFF);

  /// Back-compat aliases used by existing surfaces.
  static const glassTint = Color(0xE6141414);
  static const glassStrong = Color(0xF2141414);
  static const glassBorder = Color(0x3DFFFFFF);
  static const glassHighlight = Color(0x0DFFFFFF);
  static const scrim = Color(0xB3000000);

  static const accent = Color(0xFFE08B24);
  static const accentDark = Color(0xFFF2A33C);
  static const onAccent = Color(0xFF1A1105);
  static const selectedFill = Color(0xFFC77A00);
  static const text = Color(0xFFEDEDED);
  static const muted = Color(0xFF9C9C9C);
  static const danger = Color(0xFFE5484D);
  static const success = Color(0xFF55B87A);
  static const info = Color(0xFFE08B24);
  static const autoTeal = Color(0xFF3F7F6A);

  /// Section tones stay inside the warm family; no rainbow of card accents.
  static const cardRecording = Color(0xFFE08B24);
  static const cardShoot = Color(0xFFC9A227);
  static const cardExposure = Color(0xFFE08B24);
  static const cardAudio = Color(0xFF7FA88A);
  static const cardPicture = Color(0xFFC9A227);
  static const cardFocus = Color(0xFFE08B24);
  static const cardMonitor = Color(0xFFD9B25F);
  static const cardProcessing = Color(0xFFC98A4B);
  static const cardDevice = Color(0xFF9C9C9C);
  static const cardClip = Color(0xFFC9A227);

  static const radius = 2.0;
  static const controlRadius = 2.0;
  static const barRadius = 2.0;

  /// Tabular figures keep live ISO/shutter/zoom readouts from jittering.
  static const tabular = [FontFeature.tabularFigures()];

  /// Flat chrome needs far less shadow than translucent glass did.
  static const textShadow = [
    Shadow(color: Color(0x99000000), blurRadius: 3, offset: Offset(0, 1)),
  ];

  static ThemeData theme() {
    final scheme =
        ColorScheme.fromSeed(
          seedColor: accent,
          brightness: Brightness.dark,
        ).copyWith(
          surface: surface,
          surfaceContainer: surfaceRaised,
          error: danger,
          primary: accent,
          onPrimary: onAccent,
          secondary: accentDark,
          onSurface: text,
          onSurfaceVariant: muted,
          outline: border,
          outlineVariant: glassBorder,
        );

    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      scaffoldBackgroundColor: background,
      canvasColor: Colors.transparent,
      colorScheme: scheme,
      splashFactory: InkRipple.splashFactory,
      iconTheme: const IconThemeData(color: text, size: 20),
      dividerTheme: const DividerThemeData(color: border, thickness: 1),
      sliderTheme: SliderThemeData(
        activeTrackColor: accent,
        inactiveTrackColor: Colors.white.withValues(alpha: 0.16),
        thumbColor: chrome,
        overlayColor: accent.withValues(alpha: 0.12),
        trackHeight: 2,
        thumbShape: const RoundSliderThumbShape(enabledThumbRadius: 6),
        overlayShape: const RoundSliderOverlayShape(overlayRadius: 16),
      ),
      chipTheme: ChipThemeData(
        backgroundColor: chromeDark,
        selectedColor: selectedFill,
        disabledColor: surfaceRaised,
        side: BorderSide(color: Colors.white.withValues(alpha: 0.18)),
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.all(Radius.circular(2)),
        ),
        showCheckmark: false,
        labelStyle: const TextStyle(
          color: text,
          fontSize: 11,
          fontWeight: FontWeight.w600,
        ),
        secondaryLabelStyle: const TextStyle(
          color: Colors.white,
          fontSize: 11,
          fontWeight: FontWeight.w700,
        ),
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      ),
      switchTheme: SwitchThemeData(
        thumbColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) return onChrome;
          return muted;
        }),
        trackColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) return accent;
          return surfaceRaised;
        }),
        trackOutlineColor: const WidgetStatePropertyAll(glassBorder),
      ),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: panelDeep,
        contentTextStyle: const TextStyle(color: onPanel),
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(radius),
          side: BorderSide(color: Colors.white.withValues(alpha: 0.2)),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: Colors.transparent,
        modalBackgroundColor: Colors.transparent,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: panelDeep,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(radius),
          side: BorderSide(color: Colors.white.withValues(alpha: 0.2)),
        ),
      ),
      tooltipTheme: TooltipThemeData(
        decoration: BoxDecoration(
          color: surfaceRaised,
          borderRadius: BorderRadius.circular(2),
          border: Border.all(color: glassBorder),
        ),
        textStyle: const TextStyle(color: text, fontSize: 11),
      ),
      textTheme: const TextTheme(
        headlineMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w700,
          letterSpacing: 4,
        ),
        titleMedium: TextStyle(color: text, fontWeight: FontWeight.w600),
        bodyMedium: TextStyle(color: text, fontWeight: FontWeight.w500),
        bodySmall: TextStyle(color: muted, fontWeight: FontWeight.w500),
        labelLarge: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.3,
        ),
        labelMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.4,
        ),
        labelSmall: TextStyle(
          color: muted,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.6,
        ),
      ),
    );
  }
}
