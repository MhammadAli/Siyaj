import '../entities/screen_guard_status.dart';

/// Repository contract for managing native on-device AI Screen Guard.
abstract interface class ScreenGuardRepository {
  Future<ScreenGuardStatus> getStatus();

  Future<bool> startGuard();

  Future<bool> stopGuard();

  Future<bool> cancelDisableCooldown();

  Future<bool> setStrictMode(bool enabled);

  Future<bool> openOemBatterySettings();
}
