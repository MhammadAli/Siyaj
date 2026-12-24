import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/data/models/detox_status_model.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/social_feed_feature.dart';

void main() {
  group('DetoxStatusModel', () {
    test('defaults unconfigured 00:00-00:00 schedule to 22:00-07:00 with Adult always enabled and others off', () {
      final model = DetoxStatusModel.fromMap({
        'startHour': 0,
        'startMinute': 0,
        'endHour': 0,
        'endMinute': 0,
        'isScheduled': false,
        'isActive': false,
        'canScheduleExact': true,
        'hasOverlayPermission': false,
        'hasUsageStatsPermission': false,
        'isIgnoringBatteryOptimizations': false,
        'hasAccessibilityPermission': false,
      });

      final entity = model.toEntity();
      expect(entity.schedule.startTime, const DayTime(hour: 22, minute: 0));
      expect(entity.schedule.endTime, const DayTime(hour: 7, minute: 0));
      expect(entity.isGranted(DetoxPermission.exactAlarm), isTrue);
      expect(entity.grantedPermissionsCount, 1);
      expect(entity.missingPermissionsCount, 4);
      expect(entity.enabledCategories, {ContentCategory.adult});
      expect(entity.isPreventUninstallEnabled, isFalse);
      expect(entity.preventUninstallUnlockAtMillis, isNull);
    });

    test('maps configured schedule, permissions, category cooldowns, and Prevent Uninstall accurately', () {
      final model = DetoxStatusModel.fromMap({
        'startHour': 21,
        'startMinute': 30,
        'endHour': 6,
        'endMinute': 0,
        'isScheduled': true,
        'isActive': true,
        'canScheduleExact': true,
        'hasOverlayPermission': true,
        'hasUsageStatsPermission': true,
        'isIgnoringBatteryOptimizations': true,
        'hasAccessibilityPermission': true,
        'isAdultBlockingEnabled': false, // Always forced to true
        'isDrugsBlockingEnabled': true,
        'isGamblingBlockingEnabled': false,
        'isDatingBlockingEnabled': true,
        'drugsDisableUnlockAtMillis': 1700000086400,
        'gamblingDisableUnlockAtMillis': 0,
        'datingDisableUnlockAtMillis': 0,
        'isPreventUninstallEnabled': true,
        'preventUninstallUnlockAtMillis': 1700000259200,
        'isBlockInstaReelsEnabled': true,
        'isBlockYtShortsEnabled': true,
        'isBlockInstaSearchEnabled': false,
        'isBlockSnapchatStoriesEnabled': true,
        'isBlockSnapchatWebViewEnabled': false,
        'isBlockTikTokEnabled': true,
        'blockInstaReelsDisableUnlockAtMillis': 1700000086400,
        'blockYtShortsDisableUnlockAtMillis': 0,
        'blockInstaSearchDisableUnlockAtMillis': 1700000086999,
        'blockSnapchatStoriesDisableUnlockAtMillis': 1700000086800,
        'blockSnapchatWebViewDisableUnlockAtMillis': 0,
        'blockTikTokDisableUnlockAtMillis': 1700000086900,
        'todayBlocksCount': 3,
        'totalBlocksCount': 12,
        'cleanStreakDays': 5,
        'insights7d': {
          'days': [
            {'dayKey': '2026-12-23', 'total': 2},
            {'dayKey': '2026-12-24', 'total': 3},
          ],
          'byCategory': {'content': 3, 'social': 2},
          'byPeriod': {'night': 4, 'evening': 1},
          'peakPeriod': 'night',
        },
        'isOnboardingCompleted': false,
        'userBlockedApps': ['com.example.badapp'],
        'customBlockedPhrases': ['badphrase'],
        'pendingBlockedAppsUnlockAtMillis': {'com.example.badapp': 1700000086400},
        'pendingBlockedDomainsUnlockAtMillis': {'badsite.com': 1700000086500},
        'pendingBlockedWordsUnlockAtMillis': {'badword': 1700000086600},
        'pendingBlockedPhrasesUnlockAtMillis': {'badphrase': 1700000086700},
      });

      final entity = model.toEntity();
      expect(entity.schedule.isScheduled, isTrue);
      expect(entity.schedule.isActive, isTrue);
      expect(entity.schedule.startTime, const DayTime(hour: 21, minute: 30));
      expect(entity.schedule.endTime, const DayTime(hour: 6, minute: 0));
      expect(entity.allPermissionsGranted, isTrue);
      expect(entity.grantedPermissionsCount, DetoxPermission.values.length);
      expect(entity.isCategoryEnabled(ContentCategory.adult), isTrue);
      expect(entity.isCategoryEnabled(ContentCategory.drugs), isTrue);
      expect(entity.isCategoryEnabled(ContentCategory.gambling), isFalse);
      expect(entity.isCategoryEnabled(ContentCategory.dating), isTrue);
      expect(entity.disableUnlockAtMillis(ContentCategory.drugs), 1700000086400);
      expect(entity.disableUnlockAtMillis(ContentCategory.dating), isNull);
      expect(entity.isPreventUninstallEnabled, isTrue);
      expect(entity.isPreventUninstallPendingDisable, isTrue);
      expect(entity.preventUninstallUnlockAtMillis, 1700000259200);
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.instagramReels),
        isTrue,
      );
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.youtubeShorts),
        isTrue,
      );
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.instagramSearch),
        isFalse,
      );
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.snapchatStories),
        isTrue,
      );
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.snapchatWebView),
        isFalse,
      );
      expect(
        entity.isSocialFeatureEnabled(SocialFeedFeature.tikTok),
        isTrue,
      );
      expect(
        entity.socialFeatureDisableUnlockAt(SocialFeedFeature.instagramReels),
        1700000086400,
      );
      expect(
        entity.socialFeatureDisableUnlockAt(SocialFeedFeature.youtubeShorts),
        isNull,
      );
      expect(
        entity.socialFeatureDisableUnlockAt(SocialFeedFeature.instagramSearch),
        isNull,
      );
      expect(
        entity.socialFeatureDisableUnlockAt(SocialFeedFeature.snapchatStories),
        1700000086800,
      );
      expect(
        entity.socialFeatureDisableUnlockAt(SocialFeedFeature.tikTok),
        1700000086900,
      );
      expect(entity.enabledSocialFeaturesCount, 4);
      expect(entity.todayBlocksCount, 3);
      expect(entity.totalBlocksCount, 12);
      expect(entity.cleanStreakDays, 5);
      expect(entity.insights.total7d, 5);
      expect(entity.insights.days.length, 2);
      expect(entity.insights.days.last.dayKey, '2026-12-24');
      expect(entity.insights.days.last.total, 3);
      expect(entity.insights.byCategory['content'], 3);
      expect(entity.insights.byCategory['social'], 2);
      expect(entity.insights.byPeriod['night'], 4);
      expect(entity.insights.peakPeriod, 'night');
      expect(entity.isOnboardingCompleted, isFalse);
      expect(entity.customLists.blockedApps, ['com.example.badapp']);
      expect(entity.customLists.blockedPhrases, ['badphrase']);
      expect(entity.customLists.pendingBlockedAppsUnlockAtMillis, {
        'com.example.badapp': 1700000086400,
      });
      expect(entity.customLists.pendingBlockedDomainsUnlockAtMillis, {
        'badsite.com': 1700000086500,
      });
      expect(entity.customLists.pendingBlockedWordsUnlockAtMillis, {
        'badword': 1700000086600,
      });
      expect(entity.customLists.pendingBlockedPhrasesUnlockAtMillis, {
        'badphrase': 1700000086700,
      });
    });
  });
}
