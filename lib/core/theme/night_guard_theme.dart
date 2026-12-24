import 'package:flutter/material.dart';
import 'night_guard_colors.dart';

/// Application Material 3 dark theme configuration.
class NightGuardTheme {
  NightGuardTheme._();

  static ThemeData get darkTheme {
    final colorScheme = ColorScheme.fromSeed(
      seedColor: NightGuardColors.indigo,
      brightness: Brightness.dark,
      surface: NightGuardColors.surface,
      primary: NightGuardColors.indigo,
      secondary: NightGuardColors.gold,
      error: NightGuardColors.crimson,
    );

    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: NightGuardColors.canvas,
      appBarTheme: const AppBarTheme(
        backgroundColor: NightGuardColors.canvas,
        foregroundColor: NightGuardColors.textPrimary,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
      ),
      cardTheme: CardThemeData(
        color: NightGuardColors.surface,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: const BorderSide(color: NightGuardColors.border, width: 1),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: NightGuardColors.indigo,
          foregroundColor: NightGuardColors.textPrimary,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
        ),
      ),
      dividerColor: NightGuardColors.border,
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: NightGuardColors.surface,
        indicatorColor: NightGuardColors.indigo.withValues(alpha: 0.22),
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        height: 68,
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          final isSelected = states.contains(WidgetState.selected);
          return TextStyle(
            fontSize: 12,
            fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
            color: isSelected
                ? NightGuardColors.textPrimary
                : NightGuardColors.textMuted,
          );
        }),
        iconTheme: WidgetStateProperty.resolveWith((states) {
          final isSelected = states.contains(WidgetState.selected);
          return IconThemeData(
            color: isSelected
                ? NightGuardColors.indigoSoft
                : NightGuardColors.textMuted,
            size: 23,
          );
        }),
      ),
      timePickerTheme: TimePickerThemeData(
        backgroundColor: NightGuardColors.surface,
        dialBackgroundColor: NightGuardColors.surfaceElevated,
        hourMinuteColor: NightGuardColors.surfaceElevated,
        hourMinuteTextColor: NightGuardColors.textPrimary,
        dialHandColor: NightGuardColors.indigo,
        dialTextColor: NightGuardColors.textPrimary,
        entryModeIconColor: NightGuardColors.gold,
        dayPeriodColor: NightGuardColors.indigo.withValues(alpha: 0.25),
        dayPeriodTextColor: NightGuardColors.textPrimary,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(24),
          side: const BorderSide(color: NightGuardColors.border),
        ),
      ),
    );
  }
}
