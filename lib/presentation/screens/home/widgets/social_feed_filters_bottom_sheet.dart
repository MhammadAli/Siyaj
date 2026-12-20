import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/info_banner.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/social_feed_feature.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import '../../../models/social_feed_feature_ui_model.dart';

/// Modal bottom sheet for managing social & short-form video blocking features.
class SocialFeedFiltersBottomSheet extends StatelessWidget {
  const SocialFeedFiltersBottomSheet({super.key});

  static Future<void> show(BuildContext context) {
    final detoxCubit = context.read<DetoxCubit>();
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) => BlocProvider.value(
        value: detoxCubit,
        child: const SocialFeedFiltersBottomSheet(),
      ),
    );
  }

  Future<void> _handleToggle(
    BuildContext context,
    DetoxCubit cubit,
    SocialFeedFeature feature,
    bool enabled,
  ) async {
    if (enabled) {
      await cubit.toggleSocialFeature(feature, true);
      return;
    }

    final title = feature.uiInfo.title;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: Text('Disable $title?'),
        content: Text(
          '$title will remain active for 24 hours and turn off automatically when the timer ends. You can cancel anytime.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Keep On'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Start 24h Timer'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      await cubit.toggleSocialFeature(feature, false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final cubit = context.read<DetoxCubit>();
        final status = state.status;
        final isLocked = status.schedule.isActive;
        final activeCount = status.enabledSocialFeaturesCount;
        final totalCount = SocialFeedFeature.values.length;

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
                        'Social & Short Videos',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.bold,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                    ),
                    StatusPill(
                      label: isLocked ? 'Locked' : '$activeCount/$totalCount Active',
                      color: isLocked
                          ? NightGuardColors.crimson
                          : activeCount > 0
                          ? NightGuardColors.emerald
                          : NightGuardColors.textMuted,
                      letterSpacing: 0.2,
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                Text(
                  isLocked
                      ? 'Social feed switches are locked while a detox session is active.'
                      : 'Each enabled filter has a 24-hour disable delay to prevent impulsive changes.',
                  style: const TextStyle(
                    fontSize: 13,
                    color: NightGuardColors.textSecondary,
                    height: 1.35,
                  ),
                ),
                if (state.errorMessage != null) ...[
                  const SizedBox(height: 12),
                  InfoBanner(
                    message: state.errorMessage!,
                    accentColor: NightGuardColors.crimson,
                    isAlert: true,
                  ),
                ],
                const SizedBox(height: 16),
                for (var i = 0; i < SocialFeedFeature.values.length; i++) ...[
                  if (i > 0) const SizedBox(height: 10),
                  _SocialFeedFeatureTile(
                    feature: SocialFeedFeature.values[i],
                    isEnabled: status.isSocialFeatureEnabled(
                      SocialFeedFeature.values[i],
                    ),
                    isLocked: isLocked,
                    disableUnlockAtMillis: status.socialFeatureDisableUnlockAt(
                      SocialFeedFeature.values[i],
                    ),
                    onChanged: (enabled) => _handleToggle(
                      context,
                      cubit,
                      SocialFeedFeature.values[i],
                      enabled,
                    ),
                    onCancelDisable: () => cubit.cancelSocialFeatureDisable(
                      SocialFeedFeature.values[i],
                    ),
                  ),
                ],
              ],
            ),
          ),
        );
      },
    );
  }
}

class _SocialFeedFeatureTile extends StatelessWidget {
  final SocialFeedFeature feature;
  final bool isEnabled;
  final bool isLocked;
  final int? disableUnlockAtMillis;
  final ValueChanged<bool> onChanged;
  final VoidCallback onCancelDisable;

  const _SocialFeedFeatureTile({
    required this.feature,
    required this.isEnabled,
    required this.isLocked,
    required this.disableUnlockAtMillis,
    required this.onChanged,
    required this.onCancelDisable,
  });

  @override
  Widget build(BuildContext context) {
    final info = feature.uiInfo;
    final hasCooldown =
        isEnabled &&
        disableUnlockAtMillis != null &&
        disableUnlockAtMillis! > 0;
    final badgeColor = isEnabled
        ? info.accentColor
        : NightGuardColors.textMuted;

    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      borderRadius: 16,
      backgroundColor: NightGuardColors.canvas,
      borderColor: hasCooldown
          ? NightGuardColors.amber.withValues(alpha: 0.4)
          : isEnabled
          ? info.accentColor.withValues(alpha: 0.28)
          : NightGuardColors.border,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              IconBadge(
                icon: info.icon,
                color: badgeColor,
                backgroundAlpha: 0.14,
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      info.title,
                      style: const TextStyle(
                        fontWeight: FontWeight.w600,
                        fontSize: 14,
                        color: NightGuardColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      info.subtitle,
                      style: const TextStyle(
                        fontSize: 12,
                        color: NightGuardColors.textSecondary,
                        height: 1.3,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Switch(
                value: isEnabled,
                onChanged: (isLocked || hasCooldown) ? null : onChanged,
                activeThumbColor: NightGuardColors.textPrimary,
                activeTrackColor: NightGuardColors.indigo,
              ),
            ],
          ),
          if (hasCooldown) ...[
            const SizedBox(height: 8),
            Row(
              children: [
                const Icon(
                  Icons.hourglass_bottom_rounded,
                  size: 14,
                  color: NightGuardColors.amber,
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    'Disabling in ${TimeFormatter.formatRemainingCooldown(disableUnlockAtMillis!)}',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: NightGuardColors.amber,
                    ),
                  ),
                ),
                TextButton(
                  onPressed: onCancelDisable,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 4,
                    ),
                    minimumSize: Size.zero,
                    tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  ),
                  child: const Text('Cancel'),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}
