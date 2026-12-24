import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../domain/entities/detox_permission.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import '../../../cubit/screen_guard_cubit.dart';
import 'background_reliability_sheet.dart';
import 'permission_tile.dart';

/// Interactive modal sheet guiding the user through required Android permissions.
class PermissionsBottomSheet extends StatelessWidget {
  const PermissionsBottomSheet({super.key});

  static Future<void> show(BuildContext context) {
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) => const PermissionsBottomSheet(),
    );
  }

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final status = state.status;
        final grantedCount = status.grantedPermissionsCount;
        final totalCount = status.totalPermissionsCount;
        final cubit = context.read<DetoxCubit>();

        return SafeArea(
          child: Padding(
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
                        'Protection Setup',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.bold,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                    ),
                    StatusPill(
                      label: '$grantedCount/$totalCount Ready',
                      color: status.allPermissionsGranted
                          ? NightGuardColors.emerald
                          : NightGuardColors.amber,
                      letterSpacing: 0.9,
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                const Text(
                  'Grant these system permissions so Siyaj stays active and tamper-resistant.',
                  style: TextStyle(
                    fontSize: 13,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
                const SizedBox(height: 16),
                Flexible(
                  child: ListView.separated(
                    shrinkWrap: true,
                    itemCount: DetoxPermission.values.length,
                    separatorBuilder: (_, _) => const SizedBox(height: 10),
                    itemBuilder: (_, index) {
                      final permission = DetoxPermission.values[index];
                      return PermissionTile(
                        permission: permission,
                        isGranted: status.isGranted(permission),
                        onRequest: () => cubit.requestPermission(permission),
                      );
                    },
                  ),
                ),
                const SizedBox(height: 12),
                Builder(
                  builder: (ctx) {
                    ScreenGuardCubit? guardCubit;
                    try {
                      guardCubit = BlocProvider.of<ScreenGuardCubit>(
                        ctx,
                        listen: false,
                      );
                    } catch (_) {
                      guardCubit = null;
                    }
                    final oemName =
                        guardCubit?.state.status.oemManufacturer ?? 'Android';
                    return OutlinedButton.icon(
                      onPressed: () {
                        Navigator.pop(ctx);
                        BackgroundReliabilitySheet.show(
                          context,
                          oemManufacturer: oemName,
                          onOpenBatterySettings:
                              guardCubit?.openOemBatterySettings,
                        );
                      },
                      icon: const Icon(Icons.battery_saver_rounded, size: 18),
                      label: Text(
                        guardCubit != null
                            ? 'Keep Siyaj Running ($oemName)'
                            : 'Keep Siyaj Running',
                      ),
                      style: OutlinedButton.styleFrom(
                        foregroundColor: NightGuardColors.gold,
                        side: BorderSide(
                          color: NightGuardColors.gold.withValues(alpha: 0.45),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 13),
                      ),
                    );
                  },
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}
