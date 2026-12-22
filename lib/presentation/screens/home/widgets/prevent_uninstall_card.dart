import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';

/// Dashboard card managing Prevent Uninstall protection with a 72-hour disable cooldown.
class PreventUninstallCard extends StatelessWidget {
  const PreventUninstallCard({super.key});

  Future<void> _handleToggle(
    BuildContext context, {
    required bool enable,
  }) async {
    final cubit = context.read<DetoxCubit>();
    if (enable) {
      final confirmed = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          backgroundColor: NightGuardColors.surface,
          title: const Text('Enable Prevent Uninstall?'),
          content: const Text(
            'Siyaj will block uninstallation, Force Stop, clearing data, and device bypass screens. Once enabled, turning this off requires a 72-hour waiting period.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: const Text('Enable Protection'),
            ),
          ],
        ),
      );
      if (confirmed == true) {
        await cubit.setPreventUninstall(true);
      }
      return;
    }

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: const Text('Disable Prevent Uninstall?'),
        content: const Text(
          'Prevent Uninstall will stay active for 72 hours and turn off automatically when the timer ends. You can cancel anytime.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Keep Protected'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Start 72h Timer'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      await cubit.setPreventUninstall(false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final status = state.status;
        final isEnabled = status.isPreventUninstallEnabled;
        final isPending = status.isPreventUninstallPendingDisable;
        final isLocked = status.schedule.isActive;
        final unlockAt = status.preventUninstallUnlockAtMillis;

        final accent = isPending
            ? NightGuardColors.amber
            : isEnabled
            ? NightGuardColors.emerald
            : NightGuardColors.textMuted;

        final pillLabel = isPending
            ? 'Disabling'
            : isEnabled
            ? 'Active'
            : 'Off';

        final subtitle = isPending && unlockAt != null
            ? 'Disabling in ${TimeFormatter.formatRemainingCooldown(unlockAt)}. Protection stays active until then.'
            : isEnabled
            ? 'Blocks uninstalling, Force Stop, and bypasses. Disabling takes 72 hours.'
            : 'Off by default. Your system permissions remain protected even when this is off.';

        return SurfaceCard(
          padding: const EdgeInsets.all(20),
          borderRadius: 24,
          borderColor: isPending
              ? NightGuardColors.amber.withValues(alpha: 0.4)
              : isEnabled
              ? NightGuardColors.emerald.withValues(alpha: 0.28)
              : NightGuardColors.border,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  IconBadge(
                    icon: isEnabled
                        ? Icons.admin_panel_settings_rounded
                        : Icons.security_rounded,
                    color: isEnabled
                        ? accent
                        : NightGuardColors.indigoSoft,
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
                                'Prevent Uninstall',
                                style: TextStyle(
                                  fontSize: 15.5,
                                  fontWeight: FontWeight.w700,
                                  color: NightGuardColors.textPrimary,
                                ),
                              ),
                            ),
                            StatusPill(
                              label: pillLabel,
                              color: accent,
                              letterSpacing: 0.3,
                            ),
                          ],
                        ),
                        const SizedBox(height: 5),
                        Text(
                          subtitle,
                          style: const TextStyle(
                            fontSize: 12.5,
                            color: NightGuardColors.textSecondary,
                            height: 1.35,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(width: 8),
                  Switch(
                    value: isEnabled,
                    onChanged: (isLocked || isPending)
                        ? null
                        : (val) => _handleToggle(context, enable: val),
                    activeThumbColor: NightGuardColors.textPrimary,
                    activeTrackColor: NightGuardColors.indigo,
                  ),
                ],
              ),
              if (isPending) ...[
                const SizedBox(height: 10),
                Align(
                  alignment: Alignment.centerRight,
                  child: TextButton.icon(
                    onPressed: () => context
                        .read<DetoxCubit>()
                        .cancelPreventUninstallDisable(),
                    icon: const Icon(Icons.close_rounded, size: 16),
                    label: const Text('Cancel 72h Disable'),
                    style: TextButton.styleFrom(
                      foregroundColor: NightGuardColors.amber,
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      minimumSize: Size.zero,
                      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                    ),
                  ),
                ),
              ],
            ],
          ),
        );
      },
    );
  }
}
