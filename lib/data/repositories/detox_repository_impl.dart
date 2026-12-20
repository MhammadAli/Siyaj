import 'package:flutter/services.dart';
import '../../domain/entities/content_category.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_schedule_window.dart';
import '../../domain/entities/detox_status.dart';
import '../../domain/entities/installed_app.dart';
import '../../domain/entities/social_feed_feature.dart';
import '../../domain/exceptions/detox_exception.dart';
import '../../domain/repositories/detox_repository.dart';
import '../datasources/detox_platform_datasource.dart';
import '../models/detox_status_model.dart';

/// Repository implementation backed by [DetoxPlatformDataSource].
class DetoxRepositoryImpl implements DetoxRepository {
  final DetoxPlatformDataSource _dataSource;

  const DetoxRepositoryImpl(this._dataSource);

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() async* {
    await for (final raw in _dataSource.watchRawEvents()) {
      switch (raw) {
        case 'SESSION_STARTED':
          yield DetoxSessionEvent.started;
        case 'SESSION_ENDED':
          yield DetoxSessionEvent.ended;
      }
    }
  }

  @override
  Future<DetoxStatus> getStatus() async {
    try {
      final raw = await _dataSource.getRawState();
      if (raw == null) {
        throw const DetoxException('Failed to load state from native module.');
      }
      return DetoxStatusModel.fromMap(raw).toEntity();
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(
        e.message ?? 'Failed to load state from native module.',
      );
    }
  }

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {
    try {
      final saved = await _dataSource.scheduleDetox(
        startHour: startTime.hour,
        startMinute: startTime.minute,
        endHour: endTime.hour,
        endMinute: endTime.minute,
      );
      if (!saved) {
        throw const DetoxException('Failed to save schedule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save schedule.');
    }
  }

  @override
  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {
    try {
      final saved = await _dataSource.saveScheduleWindows(windows);
      if (!saved) {
        throw const DetoxException('Cannot edit schedule during an active session.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save schedule windows.');
    }
  }

  @override
  Future<void> startQuickFocus(int durationMinutes) async {
    try {
      final started = await _dataSource.startQuickFocus(durationMinutes);
      if (!started) {
        throw const DetoxException('Failed to start Quick Focus lock.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to start Quick Focus lock.');
    }
  }

  @override
  Future<void> cancelSchedule() async {
    try {
      final canceled = await _dataSource.cancelDetox();
      if (!canceled) {
        throw const DetoxException('Failed to cancel schedule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to cancel schedule.');
    }
  }

  @override
  Future<void> completeOnboarding() async {
    try {
      await _dataSource.completeOnboarding();
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save onboarding state.');
    }
  }

  @override
  Future<void> requestPermission(DetoxPermission permission) async {
    try {
      await _dataSource.requestPermission(permission);
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to open permission settings.');
    }
  }

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {
    try {
      final updated = await _dataSource.setCategoryBlocking(
        category: category,
        enabled: enabled,
      );
      if (!updated) {
        throw const DetoxException('Failed to update content filter.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to update content filter.');
    }
  }

  @override
  Future<void> cancelCategoryDisable(ContentCategory category) async {
    try {
      final canceled = await _dataSource.cancelCategoryDisable(category);
      if (!canceled) {
        throw const DetoxException('Failed to cancel filter timer.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to cancel filter timer.');
    }
  }

  @override
  Future<void> setSocialFeatureBlocking({
    required SocialFeedFeature feature,
    required bool enabled,
  }) async {
    try {
      final updated = await _dataSource.setSocialFeatureBlocking(
        feature: feature,
        enabled: enabled,
      );
      if (!updated) {
        throw const DetoxException('Failed to update social feed filter.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(
        e.message ?? 'Failed to update social feed filter.',
      );
    }
  }

  @override
  Future<void> cancelSocialFeatureDisable(SocialFeedFeature feature) async {
    try {
      final canceled = await _dataSource.cancelSocialFeatureDisable(feature);
      if (!canceled) {
        throw const DetoxException('Failed to cancel social feed timer.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to cancel social feed timer.');
    }
  }

  @override
  Future<void> setPreventUninstall(bool enabled) async {
    try {
      final updated = await _dataSource.setPreventUninstall(enabled);
      if (!updated) {
        throw const DetoxException('Failed to update Prevent Uninstall.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to update Prevent Uninstall.');
    }
  }

  @override
  Future<void> cancelPreventUninstallDisable() async {
    try {
      final canceled = await _dataSource.cancelPreventUninstallDisable();
      if (!canceled) {
        throw const DetoxException(
          'Failed to cancel Prevent Uninstall cooldown.',
        );
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(
        e.message ?? 'Failed to cancel Prevent Uninstall cooldown.',
      );
    }
  }

  @override
  Future<List<InstalledApp>> getInstalledApps() async {
    try {
      final raw = await _dataSource.getInstalledApps();
      return raw.map(InstalledApp.fromMap).toList();
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to load installed apps.');
    }
  }

  @override
  Future<void> addCustomDomain({
    required String listType,
    required String domain,
  }) async {
    try {
      final ok = await _dataSource.addCustomDomain(
        listType: listType,
        domain: domain,
      );
      if (!ok) {
        throw const DetoxException('Failed to save domain rule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save domain rule.');
    }
  }

  @override
  Future<void> removeCustomDomain({
    required String listType,
    required String domain,
  }) async {
    try {
      final ok = await _dataSource.removeCustomDomain(
        listType: listType,
        domain: domain,
      );
      if (!ok) {
        throw const DetoxException('Failed to remove domain rule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to remove domain rule.');
    }
  }

  @override
  Future<WordRuleSaveResult> addCustomWord({
    required String listType,
    required String input,
  }) async {
    try {
      final raw = await _dataSource.addCustomWord(
        listType: listType,
        input: input,
      );
      return WordRuleSaveResult(
        normalized: raw['normalized'] as String? ?? input.trim().toLowerCase(),
        isPhrase: raw['isPhrase'] as bool? ?? false,
      );
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save word or phrase.');
    }
  }

  @override
  Future<void> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  }) async {
    try {
      final ok = await _dataSource.removeCustomWord(
        listType: listType,
        value: value,
        isPhrase: isPhrase,
      );
      if (!ok) {
        throw const DetoxException('Failed to remove word or phrase.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to remove word or phrase.');
    }
  }

  @override
  Future<void> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  }) async {
    try {
      final ok = await _dataSource.setAppRule(
        listType: listType,
        packageName: packageName,
        add: add,
      );
      if (!ok) {
        throw const DetoxException('Failed to update app rule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to update app rule.');
    }
  }

  @override
  Future<void> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  }) async {
    try {
      final ok = await _dataSource.cancelBlacklistRemoval(
        itemType: itemType,
        value: value,
      );
      if (!ok) {
        throw const DetoxException('Failed to cancel removal timer.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to cancel removal timer.');
    }
  }
}
