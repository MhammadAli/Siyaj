import 'dart:async';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../domain/entities/content_category.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_schedule_window.dart';
import '../../domain/entities/detox_status.dart';
import '../../domain/entities/installed_app.dart';
import '../../domain/entities/social_feed_feature.dart';
import '../../domain/exceptions/detox_exception.dart';
import '../../domain/repositories/detox_repository.dart';
import '../../domain/usecases/cancel_detox_schedule.dart';
import '../../domain/usecases/get_detox_status.dart';
import '../../domain/usecases/request_detox_permission.dart';
import '../../domain/usecases/save_detox_schedule.dart';
import '../../domain/usecases/toggle_content_category.dart';
import '../../domain/usecases/watch_detox_events.dart';
import 'detox_state.dart';

/// Coordinates domain use cases and native session event updates for the UI.
class DetoxCubit extends Cubit<DetoxState> {
  final GetDetoxStatus _getDetoxStatus;
  final SaveDetoxSchedule _saveDetoxSchedule;
  final CancelDetoxSchedule _cancelDetoxSchedule;
  final RequestDetoxPermission _requestDetoxPermission;
  final ToggleContentCategory _toggleContentCategory;
  final WatchDetoxEvents _watchDetoxEvents;
  final DetoxRepository? repository;

  StreamSubscription<DetoxSessionEvent>? _eventSubscription;

  DetoxCubit({
    required this._getDetoxStatus,
    required this._saveDetoxSchedule,
    required this._cancelDetoxSchedule,
    required this._requestDetoxPermission,
    required this._toggleContentCategory,
    required this._watchDetoxEvents,
    this.repository,
  }) : super(const DetoxState()) {
    loadInitialStatus();
    _eventSubscription = _watchDetoxEvents().listen((_) => refresh());
  }

  Future<void> loadInitialStatus() async {
    emit(state.copyWith(isLoading: true, clearError: true));
    try {
      final status = await _getDetoxStatus();
      emit(state.copyWith(status: status, isLoading: false, clearError: true));
    } catch (e) {
      emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
    }
  }

  Future<void> refresh() async {
    try {
      final status = await _getDetoxStatus();
      emit(state.copyWith(status: status, isLoading: false, clearError: true));
    } catch (e) {
      emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
    }
  }

  Future<bool> saveSchedule(DayTime start, DayTime end) {
    return _runScheduleMutation(
      () => _saveDetoxSchedule(
        startTime: start,
        endTime: end,
        isCurrentlyActive: state.status.schedule.isActive,
      ),
    );
  }

  Future<bool> saveScheduleWindows(List<DetoxScheduleWindow> windows) {
    final repo = repository;
    if (repo == null) return Future.value(false);
    if (state.status.schedule.isActive) {
      emit(
        state.copyWith(
          errorMessage: 'Cannot modify schedule during an active session.',
        ),
      );
      return Future.value(false);
    }
    return _runScheduleMutation(() async {
      await repo.saveScheduleWindows(windows);
      return _getDetoxStatus();
    });
  }

  Future<bool> startQuickFocus(int durationMinutes) {
    final repo = repository;
    if (repo == null) return Future.value(false);
    return _runScheduleMutation(() async {
      await repo.startQuickFocus(durationMinutes);
      return _getDetoxStatus();
    });
  }

  Future<void> completeOnboarding() async {
    final repo = repository;
    if (repo == null) return;
    try {
      await repo.completeOnboarding();
      await refresh();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  Future<List<InstalledApp>> getInstalledApps() async {
    final repo = repository;
    if (repo == null) return const [];
    return repo.getInstalledApps();
  }

  Future<String?> addCustomDomain({
    required String listType,
    required String domain,
  }) async {
    final repo = repository;
    if (repo == null) return 'Repository unavailable.';
    try {
      await repo.addCustomDomain(listType: listType, domain: domain);
      await refresh();
      return null;
    } catch (e) {
      return _formatError(e);
    }
  }

  Future<String?> removeCustomDomain({
    required String listType,
    required String domain,
  }) async {
    final repo = repository;
    if (repo == null) return 'Repository unavailable.';
    try {
      await repo.removeCustomDomain(listType: listType, domain: domain);
      await refresh();
      return null;
    } catch (e) {
      return _formatError(e);
    }
  }

  Future<({WordRuleSaveResult? result, String? error})> addCustomWord({
    required String listType,
    required String input,
  }) async {
    final repo = repository;
    if (repo == null) return (result: null, error: 'Repository unavailable.');
    try {
      final saved = await repo.addCustomWord(listType: listType, input: input);
      await refresh();
      return (result: saved, error: null);
    } catch (e) {
      return (result: null, error: _formatError(e));
    }
  }

  Future<String?> removeCustomWord({
    required String listType,
    required String value,
    required bool isPhrase,
  }) async {
    final repo = repository;
    if (repo == null) return 'Repository unavailable.';
    try {
      await repo.removeCustomWord(
        listType: listType,
        value: value,
        isPhrase: isPhrase,
      );
      await refresh();
      return null;
    } catch (e) {
      return _formatError(e);
    }
  }

  Future<String?> setAppRule({
    required String listType,
    required String packageName,
    required bool add,
  }) async {
    final repo = repository;
    if (repo == null) return 'Repository unavailable.';
    try {
      await repo.setAppRule(
        listType: listType,
        packageName: packageName,
        add: add,
      );
      await refresh();
      return null;
    } catch (e) {
      return _formatError(e);
    }
  }

  Future<String?> cancelBlacklistRemoval({
    required String itemType,
    required String value,
  }) async {
    final repo = repository;
    if (repo == null) return 'Repository unavailable.';
    try {
      await repo.cancelBlacklistRemoval(itemType: itemType, value: value);
      await refresh();
      return null;
    } catch (e) {
      return _formatError(e);
    }
  }

  Future<bool> cancelSchedule() {
    return _runScheduleMutation(
      () => _cancelDetoxSchedule(
        isCurrentlyActive: state.status.schedule.isActive,
      ),
    );
  }

  Future<void> requestPermission(DetoxPermission permission) async {
    try {
      await _requestDetoxPermission(permission);
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  Future<void> toggleCategory(ContentCategory category, bool enabled) async {
    if (category.isAlwaysEnabled && !enabled) {
      emit(
        state.copyWith(
          errorMessage: 'Adult Sites protection is always enabled.',
        ),
      );
      return;
    }
    if (state.status.schedule.isActive && !enabled) {
      emit(
        state.copyWith(
          errorMessage:
              'Cannot modify content filters during an active session.',
        ),
      );
      return;
    }

    final previousStatus = state.status;
    if (enabled) {
      final updatedCategories = Set<ContentCategory>.from(
        previousStatus.enabledCategories,
      )..add(category);
      final updatedCooldowns = Map<ContentCategory, int>.from(
        previousStatus.categoryDisableUnlockAtMillis,
      )..remove(category);
      emit(
        state.copyWith(
          status: previousStatus.copyWith(
            enabledCategories: Set<ContentCategory>.unmodifiable(
              updatedCategories,
            ),
            categoryDisableUnlockAtMillis:
                Map<ContentCategory, int>.unmodifiable(updatedCooldowns),
          ),
          clearError: true,
        ),
      );
    }

    try {
      final confirmedStatus = await _toggleContentCategory(
        category: category,
        enabled: enabled,
        isCurrentlyActive: previousStatus.schedule.isActive,
      );
      emit(state.copyWith(status: confirmedStatus, clearError: true));
    } catch (e) {
      emit(
        state.copyWith(
          status: previousStatus,
          errorMessage: _formatError(e),
        ),
      );
    }
  }

  Future<void> cancelCategoryDisable(ContentCategory category) async {
    final repo = repository;
    if (repo == null) return;
    try {
      await repo.cancelCategoryDisable(category);
      await refresh();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  Future<void> toggleSocialFeature(
    SocialFeedFeature feature,
    bool enabled,
  ) async {
    final repo = repository;
    if (repo == null) return;
    if (state.status.schedule.isActive && !enabled) {
      emit(
        state.copyWith(
          errorMessage:
              'Cannot modify social feed filters during an active session.',
        ),
      );
      return;
    }

    final previousStatus = state.status;
    if (enabled) {
      final updatedFeatures = Set<SocialFeedFeature>.from(
        previousStatus.enabledSocialFeatures,
      )..add(feature);
      final updatedCooldowns = Map<SocialFeedFeature, int>.from(
        previousStatus.socialFeatureDisableUnlockAtMillis,
      )..remove(feature);
      emit(
        state.copyWith(
          status: previousStatus.copyWith(
            enabledSocialFeatures: Set<SocialFeedFeature>.unmodifiable(
              updatedFeatures,
            ),
            socialFeatureDisableUnlockAtMillis:
                Map<SocialFeedFeature, int>.unmodifiable(updatedCooldowns),
          ),
          clearError: true,
        ),
      );
    }

    try {
      await repo.setSocialFeatureBlocking(feature: feature, enabled: enabled);
      await refresh();
    } catch (e) {
      emit(
        state.copyWith(
          status: previousStatus,
          errorMessage: _formatError(e),
        ),
      );
    }
  }

  Future<void> cancelSocialFeatureDisable(SocialFeedFeature feature) async {
    final repo = repository;
    if (repo == null) return;
    try {
      await repo.cancelSocialFeatureDisable(feature);
      await refresh();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  Future<void> setPreventUninstall(bool enabled) async {
    final repo = repository;
    if (repo == null) return;
    if (state.status.schedule.isActive && !enabled) {
      emit(
        state.copyWith(
          errorMessage:
              'Cannot disable Prevent Uninstall during an active session.',
        ),
      );
      return;
    }
    try {
      await repo.setPreventUninstall(enabled);
      await refresh();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  Future<void> cancelPreventUninstallDisable() async {
    final repo = repository;
    if (repo == null) return;
    try {
      await repo.cancelPreventUninstallDisable();
      await refresh();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  void clearError() {
    if (state.errorMessage != null) {
      emit(state.copyWith(clearError: true));
    }
  }

  Future<bool> _runScheduleMutation(Future<DetoxStatus> Function() action) async {
    emit(state.copyWith(isSubmitting: true, clearError: true));
    try {
      final updated = await action();
      emit(
        state.copyWith(status: updated, isSubmitting: false, clearError: true),
      );
      return true;
    } catch (e) {
      emit(state.copyWith(isSubmitting: false, errorMessage: _formatError(e)));
      return false;
    }
  }

  String _formatError(Object error) {
    if (error is DetoxException) return error.message;
    return error.toString();
  }

  @override
  Future<void> close() async {
    await _eventSubscription?.cancel();
    return super.close();
  }
}
