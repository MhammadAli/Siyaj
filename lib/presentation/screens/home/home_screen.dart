import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../core/widgets/siyaj_fence_icon.dart';
import '../../../core/widgets/status_pill.dart';
import '../../../core/widgets/surface_card.dart';
import '../../../domain/entities/content_category.dart';
import '../../../domain/entities/detox_permission.dart';
import '../../../domain/entities/detox_status.dart';
import '../../../domain/entities/screen_guard_status.dart';
import '../../../domain/entities/social_feed_feature.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import '../../cubit/screen_guard_cubit.dart';
import '../onboarding/onboarding_screen.dart';
import '../schedule/schedule_screen.dart';
import 'widgets/ai_screen_guard_card.dart';
import 'widgets/block_insights_bottom_sheet.dart';
import 'widgets/content_filters_card.dart';
import 'widgets/custom_rules_card.dart';
import 'widgets/detox_status_header.dart';
import 'widgets/empty_schedule_card.dart';
import 'widgets/pending_timers_strip.dart';
import 'widgets/permissions_bottom_sheet.dart';
import 'widgets/prevent_uninstall_card.dart';
import 'widgets/protection_health_banner.dart';
import 'widgets/quick_lock_bottom_sheet.dart';
import 'widgets/scheduled_session_card.dart';
import 'widgets/social_feed_filters_card.dart';

/// Main 3-tab dashboard: Dashboard, Shields, and Focus.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _selectedTab = 0;
  bool _onboardingPrompted = false;

  ScreenGuardCubit? _maybeReadGuardCubit(BuildContext context, {bool listen = false}) {
    try {
      return BlocProvider.of<ScreenGuardCubit>(context, listen: listen);
    } catch (_) {
      return null;
    }
  }

  void _openScheduleScreen(BuildContext context) {
    Navigator.push(
      context,
      MaterialPageRoute<void>(builder: (_) => const ScheduleScreen()),
    );
  }

  Future<void> _handleQuickLock(
    BuildContext context,
    DetoxState state, {
    int? presetMinutes,
  }) async {
    if (!state.status.isGranted(DetoxPermission.overlay)) {
      await PermissionsBottomSheet.show(context);
      return;
    }

    int? selectedMinutes = presetMinutes;
    if (selectedMinutes == null) {
      selectedMinutes = await QuickLockBottomSheet.show(context);
      if (selectedMinutes == null || !context.mounted) return;
    } else {
      final confirmed = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          backgroundColor: NightGuardColors.surface,
          title: Text('Lock Screen for $selectedMinutes Minutes?'),
          content: Text(
            'Your device will lock down immediately for $selectedMinutes minutes and cannot be unlocked early.',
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
      if (confirmed != true || !context.mounted) return;
    }

    await context.read<DetoxCubit>().startQuickFocus(selectedMinutes);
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

  Future<void> _refreshAll(BuildContext context) async {
    await context.read<DetoxCubit>().refresh();
    if (context.mounted) {
      final guardCubit = _maybeReadGuardCubit(context);
      if (guardCubit != null) {
        await guardCubit.refresh();
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final guardCubit = _maybeReadGuardCubit(context, listen: true);
    final guardStatus = guardCubit?.state.status;

    return BlocConsumer<DetoxCubit, DetoxState>(
      listener: (context, state) => _maybePromptOnboarding(state),
      builder: (context, state) {
        _maybePromptOnboarding(state);
        final status = state.status;
        final schedule = status.schedule;
        final isHealthDegraded =
            !status.allPermissionsGranted ||
            (guardStatus != null &&
                !guardStatus.isRunning &&
                guardStatus.wasInterrupted);
        final showFab =
            !state.isLoading &&
            !schedule.isActive &&
            (_selectedTab == 0 || _selectedTab == 2);

        return Scaffold(
          appBar: AppBar(
            title: _AppBarTitle(isActive: schedule.isActive),
            actions: [
              if (!state.isLoading)
                Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: IconButton(
                    tooltip: 'Protection Health',
                    onPressed: () => PermissionsBottomSheet.show(context),
                    icon: Stack(
                      clipBehavior: Clip.none,
                      children: [
                        Icon(
                          isHealthDegraded
                              ? Icons.shield_outlined
                              : Icons.verified_user_rounded,
                          color: isHealthDegraded
                              ? NightGuardColors.amber
                              : NightGuardColors.emerald,
                        ),
                        if (isHealthDegraded)
                          Positioned(
                            right: -2,
                            top: -2,
                            child: Container(
                              width: 9,
                              height: 9,
                              decoration: const BoxDecoration(
                                color: NightGuardColors.amber,
                                shape: BoxShape.circle,
                              ),
                            ),
                          ),
                      ],
                    ),
                  ),
                ),
            ],
          ),
          floatingActionButton: showFab
              ? FloatingActionButton.extended(
                  onPressed: state.isSubmitting
                      ? null
                      : () => _handleQuickLock(context, state),
                  backgroundColor: NightGuardColors.indigo,
                  foregroundColor: NightGuardColors.textPrimary,
                  icon: const Icon(Icons.lock_clock_rounded),
                  label: const Text(
                    'Lock Now',
                    style: TextStyle(fontWeight: FontWeight.w700),
                  ),
                )
              : null,
          bottomNavigationBar: NavigationBar(
            selectedIndex: _selectedTab,
            onDestinationSelected: (idx) => setState(() => _selectedTab = idx),
            destinations: const [
              NavigationDestination(
                icon: Icon(Icons.dashboard_outlined),
                selectedIcon: Icon(Icons.dashboard_rounded),
                label: 'Dashboard',
              ),
              NavigationDestination(
                icon: Icon(Icons.shield_outlined),
                selectedIcon: Icon(Icons.shield_rounded),
                label: 'Shields',
              ),
              NavigationDestination(
                icon: Icon(Icons.lock_clock_outlined),
                selectedIcon: Icon(Icons.lock_clock_rounded),
                label: 'Focus',
              ),
            ],
          ),
          body: state.isLoading
              ? const Center(child: CircularProgressIndicator())
              : SafeArea(
                  child: RefreshIndicator(
                    onRefresh: () => _refreshAll(context),
                    color: NightGuardColors.gold,
                    backgroundColor: NightGuardColors.surface,
                    child: SingleChildScrollView(
                      key: PageStorageKey<String>('home_tab_$_selectedTab'),
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: const EdgeInsets.fromLTRB(20, 8, 20, 96),
                      child: switch (_selectedTab) {
                        0 => _buildDashboardTab(
                          context,
                          state,
                          status,
                          guardStatus,
                        ),
                        1 => _buildShieldsTab(context, state, status),
                        _ => _buildFocusTab(context, state, status),
                      },
                    ),
                  ),
                ),
        );
      },
    );
  }

  Widget _buildDashboardTab(
    BuildContext context,
    DetoxState state,
    DetoxStatus status,
    ScreenGuardStatus? guardStatus,
  ) {
    final schedule = status.schedule;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const ProtectionHealthBanner(),
        const PendingTimersStrip(),
        if (state.errorMessage != null) ...[
          InfoBanner(
            message: state.errorMessage!,
            icon: Icons.error_outline_rounded,
            accentColor: NightGuardColors.crimson,
            isAlert: true,
          ),
          const SizedBox(height: 16),
        ],
        DetoxStatusHeader(
          isActive: schedule.isActive,
          allPermissionsGranted: status.allPermissionsGranted,
          todayBlocksCount: status.todayBlocksCount,
          totalBlocksCount: status.totalBlocksCount,
          cleanStreakDays: status.cleanStreakDays,
          onShieldTap: () => PermissionsBottomSheet.show(context),
          onInsightsTap: () => BlockInsightsBottomSheet.show(
            context,
            insights: status.insights,
            cleanStreakDays: status.cleanStreakDays,
            isScheduleActive: schedule.isActive,
          ),
        ),
        const SizedBox(height: 24),
        if (schedule.isScheduled)
          ScheduledSessionCard(
            schedule: schedule,
            windows: status.scheduleWindows,
            onEdit: () => _openScheduleScreen(context),
          )
        else
          EmptyScheduleCard(onConfigure: () => _openScheduleScreen(context)),
        const SizedBox(height: 16),
        _ActiveShieldsOverviewCard(
          status: status,
          guardStatus: guardStatus,
          onTap: () => setState(() => _selectedTab = 1),
        ),
      ],
    );
  }

  Widget _buildShieldsTab(
    BuildContext context,
    DetoxState state,
    DetoxStatus status,
  ) {
    final schedule = status.schedule;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (state.errorMessage != null) ...[
          InfoBanner(
            message: state.errorMessage!,
            icon: Icons.error_outline_rounded,
            accentColor: NightGuardColors.crimson,
            isAlert: true,
          ),
          const SizedBox(height: 16),
        ],
        ContentFiltersCard(
          enabledCategories: status.enabledCategories,
          categoryDisableUnlockAtMillis: status.categoryDisableUnlockAtMillis,
          isLocked: schedule.isActive,
          onToggle: (category, enabled) =>
              context.read<DetoxCubit>().toggleCategory(category, enabled),
          onCancelDisable: (category) =>
              context.read<DetoxCubit>().cancelCategoryDisable(category),
        ),
        const SizedBox(height: 16),
        const SocialFeedFiltersCard(),
        const SizedBox(height: 16),
        const AiScreenGuardCard(),
        const SizedBox(height: 16),
        const PreventUninstallCard(),
        const SizedBox(height: 16),
        const CustomRulesCard(),
      ],
    );
  }

  Widget _buildFocusTab(
    BuildContext context,
    DetoxState state,
    DetoxStatus status,
  ) {
    final schedule = status.schedule;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (state.errorMessage != null) ...[
          InfoBanner(
            message: state.errorMessage!,
            icon: Icons.error_outline_rounded,
            accentColor: NightGuardColors.crimson,
            isAlert: true,
          ),
          const SizedBox(height: 16),
        ],
        if (!schedule.isActive) ...[
          SurfaceCard(
            padding: const EdgeInsets.all(20),
            borderRadius: 24,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Row(
                  children: [
                    Icon(
                      Icons.bolt_rounded,
                      size: 18,
                      color: NightGuardColors.gold,
                    ),
                    SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        'Quick Focus Presets',
                        style: TextStyle(
                          fontSize: 15,
                          fontWeight: FontWeight.w700,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                const Text(
                  'Start an immediate lock session with one tap.',
                  style: TextStyle(
                    fontSize: 12.5,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
                const SizedBox(height: 14),
                Row(
                  children: [
                    for (var i = 0; i < QuickLockBottomSheet.presets.length; i++) ...[
                      if (i > 0) const SizedBox(width: 10),
                      Expanded(
                        child: OutlinedButton(
                          onPressed: state.isSubmitting
                              ? null
                              : () => _handleQuickLock(
                                  context,
                                  state,
                                  presetMinutes:
                                      QuickLockBottomSheet.presets[i],
                                ),
                          style: OutlinedButton.styleFrom(
                            foregroundColor: NightGuardColors.textPrimary,
                            side: const BorderSide(
                              color: NightGuardColors.border,
                            ),
                            padding: const EdgeInsets.symmetric(vertical: 12),
                          ),
                          child: Text(
                            '${QuickLockBottomSheet.presets[i]}m',
                            style: const TextStyle(fontWeight: FontWeight.w700),
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
        ],
        if (schedule.isScheduled)
          ScheduledSessionCard(
            schedule: schedule,
            windows: status.scheduleWindows,
            onEdit: () => _openScheduleScreen(context),
          )
        else
          EmptyScheduleCard(onConfigure: () => _openScheduleScreen(context)),
        const SizedBox(height: 16),
        const InfoBanner(
          message:
              'Phone, Contacts & Clock remain accessible during Detox and cool-down locks.',
          icon: Icons.phone_in_talk_rounded,
          accentColor: NightGuardColors.indigoSoft,
        ),
      ],
    );
  }
}

class _ActiveShieldsOverviewCard extends StatelessWidget {
  final DetoxStatus status;
  final ScreenGuardStatus? guardStatus;
  final VoidCallback onTap;

  const _ActiveShieldsOverviewCard({
    required this.status,
    required this.guardStatus,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final contentActive = ContentCategory.values
        .where((c) => status.isCategoryEnabled(c))
        .length;
    final socialActive = status.enabledSocialFeaturesCount;
    final aiActive = guardStatus?.isRunning ?? false;
    final preventActive = status.isPreventUninstallEnabled;

    return SurfaceCard(
      onTap: onTap,
      padding: const EdgeInsets.all(18),
      borderRadius: 22,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const Row(
            children: [
              Icon(
                Icons.shield_rounded,
                size: 18,
                color: NightGuardColors.indigoSoft,
              ),
              SizedBox(width: 8),
              Expanded(
                child: Text(
                  'Active Shields',
                  style: TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w700,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
              ),
              Icon(
                Icons.chevron_right_rounded,
                color: NightGuardColors.textMuted,
              ),
            ],
          ),
          const SizedBox(height: 12),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              StatusPill(
                label: 'Filters $contentActive/${ContentCategory.values.length}',
                color: NightGuardColors.emerald,
                letterSpacing: 0.2,
              ),
              StatusPill(
                label: 'Social $socialActive/${SocialFeedFeature.values.length}',
                color: socialActive > 0
                    ? NightGuardColors.emerald
                    : NightGuardColors.textMuted,
                letterSpacing: 0.2,
              ),
              if (guardStatus != null)
                StatusPill(
                  label: aiActive ? 'AI Guard On' : 'AI Guard Off',
                  color: aiActive
                      ? NightGuardColors.emerald
                      : NightGuardColors.textMuted,
                  letterSpacing: 0.2,
                ),
              StatusPill(
                label: preventActive ? 'Uninstall Lock On' : 'Uninstall Lock Off',
                color: preventActive
                    ? NightGuardColors.emerald
                    : NightGuardColors.textMuted,
                letterSpacing: 0.2,
              ),
            ],
          ),
        ],
      ),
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
          child: Center(
            child: SiyajFenceIcon(
              size: 22,
              color: isActive
                  ? NightGuardColors.textPrimary
                  : NightGuardColors.gold,
              accentColor: NightGuardColors.gold,
              showMoon: false,
              showLock: isActive,
            ),
          ),
        ),
        const SizedBox(width: 12),
        const Text(
          'Siyaj',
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
