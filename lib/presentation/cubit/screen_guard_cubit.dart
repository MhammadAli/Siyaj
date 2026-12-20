import 'package:flutter_bloc/flutter_bloc.dart';
import '../../domain/exceptions/screen_guard_exception.dart';
import '../../domain/usecases/cancel_screen_guard_disable.dart';
import '../../domain/usecases/get_screen_guard_status.dart';
import '../../domain/usecases/open_oem_battery_settings.dart';
import '../../domain/usecases/set_screen_guard_strict_mode.dart';
import '../../domain/usecases/start_screen_guard.dart';
import '../../domain/usecases/stop_screen_guard.dart';
import 'screen_guard_state.dart';

/// Coordinates native AI Screen Guard controls and lightweight stats polling via domain use cases.
class ScreenGuardCubit extends Cubit<ScreenGuardState> {
  final GetScreenGuardStatus _getScreenGuardStatus;
  final StartScreenGuard _startScreenGuard;
  final StopScreenGuard _stopScreenGuard;
  final CancelScreenGuardDisable _cancelScreenGuardDisable;
  final SetScreenGuardStrictMode _setScreenGuardStrictMode;
  final OpenOemBatterySettings _openOemBatterySettings;

  ScreenGuardCubit({
    required GetScreenGuardStatus getScreenGuardStatus,
    required StartScreenGuard startScreenGuard,
    required StopScreenGuard stopScreenGuard,
    required CancelScreenGuardDisable cancelScreenGuardDisable,
    required SetScreenGuardStrictMode setScreenGuardStrictMode,
    required OpenOemBatterySettings openOemBatterySettings,
  }) : this._(
         getScreenGuardStatus: getScreenGuardStatus,
         startScreenGuard: startScreenGuard,
         stopScreenGuard: stopScreenGuard,
         cancelScreenGuardDisable: cancelScreenGuardDisable,
         setScreenGuardStrictMode: setScreenGuardStrictMode,
         openOemBatterySettings: openOemBatterySettings,
       );

  ScreenGuardCubit._({
    required this._getScreenGuardStatus,
    required this._startScreenGuard,
    required this._stopScreenGuard,
    required this._cancelScreenGuardDisable,
    required this._setScreenGuardStrictMode,
    required this._openOemBatterySettings,
  }) : super(const ScreenGuardState()) {
    refresh();
  }

  Future<void> refresh() async {
    if (isClosed) return;
    try {
      final status = await _getScreenGuardStatus();
      if (!isClosed) {
        emit(state.copyWith(status: status, isLoading: false, clearError: true));
      }
    } catch (e) {
      if (!isClosed) {
        emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
      }
    }
  }

  Future<void> toggleGuard() async {
    if (state.isBusy || isClosed) return;
    emit(state.copyWith(isBusy: true, clearError: true));
    try {
      final updated = state.status.isRunning
          ? await _stopScreenGuard()
          : await _startScreenGuard();
      if (!isClosed) {
        emit(state.copyWith(status: updated, isBusy: false, clearError: true));
      }
    } catch (e) {
      var latestStatus = state.status;
      try {
        latestStatus = await _getScreenGuardStatus();
      } catch (_) {
        // Keep previous snapshot if status refresh also fails.
      }
      if (!isClosed) {
        emit(
          state.copyWith(
            status: latestStatus,
            isBusy: false,
            errorMessage: _formatError(e),
            errorCode: e is ScreenGuardException ? e.code : null,
          ),
        );
      }
    }
  }

  Future<void> cancelDisableCooldown() async {
    if (state.isBusy || isClosed) return;
    emit(state.copyWith(isBusy: true, clearError: true));
    try {
      final updated = await _cancelScreenGuardDisable();
      if (!isClosed) {
        emit(state.copyWith(status: updated, isBusy: false, clearError: true));
      }
    } catch (e) {
      if (!isClosed) {
        emit(
          state.copyWith(
            isBusy: false,
            errorMessage: _formatError(e),
            errorCode: e is ScreenGuardException ? e.code : null,
          ),
        );
      }
    }
  }

  Future<void> setStrictMode(
    bool enabled, {
    required bool isSessionActive,
  }) async {
    final previous = state.status;
    if (!isSessionActive) {
      emit(
        state.copyWith(
          status: previous.copyWith(isStrictMode: enabled),
          clearError: true,
        ),
      );
    }

    try {
      final refreshed = await _setScreenGuardStrictMode(
        enabled: enabled,
        isSessionActive: isSessionActive,
      );
      if (!isClosed) {
        emit(state.copyWith(status: refreshed, clearError: true));
      }
    } catch (e) {
      if (!isClosed) {
        emit(
          state.copyWith(
            status: previous,
            errorMessage: _formatError(e),
            errorCode: e is ScreenGuardException ? e.code : null,
          ),
        );
      }
    }
  }

  Future<void> openOemBatterySettings() async {
    try {
      await _openOemBatterySettings();
    } catch (e) {
      if (!isClosed) {
        emit(state.copyWith(errorMessage: _formatError(e)));
      }
    }
  }

  void clearError() {
    if (state.errorMessage != null) {
      emit(state.copyWith(clearError: true));
    }
  }

  String _formatError(Object error) {
    if (error is ScreenGuardException) {
      return error.message;
    }
    return error.toString();
  }
}
