import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/block_insights.dart';
import '../../schedule/schedule_screen.dart';

/// Privacy-safe local 7-day protection insights modal sheet (counts only, zero URLs).
class BlockInsightsBottomSheet extends StatelessWidget {
  final BlockInsights insights;
  final int cleanStreakDays;
  final bool isScheduleActive;

  const BlockInsightsBottomSheet({
    super.key,
    required this.insights,
    required this.cleanStreakDays,
    this.isScheduleActive = false,
  });

  static Future<void> show(
    BuildContext context, {
    required BlockInsights insights,
    required int cleanStreakDays,
    required bool isScheduleActive,
  }) {
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) => BlockInsightsBottomSheet(
        insights: insights,
        cleanStreakDays: cleanStreakDays,
        isScheduleActive: isScheduleActive,
      ),
    );
  }

  static const _categoryMeta = <(String key, String label, Color color)>[
    ('content', 'Content Filters', NightGuardColors.crimson),
    ('social', 'Social Feeds', NightGuardColors.indigoSoft),
    ('ai', 'AI Screen Guard', NightGuardColors.gold),
    ('app', 'Blocked Apps', NightGuardColors.amber),
    ('tamper', 'Anti-Tamper', NightGuardColors.emerald),
  ];

  static String _periodLabel(String key) => switch (key) {
    'morning' => 'Morning (6 AM – 12 PM)',
    'afternoon' => 'Afternoon (12 PM – 6 PM)',
    'evening' => 'Evening (6 PM – 10 PM)',
    'night' => 'Late Night (10 PM – 6 AM)',
    _ => 'Quiet week',
  };

  @override
  Widget build(BuildContext context) {
    final total7d = insights.total7d;
    final maxDayTotal = insights.days.fold<int>(
      1,
      (prev, d) => d.total > prev ? d.total : prev,
    );
    final nonZeroCategories = _categoryMeta
        .where((meta) => (insights.byCategory[meta.$1] ?? 0) > 0)
        .toList();
    final showBedtimeCta =
        insights.peakPeriod == 'night' && total7d >= 3 && !isScheduleActive;

    return SafeArea(
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                margin: const EdgeInsets.only(bottom: 20),
                decoration: BoxDecoration(
                  color: NightGuardColors.border,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            Row(
              children: [
                const Expanded(
                  child: Text(
                    '7-Day Protection Insights',
                    style: TextStyle(
                      fontSize: 19,
                      fontWeight: FontWeight.bold,
                      color: NightGuardColors.textPrimary,
                    ),
                  ),
                ),
                StatusPill(
                  label: '${cleanStreakDays}d clean',
                  color: NightGuardColors.emerald,
                  letterSpacing: 0.3,
                ),
              ],
            ),
            const SizedBox(height: 16),
            SurfaceCard(
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: NightGuardColors.canvas,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      const Expanded(
                        child: Text(
                          'Last 7 Days',
                          style: TextStyle(
                            fontSize: 13.5,
                            fontWeight: FontWeight.w700,
                            color: NightGuardColors.textPrimary,
                          ),
                        ),
                      ),
                      Text(
                        '$total7d total',
                        style: const TextStyle(
                          fontSize: 12.5,
                          color: NightGuardColors.textSecondary,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 16),
                  if (insights.days.isEmpty)
                    const Center(
                      child: Padding(
                        padding: EdgeInsets.symmetric(vertical: 12),
                        child: Text(
                          'No blocks recorded in the last 7 days.',
                          style: TextStyle(
                            fontSize: 13,
                            color: NightGuardColors.textSecondary,
                          ),
                        ),
                      ),
                    )
                  else
                    SizedBox(
                      height: 112,
                      child: Row(
                        crossAxisAlignment: CrossAxisAlignment.end,
                        children: [
                          for (var i = 0; i < insights.days.length; i++) ...[
                            Expanded(
                              child: _DayBar(
                                point: insights.days[i],
                                maxTotal: maxDayTotal,
                                isToday: i == insights.days.length - 1,
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(height: 14),
            SurfaceCard(
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: NightGuardColors.canvas,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'By Protection Layer',
                    style: TextStyle(
                      fontSize: 13.5,
                      fontWeight: FontWeight.w700,
                      color: NightGuardColors.textPrimary,
                    ),
                  ),
                  const SizedBox(height: 12),
                  if (nonZeroCategories.isEmpty)
                    const Text(
                      'No blocks recorded in the last 7 days',
                      style: TextStyle(
                        fontSize: 13,
                        color: NightGuardColors.textSecondary,
                      ),
                    )
                  else
                    for (var i = 0; i < nonZeroCategories.length; i++) ...[
                      if (i > 0) const SizedBox(height: 10),
                      _CategoryBreakdownRow(
                        label: nonZeroCategories[i].$2,
                        color: nonZeroCategories[i].$3,
                        count: insights.byCategory[nonZeroCategories[i].$1] ?? 0,
                        total: total7d > 0 ? total7d : 1,
                      ),
                    ],
                ],
              ),
            ),
            const SizedBox(height: 14),
            SurfaceCard(
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: NightGuardColors.canvas,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Row(
                    children: [
                      const Icon(
                        Icons.schedule_rounded,
                        size: 18,
                        color: NightGuardColors.gold,
                      ),
                      const SizedBox(width: 8),
                      const Expanded(
                        child: Text(
                          'Peak Trigger Time',
                          style: TextStyle(
                            fontSize: 13.5,
                            fontWeight: FontWeight.w700,
                            color: NightGuardColors.textPrimary,
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 6),
                  Text(
                    _periodLabel(insights.peakPeriod),
                    style: const TextStyle(
                      fontSize: 14,
                      fontWeight: FontWeight.w600,
                      color: NightGuardColors.textSecondary,
                    ),
                  ),
                  if (showBedtimeCta) ...[
                    const SizedBox(height: 12),
                    FilledButton.icon(
                      onPressed: () {
                        Navigator.pop(context);
                        Navigator.push(
                          context,
                          MaterialPageRoute<void>(
                            builder: (_) => const ScheduleScreen(),
                          ),
                        );
                      },
                      icon: const Icon(Icons.bedtime_rounded, size: 18),
                      label: const Text('Schedule Bedtime Detox'),
                      style: FilledButton.styleFrom(
                        backgroundColor: NightGuardColors.indigo,
                        padding: const EdgeInsets.symmetric(vertical: 12),
                      ),
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(height: 14),
            const Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(
                  Icons.lock_outline_rounded,
                  size: 14,
                  color: NightGuardColors.textMuted,
                ),
                SizedBox(width: 6),
                Flexible(
                  child: Text(
                    'Stored locally as counts only — no URLs or search history are saved.',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontSize: 11.5,
                      color: NightGuardColors.textMuted,
                    ),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _DayBar extends StatelessWidget {
  final DailyBlockPoint point;
  final int maxTotal;
  final bool isToday;

  const _DayBar({
    required this.point,
    required this.maxTotal,
    required this.isToday,
  });

  @override
  Widget build(BuildContext context) {
    final ratio = maxTotal > 0 ? (point.total / maxTotal).clamp(0.0, 1.0) : 0.0;
    final barHeight = point.total == 0 ? 4.0 : (ratio * 64.0).clamp(10.0, 64.0);

    return Column(
      mainAxisAlignment: MainAxisAlignment.end,
      children: [
        Text(
          '${point.total}',
          style: TextStyle(
            fontSize: 11,
            fontWeight: FontWeight.w600,
            color: point.total > 0
                ? NightGuardColors.textSecondary
                : NightGuardColors.textMuted,
          ),
        ),
        const SizedBox(height: 6),
        Container(
          width: 18,
          height: barHeight,
          decoration: BoxDecoration(
            color: point.total == 0
                ? NightGuardColors.border.withValues(alpha: 0.45)
                : isToday
                ? NightGuardColors.indigoSoft
                : NightGuardColors.indigo,
            borderRadius: BorderRadius.circular(6),
          ),
        ),
        const SizedBox(height: 6),
        Text(
          point.dayLetter,
          style: TextStyle(
            fontSize: 11.5,
            fontWeight: isToday ? FontWeight.w800 : FontWeight.w500,
            color: isToday
                ? NightGuardColors.textPrimary
                : NightGuardColors.textMuted,
          ),
        ),
      ],
    );
  }
}

class _CategoryBreakdownRow extends StatelessWidget {
  final String label;
  final Color color;
  final int count;
  final int total;

  const _CategoryBreakdownRow({
    required this.label,
    required this.color,
    required this.count,
    required this.total,
  });

  @override
  Widget build(BuildContext context) {
    final fraction = (count / total).clamp(0.0, 1.0);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                label,
                style: const TextStyle(
                  fontSize: 12.5,
                  color: NightGuardColors.textSecondary,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
            Text(
              '$count',
              style: const TextStyle(
                fontSize: 12.5,
                color: NightGuardColors.textPrimary,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
        const SizedBox(height: 5),
        ClipRRect(
          borderRadius: BorderRadius.circular(4),
          child: LinearProgressIndicator(
            value: fraction,
            minHeight: 6,
            backgroundColor: NightGuardColors.surface,
            valueColor: AlwaysStoppedAnimation<Color>(color),
          ),
        ),
      ],
    );
  }
}
