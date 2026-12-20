import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/social_feed_feature.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import 'social_feed_filters_bottom_sheet.dart';

/// Compact dashboard card opening the Social & Short Videos blocking sheet.
class SocialFeedFiltersCard extends StatelessWidget {
  const SocialFeedFiltersCard({super.key});

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final status = state.status;
        final isLocked = status.schedule.isActive;
        final activeCount = status.enabledSocialFeaturesCount;
        final totalCount = SocialFeedFeature.values.length;

        final accent = isLocked
            ? NightGuardColors.crimson
            : activeCount > 0
            ? NightGuardColors.emerald
            : NightGuardColors.indigoSoft;

        final pillLabel = isLocked
            ? 'Locked'
            : activeCount > 0
            ? '$activeCount/$totalCount Active'
            : 'Off';

        final pillColor = isLocked
            ? NightGuardColors.crimson
            : activeCount > 0
            ? NightGuardColors.emerald
            : NightGuardColors.textMuted;

        return SurfaceCard(
          onTap: () => SocialFeedFiltersBottomSheet.show(context),
          padding: const EdgeInsets.all(20),
          borderRadius: 24,
          child: Row(
            children: [
              IconBadge(
                icon: Icons.slow_motion_video_rounded,
                color: accent,
                size: 44,
                borderRadius: 14,
                backgroundAlpha: 0.15,
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        const Expanded(
                          child: Text(
                            'Social & Short Videos',
                            style: TextStyle(
                              fontSize: 15.5,
                              fontWeight: FontWeight.w700,
                              color: NightGuardColors.textPrimary,
                            ),
                          ),
                        ),
                        StatusPill(
                          label: pillLabel,
                          color: pillColor,
                          letterSpacing: 0.3,
                        ),
                      ],
                    ),
                    const SizedBox(height: 5),
                    const Text(
                      'Block TikTok, Reels, Shorts, Explore & Snapchat feeds',
                      style: TextStyle(
                        fontSize: 12.5,
                        color: NightGuardColors.textSecondary,
                        height: 1.35,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              const Icon(
                Icons.chevron_right_rounded,
                color: NightGuardColors.textMuted,
              ),
            ],
          ),
        );
      },
    );
  }
}
