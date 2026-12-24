import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../core/widgets/status_pill.dart';
import '../../../core/widgets/surface_card.dart';
import '../../../domain/entities/detox_permission.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import '../home/widgets/permission_tile.dart';
import '../schedule/schedule_screen.dart';

/// Clean 2-step guided onboarding: Permissions -> Ready.
class OnboardingScreen extends StatefulWidget {
  const OnboardingScreen({super.key});

  @override
  State<OnboardingScreen> createState() => _OnboardingScreenState();
}

class _OnboardingScreenState extends State<OnboardingScreen> {
  int _stepIndex = 0;

  Future<void> _finish({bool openSchedule = false}) async {
    await context.read<DetoxCubit>().completeOnboarding();
    if (!mounted) return;
    Navigator.pop(context);
    if (openSchedule) {
      Navigator.push(
        context,
        MaterialPageRoute<void>(builder: (_) => const ScheduleScreen()),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Guided Setup',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
        actions: [
          TextButton(
            onPressed: () => _finish(),
            child: const Text('Skip'),
          ),
        ],
      ),
      body: BlocBuilder<DetoxCubit, DetoxState>(
        builder: (context, state) {
          final status = state.status;
          final cubit = context.read<DetoxCubit>();

          return SafeArea(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Row(
                    children: [
                      _StepDot(
                        index: 0,
                        current: _stepIndex,
                        label: 'Permissions',
                      ),
                      const Expanded(child: Divider(indent: 12, endIndent: 12)),
                      _StepDot(
                        index: 1,
                        current: _stepIndex,
                        label: 'Ready',
                      ),
                    ],
                  ),
                  const SizedBox(height: 18),
                  Expanded(
                    child: SingleChildScrollView(
                      child: switch (_stepIndex) {
                        0 => Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Row(
                              children: [
                                const Expanded(
                                  child: Text(
                                    '1. Core Android Permissions',
                                    style: TextStyle(
                                      fontSize: 19,
                                      fontWeight: FontWeight.w800,
                                      color: NightGuardColors.textPrimary,
                                    ),
                                  ),
                                ),
                                StatusPill(
                                  label:
                                      '${status.grantedPermissionsCount}/${status.totalPermissionsCount}',
                                  color: status.allPermissionsGranted
                                      ? NightGuardColors.emerald
                                      : NightGuardColors.amber,
                                ),
                              ],
                            ),
                            const SizedBox(height: 6),
                            const Text(
                              'Grant these permissions so Siyaj can block restricted websites, guard against tampering, and enforce detox schedules.',
                              style: TextStyle(
                                fontSize: 13,
                                color: NightGuardColors.textSecondary,
                                height: 1.4,
                              ),
                            ),
                            const SizedBox(height: 14),
                            for (var i = 0; i < DetoxPermission.values.length; i++) ...[
                              if (i > 0) const SizedBox(height: 10),
                              PermissionTile(
                                permission: DetoxPermission.values[i],
                                isGranted: status.isGranted(
                                  DetoxPermission.values[i],
                                ),
                                onRequest: () => cubit.requestPermission(
                                  DetoxPermission.values[i],
                                ),
                              ),
                            ],
                          ],
                        ),
                        _ => Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            const Text(
                              '2. Ready to Protect',
                              style: TextStyle(
                                fontSize: 19,
                                fontWeight: FontWeight.w800,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            const SizedBox(height: 12),
                            InfoBanner(
                              message: status.allPermissionsGranted
                                  ? 'All core permissions are granted. Siyaj is ready!'
                                  : '${status.missingPermissionsCount} permission(s) still pending — you can grant them anytime from Protection Setup.',
                              accentColor: status.allPermissionsGranted
                                  ? NightGuardColors.emerald
                                  : NightGuardColors.amber,
                              isAlert: !status.allPermissionsGranted,
                            ),
                            const SizedBox(height: 14),
                            SurfaceCard(
                              padding: const EdgeInsets.all(16),
                              borderRadius: 18,
                              backgroundColor: NightGuardColors.canvas,
                              child: const Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    'What you can configure next:',
                                    style: TextStyle(
                                      fontWeight: FontWeight.w700,
                                      fontSize: 14.5,
                                      color: NightGuardColors.textPrimary,
                                    ),
                                  ),
                                  SizedBox(height: 8),
                                  Text(
                                    '• Flexible Detox Windows & Quick Focus locks\n'
                                    '• On-device AI Screen Guard for images & videos\n'
                                    '• Custom Apps, Words/Phrases & Domain rules',
                                    style: TextStyle(
                                      fontSize: 13,
                                      color: NightGuardColors.textSecondary,
                                      height: 1.5,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ],
                        ),
                      },
                    ),
                  ),
                  const SizedBox(height: 16),
                  Row(
                    children: [
                      if (_stepIndex > 0) ...[
                        Expanded(
                          child: OutlinedButton(
                            onPressed: () {
                              setState(() => _stepIndex--);
                            },
                            style: OutlinedButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 14),
                            ),
                            child: const Text('Back'),
                          ),
                        ),
                        const SizedBox(width: 12),
                      ],
                      if (_stepIndex < 1)
                        Expanded(
                          flex: 2,
                          child: FilledButton(
                            onPressed: () {
                              setState(() => _stepIndex++);
                            },
                            style: FilledButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 14),
                            ),
                            child: const Text('Continue'),
                          ),
                        )
                      else ...[
                        Expanded(
                          child: OutlinedButton(
                            onPressed: () => _finish(openSchedule: true),
                            style: OutlinedButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 14),
                            ),
                            child: const Text('Set Schedule'),
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: FilledButton(
                            onPressed: () => _finish(),
                            style: FilledButton.styleFrom(
                              padding: const EdgeInsets.symmetric(vertical: 14),
                            ),
                            child: const Text('Finish'),
                          ),
                        ),
                      ],
                    ],
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }
}

class _StepDot extends StatelessWidget {
  final int index;
  final int current;
  final String label;

  const _StepDot({
    required this.index,
    required this.current,
    required this.label,
  });

  @override
  Widget build(BuildContext context) {
    final active = index == current;
    final done = index < current;
    final color = done
        ? NightGuardColors.emerald
        : active
        ? NightGuardColors.indigoSoft
        : NightGuardColors.textMuted;

    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        CircleAvatar(
          radius: 12,
          backgroundColor: color.withValues(alpha: 0.2),
          child: Text(
            '${index + 1}',
            style: TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w700,
              color: color,
            ),
          ),
        ),
        const SizedBox(width: 6),
        Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: active ? FontWeight.w700 : FontWeight.w500,
            color: active
                ? NightGuardColors.textPrimary
                : NightGuardColors.textSecondary,
          ),
        ),
      ],
    );
  }
}
