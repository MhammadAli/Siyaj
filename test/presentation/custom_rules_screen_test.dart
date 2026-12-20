import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/custom_lists_config.dart';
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
import 'package:night_guard2/presentation/screens/rules/custom_rules_screen.dart';

class _RulesStubRepository implements DetoxRepository {
  DetoxStatus status;

  _RulesStubRepository(this.status);

  int _future24h() =>
      DateTime.now().millisecondsSinceEpoch + 24 * 60 * 60 * 1000;

  @override
  Future<DetoxStatus> getStatus() async => status;

  @override
  Future<void> removeCustomDomain({
    required String listType,
    required String domain,
  }) async {
    final lists = status.customLists;
    if (listType == 'whitelist') {
      status = status.copyWith(
        customLists: lists.copyWith(
          whitelistedDomains: lists.whitelistedDomains
              .where((d) => d != domain)
              .toList(),
        ),
      );
      return;
    }
    final pending = Map<String, int>.from(
      lists.pendingBlockedDomainsUnlockAtMillis,
    )..[domain] = _future24h();
    status = status.copyWith(
      customLists: lists.copyWith(pendingBlockedDomainsUnlockAtMillis: pending),
    );
  }

  @override
  Future<void> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  }) async {
    final lists = status.customLists;
    if (listType == 'whitelist') {
      status = status.copyWith(
        customLists: isPhrase
            ? lists.copyWith(
                whitelistedPhrases: lists.whitelistedPhrases
                    .where((p) => p != value)
                    .toList(),
              )
            : lists.copyWith(
                whitelistedWords: lists.whitelistedWords
                    .where((w) => w != value)
                    .toList(),
              ),
      );
      return;
    }
    if (isPhrase) {
      final pending = Map<String, int>.from(
        lists.pendingBlockedPhrasesUnlockAtMillis,
      )..[value] = _future24h();
      status = status.copyWith(
        customLists: lists.copyWith(
          pendingBlockedPhrasesUnlockAtMillis: pending,
        ),
      );
    } else {
      final pending = Map<String, int>.from(
        lists.pendingBlockedWordsUnlockAtMillis,
      )..[value] = _future24h();
      status = status.copyWith(
        customLists: lists.copyWith(pendingBlockedWordsUnlockAtMillis: pending),
      );
    }
  }

  @override
  Future<void> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  }) async {
    final lists = status.customLists;
    if (listType == 'blacklist' && !add) {
      final pending = Map<String, int>.from(
        lists.pendingBlockedAppsUnlockAtMillis,
      )..[packageName] = _future24h();
      status = status.copyWith(
        customLists: lists.copyWith(pendingBlockedAppsUnlockAtMillis: pending),
      );
    }
  }

  @override
  Future<void> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  }) async {
    final lists = status.customLists;
    switch (itemType) {
      case 'app':
        final pending = Map<String, int>.from(
          lists.pendingBlockedAppsUnlockAtMillis,
        )..remove(value);
        status = status.copyWith(
          customLists: lists.copyWith(
            pendingBlockedAppsUnlockAtMillis: pending,
          ),
        );
      case 'domain':
        final pending = Map<String, int>.from(
          lists.pendingBlockedDomainsUnlockAtMillis,
        )..remove(value);
        status = status.copyWith(
          customLists: lists.copyWith(
            pendingBlockedDomainsUnlockAtMillis: pending,
          ),
        );
      case 'word':
        final pending = Map<String, int>.from(
          lists.pendingBlockedWordsUnlockAtMillis,
        )..remove(value);
        status = status.copyWith(
          customLists: lists.copyWith(
            pendingBlockedWordsUnlockAtMillis: pending,
          ),
        );
      case 'phrase':
        final pending = Map<String, int>.from(
          lists.pendingBlockedPhrasesUnlockAtMillis,
        )..remove(value);
        status = status.copyWith(
          customLists: lists.copyWith(
            pendingBlockedPhrasesUnlockAtMillis: pending,
          ),
        );
    }
  }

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
  Future<void> cancelCategoryDisable(ContentCategory category) async {}

  @override
  Future<void> cancelPreventUninstallDisable() async {}

  @override
  Future<void> cancelSchedule() async {}

  @override
  Future<void> completeOnboarding() async {}

  @override
  Future<List<InstalledApp>> getInstalledApps() async => const [];

  @override
  Future<void> requestPermission(DetoxPermission permission) async {}

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {}

  @override
  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {}

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {}

  @override
  Future<void> setPreventUninstall(bool enabled) async {}

  @override
  Future<void> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  }) async {}

  @override
  Future<void> cancelSocialFeatureDisable(SocialFeedFeature feature) async {}

  @override
  Future<void> startQuickFocus(int durationMinutes) async {}

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() => const Stream.empty();
}

void main() {
  testWidgets(
    'CustomRulesScreen enforces 24h cooldown on blacklist removal, allows cancel, and keeps whitelist removal instant',
    (tester) async {
      final repo = _RulesStubRepository(
        DetoxStatus(
          schedule: const DetoxSchedule.initial(),
          grantedPermissions: DetoxPermission.values.toSet(),
          customLists: const CustomListsConfig(
            blockedApps: ['com.example.game'],
            blockedWords: ['badword'],
            blockedDomains: ['distracting.com'],
            whitelistedDomains: ['docs.flutter.dev'],
          ),
        ),
      );
      final cubit = DetoxCubit(
        getDetoxStatus: GetDetoxStatus(repo),
        saveDetoxSchedule: SaveDetoxSchedule(repo),
        cancelDetoxSchedule: CancelDetoxSchedule(repo),
        requestDetoxPermission: RequestDetoxPermission(repo),
        toggleContentCategory: ToggleContentCategory(repo),
        watchDetoxEvents: WatchDetoxEvents(repo),
        repository: repo,
      );
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const CustomRulesScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      // Apps tab (Blacklist): tapping close shows 24h confirmation dialog
      await tester.tap(find.byIcon(Icons.close_rounded));
      await tester.pumpAndSettle();
      expect(find.text('Remove from Blacklist?'), findsOneWidget);
      await tester.tap(find.text('Start 24h Timer'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Removing in '), findsOneWidget);

      // Cancel timer restores normal item state
      await tester.tap(find.text('Cancel'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Removing in '), findsNothing);

      // Domains tab (Blacklist -> 24h timer; Whitelist -> immediate removal)
      await tester.tap(find.text('Domains'));
      await tester.pumpAndSettle();
      await tester.tap(find.byIcon(Icons.close_rounded));
      await tester.pumpAndSettle();
      expect(find.text('Remove from Blacklist?'), findsOneWidget);
      await tester.tap(find.text('Start 24h Timer'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Removing in '), findsOneWidget);

      // Switch to Whitelist -> removing domain is immediate (no dialog)
      await tester.tap(find.text('Whitelist (Allow)'));
      await tester.pumpAndSettle();
      expect(find.text('docs.flutter.dev'), findsOneWidget);
      await tester.tap(find.byIcon(Icons.close_rounded));
      await tester.pumpAndSettle();
      expect(find.text('Remove from Blacklist?'), findsNothing);
      expect(find.text('docs.flutter.dev'), findsNothing);
    },
  );
}
