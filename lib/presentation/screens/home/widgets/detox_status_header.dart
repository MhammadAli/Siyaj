import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';

/// Shield emblem, protection status, and tappable Clean Streak + block insights header.
class DetoxStatusHeader extends StatelessWidget {
  final bool isActive;
  final bool allPermissionsGranted;
  final int todayBlocksCount;
  final int totalBlocksCount;
  final int cleanStreakDays;
  final VoidCallback? onShieldTap;
  final VoidCallback? onInsightsTap;

  const DetoxStatusHeader({
    super.key,
    required this.isActive,
    required this.allPermissionsGranted,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
    this.cleanStreakDays = 0,
    this.onShieldTap,
    this.onInsightsTap,
  });

  @override
  Widget build(BuildContext context) {
    final accent = isActive
        ? NightGuardColors.crimson
        : allPermissionsGranted
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    final title = isActive
        ? 'Detox Active'
        : allPermissionsGranted
        ? 'Protected'
        : 'Setup Needed';

    final shield = Container(
      width: 88,
      height: 88,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: NightGuardColors.surface,
        border: Border.all(
          color: accent.withValues(alpha: 0.4),
          width: 1.5,
        ),
        boxShadow: [
          BoxShadow(
            color: (isActive
                    ? NightGuardColors.crimson
                    : NightGuardColors.indigo)
                .withValues(alpha: 0.25),
            blurRadius: 24,
            spreadRadius: 2,
          ),
        ],
      ),
      child: Stack(
        alignment: Alignment.center,
        children: [
          Icon(
            isActive ? Icons.shield_rounded : Icons.shield_outlined,
            size: 48,
            color: accent,
          ),
          Icon(
            isActive ? Icons.lock_rounded : Icons.nightlight_round,
            size: 20,
            color: isActive
                ? NightGuardColors.textPrimary
                : NightGuardColors.gold,
          ),
        ],
      ),
    );

    return Column(
      children: [
        if (onShieldTap != null)
          InkWell(
            onTap: onShieldTap,
            customBorder: const CircleBorder(),
            child: shield,
          )
        else
          shield,
        const SizedBox(height: 16),
        Text(
          title,
          style: const TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w800,
            color: NightGuardColors.textPrimary,
            letterSpacing: -0.4,
          ),
        ),
        const SizedBox(height: 14),
        InkWell(
          onTap: onInsightsTap,
          borderRadius: BorderRadius.circular(18),
          child: Column(
            children: [
              Row(
                children: [
                  Expanded(
                    child: _InsightStatPill(
                      icon: Icons.local_fire_department_rounded,
                      color: cleanStreakDays > 0
                          ? NightGuardColors.emerald
                          : NightGuardColors.gold,
                      label: 'Clean Streak',
                      value: '${cleanStreakDays}d',
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _InsightStatPill(
                      icon: Icons.today_rounded,
                      color: NightGuardColors.indigoSoft,
                      label: 'Today',
                      value: '$todayBlocksCount',
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _InsightStatPill(
                      icon: Icons.shield_moon_rounded,
                      color: NightGuardColors.emerald,
                      label: 'Total',
                      value: '$totalBlocksCount',
                    ),
                  ),
                ],
              ),
              if (onInsightsTap != null) ...[
                const SizedBox(height: 6),
                const Text(
                  'Tap for 7-day insights',
                  style: TextStyle(
                    fontSize: 11.5,
                    color: NightGuardColors.textMuted,
                    fontWeight: FontWeight.w500,
                  ),
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}

class _InsightStatPill extends StatelessWidget {
  final IconData icon;
  final Color color;
  final String label;
  final String value;

  const _InsightStatPill({
    required this.icon,
    required this.color,
    required this.label,
    required this.value,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 10),
      decoration: BoxDecoration(
        color: NightGuardColors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: NightGuardColors.border),
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon, size: 15, color: color),
              const SizedBox(width: 5),
              Text(
                value,
                style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w800,
                  color: NightGuardColors.textPrimary,
                ),
              ),
            ],
          ),
          const SizedBox(height: 2),
          Text(
            label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 11,
              color: NightGuardColors.textMuted,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
