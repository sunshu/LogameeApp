import 'package:flutter/material.dart';

class AppColors {
  static const Color brandBlue = Color(0xFF264783);
  static const Color brandBlueDeep = Color(0xFF1A3463);
  static const Color brandBlueSoft = Color(0xFFEBF1FA);
  static const Color accentTeal = Color(0xFF1C7C72);
  static const Color accentTealSoft = Color(0xFFE6F4F2);
  static const Color ink = Color(0xFF1F2937);
  static const Color inkSecondary = Color(0xFF4B5563);
  static const Color muted = Color(0xFF64748B);
  static const Color background = Color(0xFFF5F7FB);
  static const Color surface = Color(0xFFFFFFFF);
  static const Color border = Color(0xFFE6ECF5);
  static const Color divider = Color(0xFFEEF2F7);
  static const Color danger = Color(0xFFDC2626);
  static const Color success = Color(0xFF059669);
  static const Color successSoft = Color(0xFFD1FAE5);
}

const String kBaseWebUrl = 'https://www.logamee.com';
const String kApiBaseUrl = 'https://www.logamee.com/api/v1';

ThemeData buildAppTheme() {
  final scheme = ColorScheme.fromSeed(
    seedColor: AppColors.brandBlue,
    primary: AppColors.brandBlue,
    secondary: AppColors.accentTeal,
    surface: AppColors.surface,
  );
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: AppColors.background,
    appBarTheme: const AppBarTheme(
      backgroundColor: AppColors.surface,
      foregroundColor: AppColors.brandBlueDeep,
      elevation: 0,
      scrolledUnderElevation: 0.5,
      surfaceTintColor: Colors.transparent,
      titleTextStyle: TextStyle(
        color: AppColors.ink,
        fontSize: 18,
        fontWeight: FontWeight.w700,
      ),
    ),
    cardTheme: CardThemeData(
      color: AppColors.surface,
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(14),
        side: const BorderSide(color: AppColors.border),
      ),
    ),
  );
}
