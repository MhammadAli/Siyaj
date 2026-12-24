import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/core/widgets/siyaj_fence_icon.dart';
import 'package:night_guard2/domain/entities/block_insights.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/detox_schedule.dart';
import 'package:night_guard2/domain/entities/detox_schedule_window.dart';
import 'package:night_guard2/domain/entities/detox_status.dart';
import 'package:night_guard2/domain/entities/installed_app.dart';
import 'package:night_guard2/domain/entities/screen_guard_status.dart';
import 'package:night_guard2/domain/entities/social_feed_feature.dart';
import 'package:night_guard2/domain/repositories/detox_repository.dart';
import 'package:night_guard2/domain/repositories/screen_guard_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/cancel_screen_guard_disable.dart';
import 'package:night_guard2/domain/usecases/get_detox_status.dart';
import 'package:night_guard2/domain/usecases/get_screen_guard_status.dart';
import 'package:night_guard2/domain/usecases/open_oem_battery_settings.dart';
import 'package:night_guard2/domain/usecases/request_detox_permission.dart';
import 'package:night_guard2/domain/usecases/save_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/set_screen_guard_strict_mode.dart';
import 'package:night_guard2/domain/usecases/start_screen_guard.dart';
import 'package:night_guard2/domain/usecases/stop_screen_guard.dart';
import 'package:night_guard2/domain/usecases/toggle_content_category.dart';
import 'package:night_guard2/domain/usecases/watch_detox_events.dart';
import 'package:night_guard2/presentation/cubit/detox_cubit.dart';
import 'package:night_guard2/presentation/cubit/screen_guard_cubit.dart';
import 'package:night_guard2/presentation/screens/home/home_screen.dart';
import 'package:night_guard2/presentation/screens/home/widgets/background_reliability_sheet.dart';
import 'package:night_guard2/presentation/screens/onboarding/onboarding_screen.dart';

class _StubDetoxRepository implements DetoxRepository {
  DetoxStatus status;
  int? quickFocusMinutesStarted;

  _StubDetoxRepository(this.status);

  @override
  Future<void> cancelSchedule() async {}

  @override
  Future<DetoxStatus> getStatus() async => status;

  @override
  Future<void> requestPermission(DetoxPermission permission) async {}

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {}

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {
    if (enabled) {
      final updated = Set<ContentCategory>.from(status.enabledCategories)
        ..add(category);
      final cooldowns = Map<ContentCategory, int>.from(
        status.categoryDisableUnlockAtMillis,
      )..remove(category);
      status = status.copyWith(
        enabledCategories: updated,
        categoryDisableUnlockAtMillis: cooldowns,
      );
    } else {
      final cooldowns = Map<ContentCategory, int>.from(
        status.categoryDisableUnlockAtMillis,
      )..[category] = DateTime.now().millisecondsSinceEpoch + 24 * 60 * 60 * 1000;
      status = status.copyWith(categoryDisableUnlockAtMillis: cooldowns);
    }
  }

  @override
  Future<void> cancelCategoryDisable(ContentCategory category) async {
    final cooldowns = Map<ContentCategory, int>.from(
      status.categoryDisableUnlockAtMillis,
    )..remove(category);
    status = status.copyWith(categoryDisableUnlockAtMillis: cooldowns);
  }

  @override
  Future<void> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  }) async {
    if (enabled) {
      final updated = Set<SocialFeedFeature>.from(status.enabledSocialFeatures)
        ..add(feature);
      final cooldowns = Map<SocialFeedFeature, int>.from(
        status.socialFeatureDisableUnlockAtMillis,
      )..remove(feature);
      status = status.copyWith(
        enabledSocialFeatures: updated,
        socialFeatureDisableUnlockAtMillis: cooldowns,
      );
    } else {
      final cooldowns = Map<SocialFeedFeature, int>.from(
        status.socialFeatureDisableUnlockAtMillis,
      )..[feature] = DateTime.now().millisecondsSinceEpoch + 24 * 60 * 60 * 1000;
      status = status.copyWith(socialFeatureDisableUnlockAtMillis: cooldowns);
    }
  }

  @override
  Future<void> cancelSocialFeatureDisable(SocialFeedFeature feature) async {
    final cooldowns = Map<SocialFeedFeature, int>.from(
      status.socialFeatureDisableUnlockAtMillis,
    )..remove(feature);
    status = status.copyWith(socialFeatureDisableUnlockAtMillis: cooldowns);
  }

  @override
  Future<void> setPreventUninstall(bool enabled) async {
    if (enabled) {
      status = status.copyWith(
        isPreventUninstallEnabled: true,
        clearPreventUninstallUnlockAt: true,
      );
    } else {
      status = status.copyWith(
        preventUninstallUnlockAtMillis:
            DateTime.now().millisecondsSinceEpoch + 72 * 60 * 60 * 1000,
      );
    }
  }

  @override
  Future<void> cancelPreventUninstallDisable() async {
    status = status.copyWith(clearPreventUninstallUnlockAt: true);
  }

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() => const Stream.empty();

  @override
  Future<void> addCustomDomain({
    required String listType,
    required String domain,
  }) async {}

  @override
  Future<WordRuleSaveResult> addCustomWord({
    required String listType,
    required String input,
  }) async => WordRuleSaveResult(normalized: input, isPhrase: false);

  @override
  Future<void> completeOnboarding() async {}

  @override
  Future<List<InstalledApp>> getInstalledApps() async => const [];

  @override
  Future<void> removeCustomDomain({
    required String listType,
    required String domain,
  }) async {}

  @override
  Future<void> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  }) async {}

  @override
  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {}

  @override
  Future<void> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  }) async {}

  @override
  Future<void> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  }) async {}

  @override
  Future<void> startQuickFocus(int durationMinutes) async {
    quickFocusMinutesStarted = durationMinutes;
  }
}

class _StubGuardRepository implements ScreenGuardRepository {
  ScreenGuardStatus status;

  _StubGuardRepository(this.status);

  @override
  Future<bool> cancelDisableCooldown() async => true;

  @override
  Future<ScreenGuardStatus> getStatus() async => status;

  @override
  Future<bool> openOemBatterySettings() async => true;

  @override
  Future<bool> setStrictMode(bool enabled) async => true;

  @override
  Future<bool> startGuard() async => true;

  @override
  Future<bool> stopGuard() async => true;
}

DetoxCubit _buildCubit(_StubDetoxRepository repo) {
  return DetoxCubit(
    getDetoxStatus: GetDetoxStatus(repo),
    saveDetoxSchedule: SaveDetoxSchedule(repo),
    cancelDetoxSchedule: CancelDetoxSchedule(repo),
    requestDetoxPermission: RequestDetoxPermission(repo),
    toggleContentCategory: ToggleContentCategory(repo),
    watchDetoxEvents: WatchDetoxEvents(repo),
    repository: repo,
  );
}

ScreenGuardCubit _buildGuardCubit(_StubGuardRepository repo) {
  return ScreenGuardCubit(
    getScreenGuardStatus: GetScreenGuardStatus(repo),
    startScreenGuard: StartScreenGuard(repo),
    stopScreenGuard: StopScreenGuard(repo),
    cancelScreenGuardDisable: CancelScreenGuardDisable(repo),
    setScreenGuardStrictMode: SetScreenGuardStrictMode(repo),
    openOemBatterySettings: OpenOemBatterySettings(repo),
  );
}

void main() {
  testWidgets(
    'Dashboard shows Clean Streak + insights sheet, and Shields tab locks switches when active',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule(
            startTime: DayTime(hour: 22, minute: 0),
            endTime: DayTime(hour: 7, minute: 0),
            isScheduled: true,
            isActive: true,
          ),
          grantedPermissions: DetoxPermission.values.toSet(),
          todayBlocksCount: 4,
          totalBlocksCount: 18,
          cleanStreakDays: 6,
          insights: const BlockInsights(
            days: [
              DailyBlockPoint(dayKey: '2026-12-23', total: 2),
              DailyBlockPoint(dayKey: '2026-12-24', total: 4),
            ],
            byCategory: {'content': 4, 'social': 2},
            byPeriod: {'night': 5, 'evening': 1},
            peakPeriod: 'night',
          ),
        ),
      );

      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Siyaj'), findsOneWidget);
      expect(find.byType(SiyajFenceIcon), findsNWidgets(2));
      expect(find.text('Detox Active'), findsOneWidget);
      expect(find.text('Clean Streak'), findsOneWidget);
      expect(find.text('6d'), findsOneWidget);
      expect(find.text('Today'), findsOneWidget);
      expect(find.text('Total'), findsOneWidget);
      expect(find.text('Active Detox Window'), findsOneWidget);
      expect(find.text('Lock Now'), findsNothing);
      // Healthy -> ProtectionHealthBanner hidden
      expect(find.textContaining('Finish Setup'), findsNothing);
      expect(find.textContaining('Accessibility Off'), findsNothing);

      // Open 7-Day Protection Insights sheet
      await tester.tap(find.text('Clean Streak'));
      await tester.pumpAndSettle();
      expect(find.text('7-Day Protection Insights'), findsOneWidget);
      expect(find.text('6d clean'), findsOneWidget);
      expect(find.text('Late Night (10 PM – 6 AM)'), findsOneWidget);
      await tester.tapAt(const Offset(10, 10));
      await tester.pumpAndSettle();

      // Switch to Shields tab and verify all 4 switches are disabled
      await tester.tap(find.text('Shields'));
      await tester.pumpAndSettle();

      expect(find.text('Adult Sites'), findsOneWidget);
      expect(find.text('Always On'), findsOneWidget);
      expect(find.text('Drugs Sites'), findsOneWidget);
      expect(find.text('Gambling Sites'), findsOneWidget);
      expect(find.text('Dating Sites'), findsOneWidget);
      expect(find.text('Prevent Uninstall'), findsOneWidget);

      final switches = tester.widgetList<Switch>(find.byType(Switch)).toList();
      expect(switches.length, 4);
      for (final sw in switches) {
        expect(sw.onChanged, isNull);
      }
    },
  );

  testWidgets(
    'Shields toggles start 24h cooldown visible in PendingTimersStrip on Dashboard, and Lock Now picks duration',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule(
            startTime: DayTime(hour: 22, minute: 0),
            endTime: DayTime(hour: 7, minute: 0),
            isScheduled: false,
            isActive: false,
          ),
          grantedPermissions: DetoxPermission.values.toSet(),
        ),
      );

      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      // Tap Lock Now FAB -> select 15m -> confirm
      expect(find.text('Lock Now'), findsOneWidget);
      await tester.tap(find.text('Lock Now'));
      await tester.pumpAndSettle();
      expect(find.text('Quick Focus Lock'), findsOneWidget);
      await tester.tap(find.text('15m'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Lock for 15 Minutes'));
      await tester.pumpAndSettle();
      expect(repo.quickFocusMinutesStarted, 15);

      // Switch to Shields tab, enable Drugs, then start 24h disable timer
      await tester.tap(find.text('Shields'));
      await tester.pumpAndSettle();

      await tester.ensureVisible(find.byType(Switch).first);
      await tester.tap(find.byType(Switch).first);
      await tester.pumpAndSettle();
      expect(cubit.state.status.isCategoryEnabled(ContentCategory.drugs), isTrue);

      await tester.tap(find.byType(Switch).first);
      await tester.pumpAndSettle();
      expect(find.text('Disable Drugs Sites?'), findsOneWidget);
      await tester.tap(find.text('Start 24h Timer'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.hasPendingDisable(ContentCategory.drugs), isTrue);

      // Switch back to Dashboard and cancel from unified PendingTimersStrip
      await tester.tap(find.text('Dashboard'));
      await tester.pumpAndSettle();
      expect(find.text('Pending Changes (1 timer)'), findsOneWidget);
      await tester.tap(find.text('Pending Changes (1 timer)'));
      await tester.pumpAndSettle();
      expect(find.text('Drugs Sites'), findsOneWidget);
      await tester.tap(find.text('Cancel'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.hasPendingDisable(ContentCategory.drugs), isFalse);
      expect(find.textContaining('Pending Changes'), findsNothing);
    },
  );

  testWidgets(
    'SocialFeedFiltersCard opens sheet on Shields tab, enables Instagram Reels, starts 24h cooldown, and cancels it',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule(
            startTime: DayTime(hour: 22, minute: 0),
            endTime: DayTime(hour: 7, minute: 0),
            isScheduled: false,
            isActive: false,
          ),
          grantedPermissions: DetoxPermission.values.toSet(),
        ),
      );

      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      await tester.tap(find.text('Shields'));
      await tester.pumpAndSettle();

      await tester.ensureVisible(find.text('Social & Short Videos'));
      await tester.tap(find.text('Social & Short Videos'));
      await tester.pumpAndSettle();

      expect(find.text('Instagram Reels'), findsOneWidget);
      expect(find.text('YouTube Shorts'), findsOneWidget);
      expect(find.text('TikTok (App & Web)'), findsOneWidget);

      final reelsSwitch = find
          .descendant(
            of: find.byType(BottomSheet),
            matching: find.byType(Switch),
          )
          .first;

      await tester.tap(reelsSwitch);
      await tester.pumpAndSettle();
      expect(
        cubit.state.status.isSocialFeatureEnabled(
          SocialFeedFeature.instagramReels,
        ),
        isTrue,
      );

      await tester.tap(reelsSwitch);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Start 24h Timer'));
      await tester.pumpAndSettle();
      expect(
        cubit.state.status.hasPendingSocialFeatureDisable(
          SocialFeedFeature.instagramReels,
        ),
        isTrue,
      );

      await tester.tap(
        find.descendant(
          of: find.byType(BottomSheet),
          matching: find.text('Cancel'),
        ),
      );
      await tester.pumpAndSettle();
      expect(
        cubit.state.status.hasPendingSocialFeatureDisable(
          SocialFeedFeature.instagramReels,
        ),
        isFalse,
      );
    },
  );

  testWidgets(
    'ProtectionHealthBanner shows Accessibility Off and AI Guard Paused states when degraded',
    (tester) async {
      // Only Accessibility missing
      final missingA11yPerms = DetoxPermission.values
          .where((p) => p != DetoxPermission.accessibility)
          .toSet();
      final repo1 = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule.initial(),
          grantedPermissions: missingA11yPerms,
        ),
      );
      final cubit1 = _buildCubit(repo1);
      addTearDown(cubit1.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit1,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(
        find.text('Protection Paused — Accessibility Off'),
        findsOneWidget,
      );
      expect(find.text('Turn Back On'), findsOneWidget);

      // All permissions granted, but AI Screen Guard interrupted
      final repo2 = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule.initial(),
          grantedPermissions: DetoxPermission.values.toSet(),
        ),
      );
      final guardRepo = _StubGuardRepository(
        const ScreenGuardStatus.initial().copyWith(
          isRunning: false,
          wasInterrupted: true,
          modelsReady: true,
          oemManufacturer: 'Xiaomi',
        ),
      );
      final cubit2 = _buildCubit(repo2);
      final guardCubit = _buildGuardCubit(guardRepo);
      addTearDown(cubit2.close);
      addTearDown(guardCubit.close);

      await tester.pumpWidget(
        MultiBlocProvider(
          providers: [
            BlocProvider.value(value: cubit2),
            BlocProvider.value(value: guardCubit),
          ],
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('AI Screen Guard Paused'), findsOneWidget);
      expect(find.text('Resume'), findsOneWidget);
      expect(find.text('Fix Battery'), findsOneWidget);
    },
  );

  testWidgets(
    'OnboardingScreen is a 2-step flow without OEM checklist or Recent Apps step',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule.initial(),
          grantedPermissions: DetoxPermission.values.toSet(),
          isOnboardingCompleted: false,
        ),
      );
      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const OnboardingScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('1. Core Android Permissions'), findsOneWidget);
      expect(find.text('Battery Setup'), findsNothing);
      await tester.tap(find.text('Continue'));
      await tester.pumpAndSettle();

      expect(find.text('2. Ready to Protect'), findsOneWidget);
      expect(find.textContaining('Background Checklist'), findsNothing);
      expect(find.textContaining('Recent Apps'), findsNothing);
      expect(find.text('Finish'), findsOneWidget);
    },
  );

  testWidgets(
    'BackgroundReliabilitySheet shows Recent Apps guide for Huawei/Xiaomi and hides it for Samsung/Google',
    (tester) async {
      await tester.pumpWidget(
        MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: BackgroundReliabilitySheet(oemManufacturer: 'HUAWEI'),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('2. Lock Siyaj in Recent Apps'), findsOneWidget);
      expect(find.text('Pull Siyaj down'), findsOneWidget);

      await tester.pumpWidget(
        MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: BackgroundReliabilitySheet(oemManufacturer: 'Samsung'),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('2. Lock Siyaj in Recent Apps'), findsNothing);
      expect(find.text('1. Allow Background Running'), findsOneWidget);

      await tester.pumpWidget(
        MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: BackgroundReliabilitySheet(oemManufacturer: 'Google'),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('2. Lock Siyaj in Recent Apps'), findsNothing);
    },
  );
}
