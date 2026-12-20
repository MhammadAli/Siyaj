import '../entities/screen_guard_status.dart';
import '../repositories/screen_guard_repository.dart';

/// Cancels a pending 72-hour AI Screen Guard disable cooldown.
class CancelScreenGuardDisable {
  final ScreenGuardRepository _repository;

  const CancelScreenGuardDisable(this._repository);

  Future<ScreenGuardStatus> call() async {
    await _repository.cancelDisableCooldown();
    return _repository.getStatus();
  }
}
