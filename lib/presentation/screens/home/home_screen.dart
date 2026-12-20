import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../domain/entities/detox_permission.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import '../../cubit/screen_guard_cubit.dart';
import '../onboarding/onboarding_screen.dart';
import '../schedule/schedule_screen.dart';
import 'widgets/ai_screen_guard_card.dart';
import 'widgets/content_filters_card.dart';
import 'widgets/custom_rules_card.dart';
import 'widgets/detox_status_header.dart';
import 'widgets/empty_schedule_card.dart';
import 'widgets/permissions_bottom_sheet.dart';
import 'widgets/prevent_uninstall_card.dart';
import 'widgets/protection_setup_banner.dart';
import 'widgets/scheduled_session_card.dart';
import 'widgets/social_feed_filters_card.dart';

/// Main dashboard displaying permission readiness, insights, and detox controls.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  bool _onboardingPrompted = false;

  void _openScheduleScreen(BuildContext context) {
    Navigator.push(
      context,
      MaterialPageRoute<void>(builder: (_) => const ScheduleScreen()),
    );
  }

  Future<void> _handleLockNowTap(BuildContext context, DetoxState state) async {
    if (!state.status.isGranted(DetoxPermission.overlay)) {
      await PermissionsBottomSheet.show(context);
      return;
    }

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: const Text('Lock Screen for 5 Minutes?'),
        content: const Text(
          'Your device will lock down immediately for 5 minutes and cannot be unlocked early.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Lock Now'),
          ),
        ],
      ),
    );
    if (confirmed == true && context.mounted) {
      await context.read<DetoxCubit>().startQuickFocus(5);
    }
  }

  void _maybePromptOnboarding(DetoxState state) {
    if (_onboardingPrompted || state.isLoading) return;
    if (!state.status.isOnboardingCompleted &&
        !state.status.allPermissionsGranted) {
      _onboardingPrompted = true;
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (!mounted) return;
        Navigator.push(
          context,
          MaterialPageRoute<void>(builder: (_) => const OnboardingScreen()),
        );
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return BlocConsumer<DetoxCubit, DetoxState>(
      listener: (context, state) => _maybePromptOnboarding(state),
      builder: (context, state) {
        _maybePromptOnboarding(state);
        final status = state.status;
        final schedule = status.schedule;

        return Scaffold(
          appBar: AppBar(
            title: _AppBarTitle(isActive: schedule.isActive),
            actions: [
              if (!state.isLoading && !schedule.isActive)
                Padding(
                  padding: const EdgeInsets.only(right: 12),
                  child: TextButton.icon(
                    onPressed: () => _openScheduleScreen(context),
                    icon: const Icon(Icons.tune_rounded, size: 18),
                    label: const Text('Schedule'),
                    style: TextButton.styleFrom(
                      foregroundColor: NightGuardColors.textPrimary,
                      backgroundColor: NightGuardColors.surface,
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 8,
                      ),
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(12),
                        side: const BorderSide(color: NightGuardColors.border),
                      ),
                    ),
                  ),
                ),
            ],
          ),
          floatingActionButton: (!state.isLoading && !schedule.isActive)
              ? FloatingActionButton.extended(
                  onPressed: state.isSubmitting
                      ? null
                      : () => _handleLockNowTap(context, state),
                  backgroundColor: NightGuardColors.indigo,
                  foregroundColor: NightGuardColors.textPrimary,
                  icon: const Icon(Icons.lock_clock_rounded),
                  label: const Text(
                    'Lock Now (5m)',
                    style: TextStyle(fontWeight: FontWeight.w700),
                  ),
                )
              : null,
          body: state.isLoading
              ? const Center(child: CircularProgressIndicator())
              : SafeArea(
                  child: RefreshIndicator(
                    onRefresh: () async {
                      await context.read<DetoxCubit>().refresh();
                      if (context.mounted) {
                        try {
                          await BlocProvider.of<ScreenGuardCubit>(
                            context,
                            listen: false,
                          ).refresh();
                        } catch (_) {
                          // ScreenGuardCubit is optional in isolated widget tests.
                        }
                      }
                    },
                    color: NightGuardColors.gold,
                    backgroundColor: NightGuardColors.surface,
                    child: LayoutBuilder(
                      builder: (context, constraints) {
                        return SingleChildScrollView(
                          physics: const AlwaysScrollableScrollPhysics(),
                          padding: const EdgeInsets.fromLTRB(20, 8, 20, 96),
                          child: ConstrainedBox(
                            constraints: BoxConstraints(
                              minHeight: constraints.maxHeight - 32,
                            ),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              mainAxisAlignment: !status.allPermissionsGranted
                                  ? MainAxisAlignment.spaceBetween
                                  : MainAxisAlignment.center,
                              children: [
                                if (!status.allPermissionsGranted) ...[
                                  ProtectionSetupBanner(
                                    grantedCount:
                                        status.grantedPermissionsCount,
                                    totalCount: status.totalPermissionsCount,
                                    onTap: () =>
                                        PermissionsBottomSheet.show(context),
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                if (state.errorMessage != null) ...[
                                  InfoBanner(
                                    message: state.errorMessage!,
                                    icon: Icons.error_outline_rounded,
                                    accentColor: NightGuardColors.crimson,
                                    isAlert: true,
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                DetoxStatusHeader(
                                  isActive: schedule.isActive,
                                  allPermissionsGranted:
                                      status.allPermissionsGranted,
                                  todayBlocksCount: status.todayBlocksCount,
                                  totalBlocksCount: status.totalBlocksCount,
                                ),
                                const SizedBox(height: 28),
                                if (schedule.isScheduled)
                                  ScheduledSessionCard(
                                    schedule: schedule,
                                    windows: status.scheduleWindows,
                                    onEdit: () => _openScheduleScreen(context),
                                  )
                                else
                                  EmptyScheduleCard(
                                    onConfigure: () =>
                                        _openScheduleScreen(context),
                                  ),
                                const SizedBox(height: 20),
                                ContentFiltersCard(
                                  enabledCategories: status.enabledCategories,
                                  categoryDisableUnlockAtMillis:
                                      status.categoryDisableUnlockAtMillis,
                                  isLocked: schedule.isActive,
                                  onToggle: (category, enabled) => context
                                      .read<DetoxCubit>()
                                      .toggleCategory(category, enabled),
                                  onCancelDisable: (category) => context
                                      .read<DetoxCubit>()
                                      .cancelCategoryDisable(category),
                                ),
                                const SizedBox(height: 16),
                                const SocialFeedFiltersCard(),
                                const SizedBox(height: 16),
                                const AiScreenGuardCard(),
                                const SizedBox(height: 16),
                                const PreventUninstallCard(),
                                const SizedBox(height: 16),
                                const CustomRulesCard(),
                                const SizedBox(height: 16),
                              ],
                            ),
                          ),
                        );
                      },
                    ),
                  ),
                ),
        );
      },
    );
  }
}

class _AppBarTitle extends StatelessWidget {
  final bool isActive;

  const _AppBarTitle({required this.isActive});

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Container(
          width: 36,
          height: 36,
          decoration: BoxDecoration(
            gradient: LinearGradient(
              colors: isActive
                  ? [NightGuardColors.crimson, const Color(0xFF991B1B)]
                  : [NightGuardColors.indigo, const Color(0xFF312E81)],
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
            ),
            borderRadius: BorderRadius.circular(11),
            border: Border.all(
              color: isActive
                  ? NightGuardColors.crimson.withValues(alpha: 0.5)
                  : NightGuardColors.gold.withValues(alpha: 0.35),
            ),
          ),
          child: Icon(
            isActive ? Icons.lock_rounded : Icons.nightlight_round,
            size: 19,
            color: isActive
                ? NightGuardColors.textPrimary
                : NightGuardColors.gold,
          ),
        ),
        const SizedBox(width: 12),
        const Text(
          'Night Guard',
          style: TextStyle(
            fontWeight: FontWeight.w700,
            fontSize: 20,
            letterSpacing: -0.3,
          ),
        ),
      ],
    );
  }
}
