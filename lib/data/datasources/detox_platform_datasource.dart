import 'package:flutter/services.dart';
import '../../domain/entities/content_category.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_schedule_window.dart';
import '../../domain/entities/social_feed_feature.dart';

/// Platform abstraction for communicating with native Android detox services.
abstract interface class DetoxPlatformDataSource {
  Stream<String> watchRawEvents();

  Future<Map<Object?, Object?>?> getRawState();

  Future<bool> scheduleDetox({
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  });

  Future<bool> saveScheduleWindows(List<DetoxScheduleWindow> windows);

  Future<bool> startQuickFocus(int durationMinutes);

  Future<bool> cancelDetox();

  Future<bool> completeOnboarding();

  Future<void> requestPermission(DetoxPermission permission);

  Future<bool> setCategoryBlocking({
    required ContentCategory category,
    required bool enabled,
  });

  Future<bool> cancelCategoryDisable(ContentCategory category);

  Future<bool> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  });

  Future<bool> cancelSocialFeatureDisable(SocialFeedFeature feature);

  Future<bool> setPreventUninstall(bool enabled);

  Future<bool> cancelPreventUninstallDisable();

  Future<List<Map<Object?, Object?>>> getInstalledApps();

  Future<bool> addCustomDomain({
    required String listType,
    required String domain,
  });

  Future<bool> removeCustomDomain({
    required String listType,
    required String domain,
  });

  Future<Map<Object?, Object?>> addCustomWord({
    required String listType,
    required String input,
  });

  Future<bool> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  });

  Future<bool> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  });

  Future<bool> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  });
}

/// MethodChannel / EventChannel implementation of [DetoxPlatformDataSource].
class MethodChannelDetoxDataSource implements DetoxPlatformDataSource {
  static const MethodChannel _defaultMethodChannel = MethodChannel(
    'com.nightguard.detox/detox_methods',
  );
  static const EventChannel _defaultEventChannel = EventChannel(
    'com.nightguard.detox/detox_events',
  );

  final MethodChannel _methodChannel;
  final EventChannel _eventChannel;

  const MethodChannelDetoxDataSource({
    MethodChannel? methodChannel,
    EventChannel? eventChannel,
  }) : _methodChannel = methodChannel ?? _defaultMethodChannel,
       _eventChannel = eventChannel ?? _defaultEventChannel;

  @override
  Stream<String> watchRawEvents() {
    return _eventChannel.receiveBroadcastStream().map(
      (event) => event.toString(),
    );
  }

  @override
  Future<Map<Object?, Object?>?> getRawState() {
    return _methodChannel.invokeMethod<Map<Object?, Object?>>('getDetoxState');
  }

  @override
  Future<bool> scheduleDetox({
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>('scheduleDetox', {
      'startHour': startHour,
      'startMinute': startMinute,
      'endHour': endHour,
      'endMinute': endMinute,
    });
    return result ?? false;
  }

  @override
  Future<bool> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'saveScheduleWindows',
      {'windows': windows.map((w) => w.toMap()).toList()},
    );
    return result ?? false;
  }

  @override
  Future<bool> startQuickFocus(int durationMinutes) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'startQuickFocus',
      {'durationMinutes': durationMinutes},
    );
    return result ?? false;
  }

  @override
  Future<bool> cancelDetox() async {
    final result = await _methodChannel.invokeMethod<bool>('cancelDetox');
    return result ?? false;
  }

  @override
  Future<bool> completeOnboarding() async {
    final result = await _methodChannel.invokeMethod<bool>('completeOnboarding');
    return result ?? false;
  }

  @override
  Future<void> requestPermission(DetoxPermission permission) {
    final method = switch (permission) {
      DetoxPermission.overlay => 'requestOverlayPermission',
      DetoxPermission.accessibility => 'requestAccessibilityPermission',
      DetoxPermission.usageStats => 'requestUsageStatsPermission',
      DetoxPermission.exactAlarm => 'requestExactAlarmPermission',
      DetoxPermission.batteryOptimization => 'requestIgnoreBatteryOptimizations',
    };
    return _methodChannel.invokeMethod<void>(method);
  }

  @override
  Future<bool> setCategoryBlocking({
    required ContentCategory category,
    required bool enabled,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'setCategoryBlocking',
      {'category': category.name, 'enabled': enabled},
    );
    return result ?? false;
  }

  @override
  Future<bool> cancelCategoryDisable(ContentCategory category) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'cancelCategoryDisable',
      {'category': category.name},
    );
    return result ?? false;
  }

  @override
  Future<bool> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'setSocialFeatureBlocking',
      {'feature': feature.nativeKey, 'enabled': enabled},
    );
    return result ?? false;
  }

  @override
  Future<bool> cancelSocialFeatureDisable(SocialFeedFeature feature) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'cancelSocialFeatureDisable',
      {'feature': feature.nativeKey},
    );
    return result ?? false;
  }

  @override
  Future<bool> setPreventUninstall(bool enabled) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'setPreventUninstall',
      {'enabled': enabled},
    );
    return result ?? false;
  }

  @override
  Future<bool> cancelPreventUninstallDisable() async {
    final result = await _methodChannel.invokeMethod<bool>(
      'cancelPreventUninstallDisable',
    );
    return result ?? false;
  }

  @override
  Future<List<Map<Object?, Object?>>> getInstalledApps() async {
    final raw = await _methodChannel.invokeMethod<List<Object?>>(
      'getInstalledApps',
    );
    if (raw == null) return const [];
    return raw.whereType<Map<Object?, Object?>>().toList();
  }

  @override
  Future<bool> addCustomDomain({
    required String listType,
    required String domain,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>('addCustomDomain', {
      'listType': listType,
      'domain': domain,
    });
    return result ?? false;
  }

  @override
  Future<bool> removeCustomDomain({
    required String listType,
    required String domain,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'removeCustomDomain',
      {'listType': listType, 'domain': domain},
    );
    return result ?? false;
  }

  @override
  Future<Map<Object?, Object?>> addCustomWord({
    required String listType,
    required String input,
  }) async {
    final result = await _methodChannel.invokeMethod<Map<Object?, Object?>>(
      'addCustomWord',
      {'listType': listType, 'input': input},
    );
    return result ?? const {};
  }

  @override
  Future<bool> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>('removeCustomWord', {
      'listType': listType,
      'value': value,
      'isPhrase': isPhrase,
    });
    return result ?? false;
  }

  @override
  Future<bool> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>('setAppRule', {
      'listType': listType,
      'packageName': packageName,
      'add': add,
    });
    return result ?? false;
  }

  @override
  Future<bool> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'cancelBlacklistRemoval',
      {'itemType': itemType, 'value': value},
    );
    return result ?? false;
  }
}
