import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../cubit/screen_guard_cubit.dart';

/// Clean 2-card visual sheet helping users keep Siyaj running on aggressive OEMs.
class BackgroundReliabilitySheet extends StatelessWidget {
  final String oemManufacturer;
  final VoidCallback? onOpenBatterySettings;

  const BackgroundReliabilitySheet({
    super.key,
    required this.oemManufacturer,
    this.onOpenBatterySettings,
  });

  static Future<void> show(
    BuildContext context, {
    String? oemManufacturer,
    VoidCallback? onOpenBatterySettings,
  }) {
    ScreenGuardCubit? guardCubit;
    try {
      guardCubit = BlocProvider.of<ScreenGuardCubit>(context, listen: false);
    } catch (_) {
      guardCubit = null;
    }

    final resolvedOem =
        oemManufacturer ?? guardCubit?.state.status.oemManufacturer ?? 'Android';
    final resolvedAction =
        onOpenBatterySettings ?? guardCubit?.openOemBatterySettings;

    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) => BackgroundReliabilitySheet(
        oemManufacturer: resolvedOem,
        onOpenBatterySettings: resolvedAction,
      ),
    );
  }

  static bool supportsRecentAppsPinning(String manufacturer) {
    final m = manufacturer.toLowerCase();
    return m.contains('huawei') ||
        m.contains('honor') ||
        m.contains('xiaomi') ||
        m.contains('redmi') ||
        m.contains('poco') ||
        m.contains('oppo') ||
        m.contains('realme') ||
        m.contains('oneplus') ||
        m.contains('vivo') ||
        m.contains('iqoo');
  }

  static String _batteryTipFor(String manufacturer) {
    final m = manufacturer.toLowerCase();
    if (m.contains('huawei') || m.contains('honor')) {
      return 'Turn OFF "Manage automatically" and keep all 3 toggles ON.';
    }
    if (m.contains('xiaomi') || m.contains('redmi') || m.contains('poco')) {
      return 'Turn ON "Autostart" and set Battery Saver to "No restrictions".';
    }
    if (m.contains('oppo') || m.contains('realme') || m.contains('oneplus')) {
      return 'Turn ON "Auto-launch" and "Allow background activity".';
    }
    if (m.contains('samsung')) {
      return 'Set Siyaj Battery usage to "Unrestricted".';
    }
    if (m.contains('vivo') || m.contains('iqoo')) {
      return 'Enable "Autostart" and high background power allowance.';
    }
    return 'Set Battery Optimization to "Unrestricted" for Siyaj.';
  }

  static (IconData, String) _pinStepFor(String manufacturer) {
    final m = manufacturer.toLowerCase();
    if (m.contains('huawei') || m.contains('honor')) {
      return (Icons.swipe_down_rounded, 'Pull Siyaj down');
    }
    if (m.contains('xiaomi') || m.contains('redmi') || m.contains('poco')) {
      return (Icons.touch_app_rounded, 'Hold Siyaj card');
    }
    return (Icons.more_vert_rounded, 'Tap ⋮ on card');
  }

  @override
  Widget build(BuildContext context) {
    final showPinGuide = supportsRecentAppsPinning(oemManufacturer);
    final pinStep = _pinStepFor(oemManufacturer);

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
            const Text(
              'Keep Siyaj Running',
              style: TextStyle(
                fontSize: 20,
                fontWeight: FontWeight.bold,
                color: NightGuardColors.textPrimary,
              ),
            ),
            const SizedBox(height: 6),
            Text(
              'Quick steps so $oemManufacturer does not pause background protection.',
              style: const TextStyle(
                fontSize: 13,
                color: NightGuardColors.textSecondary,
              ),
            ),
            const SizedBox(height: 16),
            SurfaceCard(
              padding: const EdgeInsets.all(16),
              borderRadius: 18,
              backgroundColor: NightGuardColors.canvas,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text(
                    '1. Allow Background Running',
                    style: TextStyle(
                      fontSize: 14.5,
                      fontWeight: FontWeight.w700,
                      color: NightGuardColors.textPrimary,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Text(
                    _batteryTipFor(oemManufacturer),
                    style: const TextStyle(
                      fontSize: 13,
                      color: NightGuardColors.textSecondary,
                      height: 1.35,
                    ),
                  ),
                  if (onOpenBatterySettings != null) ...[
                    const SizedBox(height: 12),
                    FilledButton.icon(
                      onPressed: onOpenBatterySettings,
                      icon: const Icon(Icons.battery_saver_rounded, size: 18),
                      label: Text('Open $oemManufacturer Battery Settings'),
                      style: FilledButton.styleFrom(
                        backgroundColor: NightGuardColors.indigo,
                        padding: const EdgeInsets.symmetric(vertical: 12),
                      ),
                    ),
                  ],
                ],
              ),
            ),
            if (showPinGuide) ...[
              const SizedBox(height: 14),
              SurfaceCard(
                padding: const EdgeInsets.all(16),
                borderRadius: 18,
                backgroundColor: NightGuardColors.canvas,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const Text(
                      '2. Lock Siyaj in Recent Apps',
                      style: TextStyle(
                        fontSize: 14.5,
                        fontWeight: FontWeight.w700,
                        color: NightGuardColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 14),
                    Row(
                      children: [
                        const Expanded(
                          child: _PinVisualStep(
                            stepNumber: '1',
                            icon: Icons.view_carousel_outlined,
                            label: 'Open Recents',
                          ),
                        ),
                        const Padding(
                          padding: EdgeInsets.symmetric(horizontal: 4),
                          child: Icon(
                            Icons.arrow_forward_rounded,
                            size: 16,
                            color: NightGuardColors.textMuted,
                          ),
                        ),
                        Expanded(
                          child: _PinVisualStep(
                            stepNumber: '2',
                            icon: pinStep.$1,
                            label: pinStep.$2,
                          ),
                        ),
                        const Padding(
                          padding: EdgeInsets.symmetric(horizontal: 4),
                          child: Icon(
                            Icons.arrow_forward_rounded,
                            size: 16,
                            color: NightGuardColors.textMuted,
                          ),
                        ),
                        const Expanded(
                          child: _PinVisualStep(
                            stepNumber: '3',
                            icon: Icons.lock_rounded,
                            label: 'Lock icon',
                            accent: NightGuardColors.emerald,
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ],
            const SizedBox(height: 16),
            OutlinedButton(
              onPressed: () => Navigator.pop(context),
              style: OutlinedButton.styleFrom(
                foregroundColor: NightGuardColors.textPrimary,
                side: const BorderSide(color: NightGuardColors.border),
                padding: const EdgeInsets.symmetric(vertical: 13),
              ),
              child: const Text('Got It'),
            ),
          ],
        ),
      ),
    );
  }
}

class _PinVisualStep extends StatelessWidget {
  final String stepNumber;
  final IconData icon;
  final String label;
  final Color? accent;

  const _PinVisualStep({
    required this.stepNumber,
    required this.icon,
    required this.label,
    this.accent,
  });

  @override
  Widget build(BuildContext context) {
    final color = accent ?? NightGuardColors.indigoSoft;
    return Column(
      children: [
        Container(
          width: 44,
          height: 44,
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.14),
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: color.withValues(alpha: 0.35)),
          ),
          child: Icon(icon, size: 22, color: color),
        ),
        const SizedBox(height: 8),
        Text(
          label,
          textAlign: TextAlign.center,
          style: const TextStyle(
            fontSize: 11.5,
            fontWeight: FontWeight.w600,
            color: NightGuardColors.textPrimary,
            height: 1.25,
          ),
        ),
      ],
    );
  }
}
