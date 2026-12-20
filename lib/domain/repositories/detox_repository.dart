import '../entities/content_category.dart';
import '../entities/day_time.dart';
import '../entities/detox_permission.dart';
import '../entities/detox_schedule_window.dart';
import '../entities/detox_status.dart';
import '../entities/installed_app.dart';
import '../entities/social_feed_feature.dart';

/// Session lifecycle events emitted from the native detox scheduler.
enum DetoxSessionEvent { started, ended }

/// Normalization metadata returned when saving a word or phrase rule.
class WordRuleSaveResult {
  final String normalized;
  final bool isPhrase;

  const WordRuleSaveResult({required this.normalized, required this.isPhrase});
}

/// Contract for reading and mutating detox schedules, custom lists, and protection state.
abstract interface class DetoxRepository {
  Stream<DetoxSessionEvent> watchSessionEvents();

  Future<DetoxStatus> getStatus();

  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  });

  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows);

  Future<void> startQuickFocus(int durationMinutes);

  Future<void> cancelSchedule();

  Future<void> completeOnboarding();

  Future<void> requestPermission(DetoxPermission permission);

  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  });

  Future<void> cancelCategoryDisable(ContentCategory category);

  Future<void> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  });

  Future<void> cancelSocialFeatureDisable(SocialFeedFeature feature);

  Future<void> setPreventUninstall(bool enabled);

  Future<void> cancelPreventUninstallDisable();

  Future<List<InstalledApp>> getInstalledApps();

  Future<void> addCustomDomain({
    required String listType,
    required String domain,
  });

  Future<void> removeCustomDomain({
    required String listType,
    required String domain,
  });

  Future<WordRuleSaveResult> addCustomWord({
    required String listType,
    required String input,
  });

  Future<void> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  });

  Future<void> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  });

  Future<void> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  });
}
