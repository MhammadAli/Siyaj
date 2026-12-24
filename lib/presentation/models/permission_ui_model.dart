import 'package:flutter/material.dart';
import '../../domain/entities/detox_permission.dart';

/// UI metadata describing each Android system permission.
class PermissionUiInfo {
  final String title;
  final String subtitle;
  final String actionLabel;
  final IconData icon;

  const PermissionUiInfo({
    required this.title,
    required this.subtitle,
    required this.actionLabel,
    required this.icon,
  });
}

extension DetoxPermissionUiX on DetoxPermission {
  PermissionUiInfo get uiInfo => switch (this) {
    DetoxPermission.overlay => const PermissionUiInfo(
      title: 'Display Over Other Apps',
      subtitle: 'Required to show the full-screen lock & block overlay.',
      actionLabel: 'Grant',
      icon: Icons.layers_outlined,
    ),
    DetoxPermission.accessibility => const PermissionUiInfo(
      title: 'Accessibility Service',
      subtitle:
          'Monitors browsers for blocked sites and protects Siyaj settings.',
      actionLabel: 'Enable',
      icon: Icons.accessibility_new_rounded,
    ),
    DetoxPermission.usageStats => const PermissionUiInfo(
      title: 'Usage Access',
      subtitle: 'Backup protection to detect tampering attempts.',
      actionLabel: 'Grant',
      icon: Icons.query_stats_rounded,
    ),
    DetoxPermission.exactAlarm => const PermissionUiInfo(
      title: 'Exact Alarms',
      subtitle: 'Ensures your scheduled detox window starts right on time.',
      actionLabel: 'Grant',
      icon: Icons.alarm_on_rounded,
    ),
    DetoxPermission.batteryOptimization => const PermissionUiInfo(
      title: 'Battery Optimization',
      subtitle: 'Keeps Siyaj reliable in the background overnight.',
      actionLabel: 'Allow',
      icon: Icons.battery_charging_full_rounded,
    ),
  };
}
