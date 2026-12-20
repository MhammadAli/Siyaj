import 'package:flutter/services.dart';
import '../../domain/entities/screen_guard_status.dart';

/// Platform abstraction for communicating with native Android AI Screen Guard.
abstract interface class ScreenGuardPlatformDataSource {
  Future<ScreenGuardStatus> getStatus();

  Future<bool> startGuard();

  Future<bool> stopGuard();

  Future<bool> cancelDisableCooldown();

  Future<bool> setStrictMode(bool enabled);

  Future<bool> openOemBatterySettings();
}

/// MethodChannel implementation backed by `com.nightguard.detox/screen_guard`.
class MethodChannelScreenGuardDataSource
    implements ScreenGuardPlatformDataSource {
  static const MethodChannel _defaultChannel = MethodChannel(
    'com.nightguard.detox/screen_guard',
  );

  final MethodChannel _channel;

  const MethodChannelScreenGuardDataSource({MethodChannel? channel})
    : _channel = channel ?? _defaultChannel;

  @override
  Future<ScreenGuardStatus> getStatus() async {
    final raw = await _channel.invokeMethod<Map<Object?, Object?>>(
      'getScreenGuardStatus',
    );
    if (raw == null) {
      return const ScreenGuardStatus.initial();
    }
    return ScreenGuardStatus.fromMap(raw);
  }

  @override
  Future<bool> startGuard() async {
    final result = await _channel.invokeMethod<bool>('startScreenGuard');
    return result ?? false;
  }

  @override
  Future<bool> stopGuard() async {
    final result = await _channel.invokeMethod<bool>('stopScreenGuard');
    return result ?? false;
  }

  @override
  Future<bool> cancelDisableCooldown() async {
    final result = await _channel.invokeMethod<bool>(
      'cancelScreenGuardDisable',
    );
    return result ?? false;
  }

  @override
  Future<bool> setStrictMode(bool enabled) async {
    final result = await _channel.invokeMethod<bool>('setStrictMode', {
      'enabled': enabled,
    });
    return result ?? false;
  }

  @override
  Future<bool> openOemBatterySettings() async {
    final result = await _channel.invokeMethod<bool>(
      'openOemBatterySettings',
    );
    return result ?? false;
  }
}
