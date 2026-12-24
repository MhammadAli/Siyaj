import 'block_insights.dart';
import 'content_category.dart';
import 'custom_lists_config.dart';
import 'detox_permission.dart';
import 'detox_schedule.dart';
import 'detox_schedule_window.dart';
import 'social_feed_feature.dart';

/// Aggregate entity combining the current detox schedule, permissions, category filters, and protection state.
class DetoxStatus {
  final DetoxSchedule schedule;
  final Set<DetoxPermission> grantedPermissions;
  final Set<ContentCategory> enabledCategories;
  final Map<ContentCategory, int> categoryDisableUnlockAtMillis;
  final Set<SocialFeedFeature> enabledSocialFeatures;
  final Map<SocialFeedFeature, int> socialFeatureDisableUnlockAtMillis;
  final bool isPreventUninstallEnabled;
  final int? preventUninstallUnlockAtMillis;
  final List<DetoxScheduleWindow> scheduleWindows;
  final int? quickLockEndTimeMillis;
  final bool isOnboardingCompleted;
  final int todayBlocksCount;
  final int totalBlocksCount;
  final int cleanStreakDays;
  final BlockInsights insights;
  final CustomListsConfig customLists;

  const DetoxStatus({
    required this.schedule,
    required this.grantedPermissions,
    this.enabledCategories = const {ContentCategory.adult},
    this.categoryDisableUnlockAtMillis = const {},
    this.enabledSocialFeatures = const {},
    this.socialFeatureDisableUnlockAtMillis = const {},
    this.isPreventUninstallEnabled = false,
    this.preventUninstallUnlockAtMillis,
    this.scheduleWindows = const [],
    this.quickLockEndTimeMillis,
    this.isOnboardingCompleted = true,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
    this.cleanStreakDays = 0,
    this.insights = const BlockInsights.empty(),
    this.customLists = const CustomListsConfig.empty(),
  });

  const DetoxStatus.initial()
    : schedule = const DetoxSchedule.initial(),
      grantedPermissions = const {},
      enabledCategories = const {ContentCategory.adult},
      categoryDisableUnlockAtMillis = const {},
      enabledSocialFeatures = const {},
      socialFeatureDisableUnlockAtMillis = const {},
      isPreventUninstallEnabled = false,
      preventUninstallUnlockAtMillis = null,
      scheduleWindows = const [],
      quickLockEndTimeMillis = null,
      isOnboardingCompleted = true,
      todayBlocksCount = 0,
      totalBlocksCount = 0,
      cleanStreakDays = 0,
      insights = const BlockInsights.empty(),
      customLists = const CustomListsConfig.empty();

  bool isGranted(DetoxPermission permission) =>
      grantedPermissions.contains(permission);

  bool isCategoryEnabled(ContentCategory category) =>
      category.isAlwaysEnabled || enabledCategories.contains(category);

  int? disableUnlockAtMillis(ContentCategory category) {
    final unlockAt = categoryDisableUnlockAtMillis[category];
    return (unlockAt != null && unlockAt > 0) ? unlockAt : null;
  }

  bool hasPendingDisable(ContentCategory category) =>
      disableUnlockAtMillis(category) != null;

  bool isSocialFeatureEnabled(SocialFeedFeature feature) =>
      enabledSocialFeatures.contains(feature);

  int? socialFeatureDisableUnlockAt(SocialFeedFeature feature) {
    final unlockAt = socialFeatureDisableUnlockAtMillis[feature];
    return (unlockAt != null && unlockAt > 0) ? unlockAt : null;
  }

  bool hasPendingSocialFeatureDisable(SocialFeedFeature feature) =>
      isSocialFeatureEnabled(feature) &&
      socialFeatureDisableUnlockAt(feature) != null;

  int get enabledSocialFeaturesCount => enabledSocialFeatures.length;

  bool get isPreventUninstallPendingDisable =>
      isPreventUninstallEnabled &&
      preventUninstallUnlockAtMillis != null &&
      preventUninstallUnlockAtMillis! > 0;

  int get totalPermissionsCount => DetoxPermission.values.length;

  int get grantedPermissionsCount =>
      DetoxPermission.values.where(isGranted).length;

  int get missingPermissionsCount =>
      totalPermissionsCount - grantedPermissionsCount;

  bool get allPermissionsGranted => missingPermissionsCount == 0;

  DetoxStatus copyWith({
    DetoxSchedule? schedule,
    Set<DetoxPermission>? grantedPermissions,
    Set<ContentCategory>? enabledCategories,
    Map<ContentCategory, int>? categoryDisableUnlockAtMillis,
    Set<SocialFeedFeature>? enabledSocialFeatures,
    Map<SocialFeedFeature, int>? socialFeatureDisableUnlockAtMillis,
    bool? isPreventUninstallEnabled,
    int? preventUninstallUnlockAtMillis,
    bool clearPreventUninstallUnlockAt = false,
    List<DetoxScheduleWindow>? scheduleWindows,
    int? quickLockEndTimeMillis,
    bool? isOnboardingCompleted,
    int? todayBlocksCount,
    int? totalBlocksCount,
    int? cleanStreakDays,
    BlockInsights? insights,
    CustomListsConfig? customLists,
  }) {
    return DetoxStatus(
      schedule: schedule ?? this.schedule,
      grantedPermissions: grantedPermissions ?? this.grantedPermissions,
      enabledCategories: enabledCategories ?? this.enabledCategories,
      categoryDisableUnlockAtMillis:
          categoryDisableUnlockAtMillis ?? this.categoryDisableUnlockAtMillis,
      enabledSocialFeatures:
          enabledSocialFeatures ?? this.enabledSocialFeatures,
      socialFeatureDisableUnlockAtMillis:
          socialFeatureDisableUnlockAtMillis ??
          this.socialFeatureDisableUnlockAtMillis,
      isPreventUninstallEnabled:
          isPreventUninstallEnabled ?? this.isPreventUninstallEnabled,
      preventUninstallUnlockAtMillis: clearPreventUninstallUnlockAt
          ? null
          : (preventUninstallUnlockAtMillis ??
                this.preventUninstallUnlockAtMillis),
      scheduleWindows: scheduleWindows ?? this.scheduleWindows,
      quickLockEndTimeMillis:
          quickLockEndTimeMillis ?? this.quickLockEndTimeMillis,
      isOnboardingCompleted:
          isOnboardingCompleted ?? this.isOnboardingCompleted,
      todayBlocksCount: todayBlocksCount ?? this.todayBlocksCount,
      totalBlocksCount: totalBlocksCount ?? this.totalBlocksCount,
      cleanStreakDays: cleanStreakDays ?? this.cleanStreakDays,
      insights: insights ?? this.insights,
      customLists: customLists ?? this.customLists,
    );
  }

  static bool _windowsEqual(
    List<DetoxScheduleWindow> a,
    List<DetoxScheduleWindow> b,
  ) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (var i = 0; i < a.length; i++) {
      if (a[i] != b[i]) return false;
    }
    return true;
  }

  static bool _cooldownMapEquals(
    Map<ContentCategory, int> a,
    Map<ContentCategory, int> b,
  ) {
    if (identical(a, b)) return true;
    for (final category in ContentCategory.values) {
      final av = a[category] ?? 0;
      final bv = b[category] ?? 0;
      if (av != bv) return false;
    }
    return true;
  }

  static bool _socialCooldownMapEquals(
    Map<SocialFeedFeature, int> a,
    Map<SocialFeedFeature, int> b,
  ) {
    if (identical(a, b)) return true;
    for (final feature in SocialFeedFeature.values) {
      final av = a[feature] ?? 0;
      final bv = b[feature] ?? 0;
      if (av != bv) return false;
    }
    return true;
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! DetoxStatus ||
        other.schedule != schedule ||
        !_cooldownMapEquals(
          other.categoryDisableUnlockAtMillis,
          categoryDisableUnlockAtMillis,
        ) ||
        !_socialCooldownMapEquals(
          other.socialFeatureDisableUnlockAtMillis,
          socialFeatureDisableUnlockAtMillis,
        ) ||
        other.isPreventUninstallEnabled != isPreventUninstallEnabled ||
        other.preventUninstallUnlockAtMillis !=
            preventUninstallUnlockAtMillis ||
        !_windowsEqual(other.scheduleWindows, scheduleWindows) ||
        other.quickLockEndTimeMillis != quickLockEndTimeMillis ||
        other.isOnboardingCompleted != isOnboardingCompleted ||
        other.todayBlocksCount != todayBlocksCount ||
        other.totalBlocksCount != totalBlocksCount ||
        other.cleanStreakDays != cleanStreakDays ||
        other.insights != insights ||
        other.customLists != customLists) {
      return false;
    }
    for (final permission in DetoxPermission.values) {
      if (isGranted(permission) != other.isGranted(permission)) {
        return false;
      }
    }
    for (final category in ContentCategory.values) {
      if (isCategoryEnabled(category) != other.isCategoryEnabled(category)) {
        return false;
      }
    }
    for (final feature in SocialFeedFeature.values) {
      if (isSocialFeatureEnabled(feature) !=
          other.isSocialFeatureEnabled(feature)) {
        return false;
      }
    }
    return true;
  }

  @override
  int get hashCode => Object.hash(
    schedule,
    Object.hashAllUnordered(grantedPermissions),
    Object.hashAllUnordered(enabledCategories),
    Object.hashAllUnordered(
      categoryDisableUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
    Object.hashAllUnordered(enabledSocialFeatures),
    Object.hashAllUnordered(
      socialFeatureDisableUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
    isPreventUninstallEnabled,
    preventUninstallUnlockAtMillis,
    Object.hashAll(scheduleWindows),
    quickLockEndTimeMillis,
    isOnboardingCompleted,
    todayBlocksCount,
    totalBlocksCount,
    cleanStreakDays,
    insights,
    customLists,
  );
}
