import 'package:flutter/services.dart';
import '../../domain/entities/screen_guard_status.dart';
import '../../domain/exceptions/screen_guard_exception.dart';
import '../../domain/repositories/screen_guard_repository.dart';
import '../datasources/screen_guard_platform_datasource.dart';

/// Repository implementation backed by [ScreenGuardPlatformDataSource].
class ScreenGuardRepositoryImpl implements ScreenGuardRepository {
  final ScreenGuardPlatformDataSource _dataSource;

  const ScreenGuardRepositoryImpl(this._dataSource);

  @override
  Future<ScreenGuardStatus> getStatus() async {
    try {
      return await _dataSource.getStatus();
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? 'Failed to load AI Screen Guard status.',
        code: e.code,
      );
    }
  }

  @override
  Future<bool> startGuard() async {
    try {
      return await _dataSource.startGuard();
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? e.code,
        code: e.code,
      );
    }
  }

  @override
  Future<bool> stopGuard() async {
    try {
      return await _dataSource.stopGuard();
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? e.code,
        code: e.code,
      );
    }
  }

  @override
  Future<bool> cancelDisableCooldown() async {
    try {
      return await _dataSource.cancelDisableCooldown();
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? e.code,
        code: e.code,
      );
    }
  }

  @override
  Future<bool> setStrictMode(bool enabled) async {
    try {
      return await _dataSource.setStrictMode(enabled);
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? e.code,
        code: e.code,
      );
    }
  }

  @override
  Future<bool> openOemBatterySettings() async {
    try {
      return await _dataSource.openOemBatterySettings();
    } on ScreenGuardException {
      rethrow;
    } on PlatformException catch (e) {
      throw ScreenGuardException(
        e.message ?? e.code,
        code: e.code,
      );
    }
  }
}
