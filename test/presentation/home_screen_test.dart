import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/detox_schedule.dart';
import 'package:night_guard2/domain/entities/detox_schedule_window.dart';
import 'package:night_guard2/domain/entities/detox_status.dart';
import 'package:night_guard2/domain/entities/installed_app.dart';
import 'package:night_guard2/domain/entities/social_feed_feature.dart';
import 'package:night_guard2/domain/repositories/detox_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/get_detox_status.dart';
import 'package:night_guard2/domain/usecases/request_detox_permission.dart';
import 'package:night_guard2/domain/usecases/save_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/toggle_content_category.dart';
import 'package:night_guard2/domain/usecases/watch_detox_events.dart';
import 'package:night_guard2/presentation/cubit/detox_cubit.dart';
import 'package:night_guard2/presentation/screens/home/home_screen.dart';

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
  Future<void> addCustomDomain({required String listType, required String domain}) async {}

  @override
  Future<WordRuleSaveResult> addCustomWord({required String listType, required String input}) async =>
      WordRuleSaveResult(normalized: input, isPhrase: false);

  @override
  Future<void> completeOnboarding() async {}

  @override
  Future<List<InstalledApp>> getInstalledApps() async => const [];

  @override
  Future<void> removeCustomDomain({required String listType, required String domain}) async {}

  @override
  Future<void> removeCustomWord({required String listType, required String value, required bool isPhrase}) async {}

  @override
  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {}

  @override
  Future<void> setAppRule({required String listType, required String packageName, required bool add}) async {}

  @override
  Future<void> cancelBlacklistRemoval({required String itemType, required String value}) async {}

  @override
  Future<void> startQuickFocus(int durationMinutes) async {
    quickFocusMinutesStarted = durationMinutes;
  }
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

void main() {
  testWidgets(
    'HomeScreen locks switches, hides FAB/edit controls when active, and omits Streak',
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
      expect(find.text('Night Guard'), findsNothing);
      expect(find.text('Detox Active'), findsOneWidget);
      expect(find.text('Today'), findsOneWidget);
      expect(find.text('Total Blocked'), findsOneWidget);
      expect(find.text('Streak'), findsNothing);
      expect(find.text('Active Detox Window'), findsOneWidget);
      expect(find.text('Schedule'), findsNothing);
      expect(find.text('Lock Now (5m)'), findsNothing);

      expect(find.text('Adult Sites'), findsOneWidget);
      expect(find.text('Always On'), findsOneWidget);
      expect(find.text('Drugs Sites'), findsOneWidget);
      expect(find.text('Gambling Sites'), findsOneWidget);
      expect(find.text('Dating Sites'), findsOneWidget);
      expect(find.text('Prevent Uninstall'), findsOneWidget);

      // 3 category switches (Drugs, Gambling, Dating) + 1 Prevent Uninstall switch = 4 switches
      final switches = tester.widgetList<Switch>(find.byType(Switch)).toList();
      expect(switches.length, 4);
      for (final sw in switches) {
        expect(sw.onChanged, isNull);
      }
    },
  );

  testWidgets(
    'HomeScreen enables category immediately, starts 24h cooldown on disable, and triggers Lock Now (5m) FAB',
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

      // Default: Drugs, Gambling, Dating, Prevent Uninstall are all OFF
      final switchesBefore = tester.widgetList<Switch>(find.byType(Switch)).toList();
      expect(switchesBefore.length, 4);
      for (final sw in switchesBefore) {
        expect(sw.value, isFalse);
        expect(sw.onChanged, isNotNull);
      }

      // Enable Drugs Sites -> activates immediately
      await tester.ensureVisible(find.byType(Switch).first);
      await tester.tap(find.byType(Switch).first);
      await tester.pumpAndSettle();
      expect(cubit.state.status.isCategoryEnabled(ContentCategory.drugs), isTrue);

      // Tap Drugs Sites OFF -> shows 24h cooldown confirmation dialog
      await tester.tap(find.byType(Switch).first);
      await tester.pumpAndSettle();
      expect(find.text('Disable Drugs Sites?'), findsOneWidget);
      await tester.tap(find.text('Start 24h Timer'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.hasPendingDisable(ContentCategory.drugs), isTrue);
      expect(cubit.state.status.isCategoryEnabled(ContentCategory.drugs), isTrue);

      // Tap Cancel on Drugs 24h cooldown
      await tester.tap(find.text('Cancel'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.hasPendingDisable(ContentCategory.drugs), isFalse);

      // Enable Prevent Uninstall -> warning dialog -> confirm
      await tester.ensureVisible(find.byType(Switch).last);
      await tester.tap(find.byType(Switch).last);
      await tester.pumpAndSettle();
      expect(find.text('Enable Prevent Uninstall?'), findsOneWidget);
      await tester.tap(find.text('Enable Protection'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.isPreventUninstallEnabled, isTrue);

      // Disable Prevent Uninstall -> 72h confirmation dialog
      await tester.tap(find.byType(Switch).last);
      await tester.pumpAndSettle();
      expect(find.text('Disable Prevent Uninstall?'), findsOneWidget);
      await tester.tap(find.text('Start 72h Timer'));
      await tester.pumpAndSettle();
      expect(cubit.state.status.isPreventUninstallPendingDisable, isTrue);

      // Tap Lock Now (5m) FAB -> confirmation dialog -> starts 5-minute Quick Focus
      expect(find.text('Lock Now (5m)'), findsOneWidget);
      await tester.tap(find.text('Lock Now (5m)'));
      await tester.pumpAndSettle();
      expect(find.text('Lock Screen for 5 Minutes?'), findsOneWidget);
      await tester.tap(find.text('Lock Now'));
      await tester.pumpAndSettle();
      expect(repo.quickFocusMinutesStarted, 5);
    },
  );

  testWidgets(
    'SocialFeedFiltersCard opens sheet, enables Instagram Reels, starts 24h cooldown, and cancels it',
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

      await tester.ensureVisible(find.text('Social & Short Videos'));
      await tester.tap(find.text('Social & Short Videos'));
      await tester.pumpAndSettle();

      expect(find.text('Instagram Reels'), findsOneWidget);
      expect(find.text('YouTube Shorts'), findsOneWidget);
      expect(find.text('Instagram Search & Explore'), findsOneWidget);
      expect(find.text('Snapchat Stories & Spotlight'), findsOneWidget);
      expect(find.text('Snapchat In-App Browser'), findsOneWidget);
      expect(find.text('TikTok (App & Web)'), findsOneWidget);

      final reelsSwitch = find.descendant(
        of: find.byType(BottomSheet),
        matching: find.byType(Switch),
      ).first;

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
      expect(find.text('Disable Instagram Reels?'), findsOneWidget);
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
}
