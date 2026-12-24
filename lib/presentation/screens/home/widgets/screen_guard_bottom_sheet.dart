import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/info_banner.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_permission.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/screen_guard_cubit.dart';
import '../../../cubit/screen_guard_state.dart';
import 'background_reliability_sheet.dart';
import 'permissions_bottom_sheet.dart';

/// Modal sheet for controlling the on-device AI Screen Guard, strict mode, and battery settings.
class ScreenGuardBottomSheet extends StatefulWidget {
  final bool isSessionActive;
  final bool enableLivePolling;

  const ScreenGuardBottomSheet({
    super.key,
    required this.isSessionActive,
    this.enableLivePolling = true,
  });

  static Future<void> show(
    BuildContext context, {
    required bool isSessionActive,
  }) {
    final cubit = context.read<ScreenGuardCubit>();
    cubit.refresh();
    DetoxCubit? detoxCubit;
    try {
      detoxCubit = BlocProvider.of<DetoxCubit>(context, listen: false);
    } catch (_) {
      detoxCubit = null;
    }

    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) {
        final sheet = ScreenGuardBottomSheet(isSessionActive: isSessionActive);
        if (detoxCubit != null) {
          return MultiBlocProvider(
            providers: [
              BlocProvider.value(value: cubit),
              BlocProvider.value(value: detoxCubit),
            ],
            child: sheet,
          );
        }
        return BlocProvider.value(value: cubit, child: sheet);
      },
    );
  }

  @override
  State<ScreenGuardBottomSheet> createState() => _ScreenGuardBottomSheetState();
}

class _ScreenGuardBottomSheetState extends State<ScreenGuardBottomSheet> {
  Timer? _pollTimer;

  @override
  void initState() {
    super.initState();
    if (widget.enableLivePolling) {
      _pollTimer = Timer.periodic(const Duration(seconds: 2), (_) {
        if (!mounted) return;
        final cubit = context.read<ScreenGuardCubit>();
        if (cubit.state.status.isRunning && !cubit.state.isBusy) {
          cubit.refresh();
        }
      });
    }
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    DetoxCubit? detoxCubit;
    try {
      detoxCubit = BlocProvider.of<DetoxCubit>(context, listen: true);
    } catch (_) {
      detoxCubit = null;
    }
    final effectiveSessionActive =
        detoxCubit?.state.status.schedule.isActive ?? widget.isSessionActive;

    return BlocBuilder<ScreenGuardCubit, ScreenGuardState>(
      builder: (context, state) {
        final cubit = context.read<ScreenGuardCubit>();
        final status = state.status;
        final isPending = status.isPendingDisable;
        final unlockAt = status.disableUnlockAtMillis;
        final isInterrupted =
            !status.isRunning &&
            (status.wasInterrupted || status.lastStopReason.isNotEmpty);
        final pillColor = isPending
            ? NightGuardColors.amber
            : status.isRunning
            ? (status.isPausedScreenOff
                  ? NightGuardColors.amber
                  : NightGuardColors.emerald)
            : isInterrupted
            ? NightGuardColors.amber
            : NightGuardColors.textMuted;
        final pillLabel = isPending
            ? 'Disabling'
            : status.isRunning
            ? (status.isPausedScreenOff ? 'Paused' : 'Active')
            : isInterrupted
            ? 'Interrupted'
            : 'Inactive';

        final oemLower = status.oemManufacturer.toLowerCase();
        final isHuaweiOrHonor =
            oemLower.contains('huawei') || oemLower.contains('honor');
        final baseStopMessage = status.lastStopReason.isNotEmpty
            ? status.lastStopReason
            : 'AI Screen Guard was paused in the background. Tap Start to resume.';
        final interruptedMessage = isHuaweiOrHonor
            ? '$baseStopMessage On Huawei devices, also lock Siyaj in Recent Apps (swipe down on its card) to keep protection active.'
            : baseStopMessage;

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
                        'AI Screen Guard',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.bold,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                    ),
                    StatusPill(
                      label: pillLabel,
                      color: pillColor,
                      letterSpacing: 0.9,
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                const Text(
                  'All processing is done locally on your device.',
                  style: TextStyle(
                    fontSize: 13,
                    color: NightGuardColors.textSecondary,
                    height: 1.35,
                  ),
                ),
                if (!status.modelsReady) ...[
                  const SizedBox(height: 14),
                  const InfoBanner(
                    message:
                        'AI Screen Guard files are unavailable. Please reinstall the app.',
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                ],
                if (isPending && unlockAt != null) ...[
                  const SizedBox(height: 14),
                  InfoBanner(
                    message:
                        'AI Screen Guard will turn off automatically in ${TimeFormatter.formatRemainingCooldown(unlockAt)}. Protection stays active until then.',
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                ],
                if (isInterrupted) ...[
                  const SizedBox(height: 14),
                  InfoBanner(
                    message: interruptedMessage,
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                  Align(
                    alignment: Alignment.centerRight,
                    child: TextButton.icon(
                      onPressed: () => BackgroundReliabilitySheet.show(
                        context,
                        oemManufacturer: status.oemManufacturer,
                        onOpenBatterySettings: cubit.openOemBatterySettings,
                      ),
                      icon: const Icon(Icons.help_outline_rounded, size: 16),
                      label: const Text('View visual background guide'),
                      style: TextButton.styleFrom(
                        foregroundColor: NightGuardColors.amber,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: Size.zero,
                        tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                      ),
                    ),
                  ),
                ],
                if (state.errorMessage != null) ...[
                  const SizedBox(height: 14),
                  InfoBanner(
                    message: state.errorMessage!,
                    accentColor: NightGuardColors.crimson,
                    isAlert: true,
                  ),
                  if (_permissionFixLabel(state.errorCode) != null) ...[
                    const SizedBox(height: 8),
                    OutlinedButton.icon(
                      onPressed: () => _handlePermissionFix(
                        context,
                        state.errorCode!,
                        detoxCubit,
                      ),
                      icon: const Icon(Icons.build_circle_outlined, size: 18),
                      label: Text(_permissionFixLabel(state.errorCode)!),
                      style: OutlinedButton.styleFrom(
                        foregroundColor: NightGuardColors.amber,
                        side: BorderSide(
                          color: NightGuardColors.amber.withValues(alpha: 0.45),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 11),
                      ),
                    ),
                  ],
                ],
                const SizedBox(height: 16),
                if (status.isRunning && isPending)
                  FilledButton.icon(
                    onPressed: state.isBusy
                        ? null
                        : cubit.cancelDisableCooldown,
                    icon: const Icon(Icons.close_rounded),
                    label: const Text(
                      'Cancel 72h Disable',
                      style: TextStyle(fontWeight: FontWeight.w700),
                    ),
                    style: FilledButton.styleFrom(
                      backgroundColor: NightGuardColors.amber,
                      foregroundColor: NightGuardColors.canvas,
                      padding: const EdgeInsets.symmetric(vertical: 14),
                    ),
                  )
                else if (status.isRunning)
                  FilledButton.icon(
                    onPressed: state.isBusy || effectiveSessionActive
                        ? null
                        : () => _confirmDisableGuard(context, cubit),
                    icon: const Icon(Icons.stop_circle_outlined),
                    label: const Text(
                      'Stop AI Screen Guard',
                      style: TextStyle(fontWeight: FontWeight.w700),
                    ),
                    style: FilledButton.styleFrom(
                      backgroundColor: NightGuardColors.crimson,
                      padding: const EdgeInsets.symmetric(vertical: 14),
                    ),
                  )
                else ...[
                  FilledButton.icon(
                    onPressed: state.isBusy ? null : cubit.toggleGuard,
                    icon: const Icon(Icons.play_circle_outline_rounded),
                    label: const Text(
                      'Start AI Screen Guard',
                      style: TextStyle(fontWeight: FontWeight.w700),
                    ),
                    style: FilledButton.styleFrom(
                      backgroundColor: NightGuardColors.indigo,
                      padding: const EdgeInsets.symmetric(vertical: 14),
                    ),
                  ),
                  if (isPending) ...[
                    const SizedBox(height: 10),
                    OutlinedButton.icon(
                      onPressed: state.isBusy
                          ? null
                          : cubit.cancelDisableCooldown,
                      icon: const Icon(Icons.close_rounded, size: 18),
                      label: const Text('Cancel 72h Disable'),
                      style: OutlinedButton.styleFrom(
                        foregroundColor: NightGuardColors.amber,
                        side: BorderSide(
                          color: NightGuardColors.amber.withValues(alpha: 0.45),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 11),
                      ),
                    ),
                  ],
                ],
                const SizedBox(height: 14),
                SurfaceCard(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 14,
                    vertical: 10,
                  ),
                  borderRadius: 16,
                  backgroundColor: NightGuardColors.canvas,
                  child: Row(
                    children: [
                      const Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'Strict Mode',
                              style: TextStyle(
                                fontWeight: FontWeight.w600,
                                fontSize: 14,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            SizedBox(height: 2),
                            Text(
                              'Stricter filtering for partially explicit visual content.',
                              style: TextStyle(
                                fontSize: 12,
                                color: NightGuardColors.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      Switch(
                        value: status.isStrictMode,
                        onChanged: effectiveSessionActive
                            ? null
                            : (val) => cubit.setStrictMode(
                                val,
                                isSessionActive: effectiveSessionActive,
                              ),
                        activeThumbColor: NightGuardColors.textPrimary,
                        activeTrackColor: NightGuardColors.indigo,
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 14),
                OutlinedButton.icon(
                  onPressed: cubit.openOemBatterySettings,
                  icon: const Icon(Icons.battery_saver_rounded, size: 18),
                  label: Text(
                    '${status.oemManufacturer} Battery & Autostart Settings',
                  ),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: NightGuardColors.gold,
                    side: BorderSide(
                      color: NightGuardColors.gold.withValues(alpha: 0.45),
                    ),
                    padding: const EdgeInsets.symmetric(vertical: 14),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  Future<void> _confirmDisableGuard(
    BuildContext context,
    ScreenGuardCubit cubit,
  ) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: const Text('Disable AI Screen Guard?'),
        content: const Text(
          'AI Screen Guard will stay active for 72 hours and turn off automatically when the timer ends. You can cancel anytime.',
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
      await cubit.toggleGuard();
    }
  }

  String? _permissionFixLabel(String? errorCode) {
    return switch (errorCode) {
      'OVERLAY_PERMISSION_REQUIRED' => 'Grant Display Over Apps',
      'ACCESSIBILITY_PERMISSION_REQUIRED' => 'Enable Accessibility Service',
      'FOREGROUND_DETECTOR_REQUIRED' => 'Open Protection Setup',
      _ => null,
    };
  }

  void _handlePermissionFix(
    BuildContext context,
    String errorCode,
    DetoxCubit? detoxCubit,
  ) {
    if (errorCode == 'OVERLAY_PERMISSION_REQUIRED' && detoxCubit != null) {
      detoxCubit.requestPermission(DetoxPermission.overlay);
      return;
    }
    if (errorCode == 'ACCESSIBILITY_PERMISSION_REQUIRED' &&
        detoxCubit != null) {
      detoxCubit.requestPermission(DetoxPermission.accessibility);
      return;
    }
    if (detoxCubit != null) {
      Navigator.pop(context);
      PermissionsBottomSheet.show(context);
    }
  }
}
