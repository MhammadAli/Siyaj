import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_permission.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import '../../../cubit/screen_guard_cubit.dart';
import 'background_reliability_sheet.dart';
import 'permissions_bottom_sheet.dart';

/// Smart protection health banner — stays completely hidden when everything is healthy.
class ProtectionHealthBanner extends StatelessWidget {
  const ProtectionHealthBanner({super.key});

  ScreenGuardCubit? _maybeGuardCubit(BuildContext context) {
    try {
      return BlocProvider.of<ScreenGuardCubit>(context, listen: true);
    } catch (_) {
      return null;
    }
  }

  @override
  Widget build(BuildContext context) {
    final guardCubit = _maybeGuardCubit(context);
    final guardStatus = guardCubit?.state.status;

    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final status = state.status;
        final detoxCubit = context.read<DetoxCubit>();

        // Priority 1: Missing permissions
        if (!status.allPermissionsGranted) {
          final onlyAccessibilityMissing =
              status.missingPermissionsCount == 1 &&
              !status.isGranted(DetoxPermission.accessibility);
          final granted = status.grantedPermissionsCount;
          final total = status.totalPermissionsCount;
          const accent = NightGuardColors.amber;

          return Padding(
            padding: const EdgeInsets.only(bottom: 16),
            child: SurfaceCard(
              onTap: () => PermissionsBottomSheet.show(context),
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: accent.withValues(alpha: 0.08),
              borderColor: accent.withValues(alpha: 0.35),
              child: Column(
                children: [
                  Row(
                    children: [
                      const IconBadge(
                        icon: Icons.warning_amber_rounded,
                        color: accent,
                        size: 38,
                        borderRadius: 11,
                        backgroundAlpha: 0.16,
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              onlyAccessibilityMissing
                                  ? 'Protection Paused — Accessibility Off'
                                  : 'Finish Setup ($granted/$total)',
                              style: const TextStyle(
                                fontWeight: FontWeight.w700,
                                fontSize: 14,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              onlyAccessibilityMissing
                                  ? 'Turn Accessibility back on to restore blocking.'
                                  : '${status.missingPermissionsCount} permission${status.missingPermissionsCount > 1 ? 's' : ''} needed for full protection',
                              style: const TextStyle(
                                fontSize: 12.5,
                                color: NightGuardColors.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 8),
                      FilledButton(
                        onPressed: onlyAccessibilityMissing
                            ? () => detoxCubit.requestPermission(
                                DetoxPermission.accessibility,
                              )
                            : () => PermissionsBottomSheet.show(context),
                        style: FilledButton.styleFrom(
                          backgroundColor: accent,
                          foregroundColor: NightGuardColors.canvas,
                          padding: const EdgeInsets.symmetric(
                            horizontal: 12,
                            vertical: 8,
                          ),
                          minimumSize: Size.zero,
                          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                        ),
                        child: Text(
                          onlyAccessibilityMissing ? 'Turn Back On' : 'Fix Now',
                          style: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                    ],
                  ),
                  if (!onlyAccessibilityMissing) ...[
                    const SizedBox(height: 12),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(4),
                      child: LinearProgressIndicator(
                        value: granted / total,
                        minHeight: 5,
                        backgroundColor: NightGuardColors.canvas,
                        valueColor: const AlwaysStoppedAnimation<Color>(accent),
                      ),
                    ),
                  ],
                ],
              ),
            ),
          );
        }

        // Priority 2: AI Screen Guard interrupted in the background
        final isGuardInterrupted =
            guardCubit != null &&
            guardStatus != null &&
            !guardStatus.isRunning &&
            guardStatus.wasInterrupted;
        if (isGuardInterrupted) {
          const accent = NightGuardColors.amber;
          final oemName = guardStatus.oemManufacturer;
          return Padding(
            padding: const EdgeInsets.only(bottom: 16),
            child: SurfaceCard(
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: accent.withValues(alpha: 0.08),
              borderColor: accent.withValues(alpha: 0.35),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Row(
                    children: [
                      const IconBadge(
                        icon: Icons.visibility_off_rounded,
                        color: accent,
                        size: 38,
                        borderRadius: 11,
                        backgroundAlpha: 0.16,
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              'AI Screen Guard Paused',
                              style: TextStyle(
                                fontWeight: FontWeight.w700,
                                fontSize: 14,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              'Your $oemName phone paused background protection.',
                              style: const TextStyle(
                                fontSize: 12.5,
                                color: NightGuardColors.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: FilledButton(
                          onPressed: guardCubit.toggleGuard,
                          style: FilledButton.styleFrom(
                            backgroundColor: accent,
                            foregroundColor: NightGuardColors.canvas,
                            padding: const EdgeInsets.symmetric(vertical: 10),
                          ),
                          child: const Text(
                            'Resume',
                            style: TextStyle(fontWeight: FontWeight.w700),
                          ),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: OutlinedButton(
                          onPressed: () => BackgroundReliabilitySheet.show(
                            context,
                            oemManufacturer: oemName,
                            onOpenBatterySettings:
                                guardCubit.openOemBatterySettings,
                          ),
                          style: OutlinedButton.styleFrom(
                            foregroundColor: accent,
                            side: BorderSide(
                              color: accent.withValues(alpha: 0.45),
                            ),
                            padding: const EdgeInsets.symmetric(vertical: 10),
                          ),
                          child: const Text(
                            'Fix Battery',
                            style: TextStyle(fontWeight: FontWeight.w700),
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

        // Completely healthy — stay invisible
        return const SizedBox.shrink();
      },
    );
  }
}
