import 'package:flutter/material.dart';

/// Shared visual tokens for the camera chrome.
///
/// The palette follows Material 3 dark on a true-black camera background with
/// a single cool accent (Pixel Camera). Surfaces are deliberately translucent:
/// the viewfinder must stay visible behind every floating panel.
class UiTokens {
  const UiTokens._();

  static const background = Color(0xFF000000);
  static const surface = Color(0xFF0B0D10);
  static const surfaceRaised = Color(0xFF15181D);
  static const surfaceGlass = Color(0x80101418);
  static const border = Color(0x1FFFFFFF);

  /// Translucent panel tint (Apple-style material over the live preview).
  static const glassTint = Color(0x7A0C0E12);
  static const glassStrong = Color(0xC40C0E12);
  static const glassBorder = Color(0x2EFFFFFF);
  static const glassHighlight = Color(0x14FFFFFF);
  static const scrim = Color(0x99000000);

  static const accent = Color(0xFFD3E3FD);
  static const accentDark = Color(0xFFA8C7FA);
  static const onAccent = Color(0xFF062E6F);
  static const text = Color(0xFFF1F3F4);
  static const muted = Color(0xFFAEB3BC);
  static const danger = Color(0xFFFF5252);
  static const success = Color(0xFF6DD58C);
  static const info = Color(0xFFA8C7FA);

  /// Per-section accents. Used as a small stripe and title tint only; the card
  /// body stays neutral so the sheet reads as one Material surface.
  static const cardRecording = Color(0xFFD3E3FD);
  static const cardShoot = Color(0xFF9BD9B4);
  static const cardExposure = Color(0xFFA8C7FA);
  static const cardAudio = Color(0xFF7FD8CE);
  static const cardPicture = Color(0xFFD0BCFF);
  static const cardFocus = Color(0xFF8FD3E8);
  static const cardMonitor = Color(0xFFF2B8D0);
  static const cardProcessing = Color(0xFFFFB68A);
  static const cardDevice = Color(0xFFC4C7C5);
  static const cardClip = Color(0xFFC9E88A);

  static const radius = 20.0;
  static const controlRadius = 14.0;
  static const barRadius = 28.0;

  /// Tabular figures keep live ISO/shutter/zoom readouts from jittering.
  static const tabular = [FontFeature.tabularFigures()];

  /// Text sits directly on the preview in the transparent Controls sheet.
  static const textShadow = [
    Shadow(color: Color(0xC7000000), blurRadius: 7, offset: Offset(0, 1)),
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
      splashFactory: InkSparkle.splashFactory,
      iconTheme: const IconThemeData(color: text, size: 20),
      dividerTheme: const DividerThemeData(color: border, thickness: 1),
      sliderTheme: SliderThemeData(
        activeTrackColor: accent,
        inactiveTrackColor: Colors.black.withValues(alpha: 0.45),
        thumbColor: accent,
        overlayColor: accent.withValues(alpha: 0.12),
        trackHeight: 2,
        thumbShape: const RoundSliderThumbShape(enabledThumbRadius: 7),
        overlayShape: const RoundSliderOverlayShape(overlayRadius: 18),
      ),
      chipTheme: ChipThemeData(
        backgroundColor: Colors.transparent,
        selectedColor: accent.withValues(alpha: 0.22),
        disabledColor: Colors.transparent,
        side: const BorderSide(color: glassBorder),
        shape: const StadiumBorder(),
        showCheckmark: false,
        labelStyle: const TextStyle(
          color: text,
          fontSize: 11,
          fontWeight: FontWeight.w600,
        ),
        secondaryLabelStyle: const TextStyle(
          color: text,
          fontSize: 11,
          fontWeight: FontWeight.w700,
        ),
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      ),
      switchTheme: SwitchThemeData(
        thumbColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) return onAccent;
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
        backgroundColor: glassStrong,
        contentTextStyle: const TextStyle(color: text),
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(controlRadius),
          side: const BorderSide(color: glassBorder),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: Colors.transparent,
        modalBackgroundColor: Colors.transparent,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: glassStrong,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(radius),
          side: const BorderSide(color: glassBorder),
        ),
      ),
      tooltipTheme: TooltipThemeData(
        decoration: BoxDecoration(
          color: glassStrong,
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: glassBorder),
        ),
        textStyle: const TextStyle(color: text, fontSize: 11),
      ),
      textTheme: const TextTheme(
        headlineMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          letterSpacing: 3,
          shadows: textShadow,
        ),
        titleMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          shadows: textShadow,
        ),
        bodyMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w500,
          shadows: textShadow,
        ),
        bodySmall: TextStyle(
          color: muted,
          fontWeight: FontWeight.w500,
          shadows: textShadow,
        ),
        labelLarge: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.2,
          shadows: textShadow,
        ),
        labelMedium: TextStyle(
          color: text,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.3,
          shadows: textShadow,
        ),
        labelSmall: TextStyle(
          color: muted,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.5,
          shadows: textShadow,
        ),
      ),
    );
  }
}
