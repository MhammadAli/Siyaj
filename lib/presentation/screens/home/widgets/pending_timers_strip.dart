import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/content_category.dart';
import '../../../../domain/entities/detox_status.dart';
import '../../../../domain/entities/screen_guard_status.dart';
import '../../../../domain/entities/social_feed_feature.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import '../../../cubit/screen_guard_cubit.dart';
import '../../../models/content_category_ui_model.dart';
import '../../../models/social_feed_feature_ui_model.dart';

class _PendingTimerItem {
  final String label;
  final int unlockAtMillis;
  final VoidCallback onCancel;

  const _PendingTimerItem({
    required this.label,
    required this.unlockAtMillis,
    required this.onCancel,
  });
}

/// Collapsible summary strip showing all active 24h/72h disable and removal timers.
class PendingTimersStrip extends StatefulWidget {
  const PendingTimersStrip({super.key});

  @override
  State<PendingTimersStrip> createState() => _PendingTimersStripState();
}

class _PendingTimersStripState extends State<PendingTimersStrip> {
  bool _expanded = false;

  ScreenGuardCubit? _maybeGuardCubit(BuildContext context) {
    try {
      return BlocProvider.of<ScreenGuardCubit>(context, listen: true);
    } catch (_) {
      return null;
    }
  }

  List<_PendingTimerItem> _collectTimers(
    DetoxStatus status,
    DetoxCubit detoxCubit,
    ScreenGuardStatus? guardStatus,
    ScreenGuardCubit? guardCubit,
  ) {
    final items = <_PendingTimerItem>[];

    for (final category in ContentCategory.values) {
      final unlockAt = status.disableUnlockAtMillis(category);
      if (unlockAt != null) {
        items.add(
          _PendingTimerItem(
            label: category.uiInfo.title,
            unlockAtMillis: unlockAt,
            onCancel: () => detoxCubit.cancelCategoryDisable(category),
          ),
        );
      }
    }

    for (final feature in SocialFeedFeature.values) {
      final unlockAt = status.socialFeatureDisableUnlockAt(feature);
      if (status.isSocialFeatureEnabled(feature) && unlockAt != null) {
        items.add(
          _PendingTimerItem(
            label: feature.uiInfo.title,
            unlockAtMillis: unlockAt,
            onCancel: () => detoxCubit.cancelSocialFeatureDisable(feature),
          ),
        );
      }
    }

    final preventUnlockAt = status.preventUninstallUnlockAtMillis;
    if (status.isPreventUninstallPendingDisable && preventUnlockAt != null) {
      items.add(
        _PendingTimerItem(
          label: 'Prevent Uninstall',
          unlockAtMillis: preventUnlockAt,
          onCancel: detoxCubit.cancelPreventUninstallDisable,
        ),
      );
    }

    final guardUnlockAt = guardStatus?.disableUnlockAtMillis;
    if (guardCubit != null &&
        guardStatus != null &&
        guardStatus.isPendingDisable &&
        guardUnlockAt != null) {
      items.add(
        _PendingTimerItem(
          label: 'AI Screen Guard',
          unlockAtMillis: guardUnlockAt,
          onCancel: guardCubit.cancelDisableCooldown,
        ),
      );
    }

    final lists = status.customLists;
    void addBlacklistMap(String itemType, String prefix, Map<String, int> map) {
      for (final entry in map.entries) {
        if (entry.value > 0) {
          items.add(
            _PendingTimerItem(
              label: '$prefix: ${entry.key}',
              unlockAtMillis: entry.value,
              onCancel: () => detoxCubit.cancelBlacklistRemoval(
                itemType: itemType,
                value: entry.key,
              ),
            ),
          );
        }
      }
    }

    addBlacklistMap('app', 'App', lists.pendingBlockedAppsUnlockAtMillis);
    addBlacklistMap(
      'domain',
      'Domain',
      lists.pendingBlockedDomainsUnlockAtMillis,
    );
    addBlacklistMap('word', 'Word', lists.pendingBlockedWordsUnlockAtMillis);
    addBlacklistMap(
      'phrase',
      'Phrase',
      lists.pendingBlockedPhrasesUnlockAtMillis,
    );

    items.sort((a, b) => a.unlockAtMillis.compareTo(b.unlockAtMillis));
    return items;
  }

  @override
  Widget build(BuildContext context) {
    final guardCubit = _maybeGuardCubit(context);
    final guardStatus = guardCubit?.state.status;

    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final detoxCubit = context.read<DetoxCubit>();
        final timers = _collectTimers(
          state.status,
          detoxCubit,
          guardStatus,
          guardCubit,
        );
        if (timers.isEmpty) {
          return const SizedBox.shrink();
        }

        final earliest = TimeFormatter.formatRemainingCooldown(
          timers.first.unlockAtMillis,
        );
        final countLabel = timers.length == 1
            ? '1 timer'
            : '${timers.length} timers';

        return Padding(
          padding: const EdgeInsets.only(bottom: 16),
          child: SurfaceCard(
            padding: const EdgeInsets.all(14),
            borderRadius: 18,
            backgroundColor: NightGuardColors.amber.withValues(alpha: 0.08),
            borderColor: NightGuardColors.amber.withValues(alpha: 0.35),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                InkWell(
                  onTap: () => setState(() => _expanded = !_expanded),
                  borderRadius: BorderRadius.circular(12),
                  child: Row(
                    children: [
                      const Icon(
                        Icons.hourglass_top_rounded,
                        size: 18,
                        color: NightGuardColors.amber,
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'Pending Changes ($countLabel)',
                              style: const TextStyle(
                                fontSize: 13.5,
                                fontWeight: FontWeight.w700,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            Text(
                              'Earliest finishes in $earliest',
                              style: const TextStyle(
                                fontSize: 12,
                                color: NightGuardColors.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      Icon(
                        _expanded
                            ? Icons.expand_less_rounded
                            : Icons.expand_more_rounded,
                        color: NightGuardColors.amber,
                      ),
                    ],
                  ),
                ),
                if (_expanded) ...[
                  const SizedBox(height: 10),
                  const Divider(height: 1),
                  const SizedBox(height: 8),
                  for (var i = 0; i < timers.length; i++) ...[
                    if (i > 0) const SizedBox(height: 8),
                    Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                timers[i].label,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 13,
                                  fontWeight: FontWeight.w600,
                                  color: NightGuardColors.textPrimary,
                                ),
                              ),
                              Text(
                                'Ends in ${TimeFormatter.formatRemainingCooldown(timers[i].unlockAtMillis)}',
                                style: const TextStyle(
                                  fontSize: 11.5,
                                  color: NightGuardColors.textSecondary,
                                ),
                              ),
                            ],
                          ),
                        ),
                        TextButton(
                          onPressed: timers[i].onCancel,
                          style: TextButton.styleFrom(
                            foregroundColor: NightGuardColors.amber,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 10,
                              vertical: 4,
                            ),
                            minimumSize: Size.zero,
                            tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                          ),
                          child: const Text(
                            'Cancel',
                            style: TextStyle(fontWeight: FontWeight.w700),
                          ),
                        ),
                      ],
                    ),
                  ],
                ],
              ],
            ),
          ),
        );
      },
    );
  }
}
