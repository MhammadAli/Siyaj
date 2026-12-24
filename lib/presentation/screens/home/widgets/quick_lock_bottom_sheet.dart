import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';

/// Modal picker allowing the user to start an immediate timed Quick Focus lock.
class QuickLockBottomSheet extends StatefulWidget {
  final int initialMinutes;

  const QuickLockBottomSheet({
    super.key,
    this.initialMinutes = 5,
  });

  static const List<int> presets = [5, 15, 30, 60];

  static Future<int?> show(BuildContext context, {int initialMinutes = 5}) {
    return showModalBottomSheet<int>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) => QuickLockBottomSheet(initialMinutes: initialMinutes),
    );
  }

  @override
  State<QuickLockBottomSheet> createState() => _QuickLockBottomSheetState();
}

class _QuickLockBottomSheetState extends State<QuickLockBottomSheet> {
  late int _selectedMinutes;

  @override
  void initState() {
    super.initState();
    _selectedMinutes = widget.initialMinutes;
  }

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                margin: const EdgeInsets.only(bottom: 20),
                decoration: BoxDecoration(
                  color: NightGuardColors.border,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            const Text(
              'Quick Focus Lock',
              style: TextStyle(
                fontSize: 20,
                fontWeight: FontWeight.bold,
                color: NightGuardColors.textPrimary,
              ),
            ),
            const SizedBox(height: 6),
            const Text(
              'Your device locks immediately and cannot be unlocked early. Phone, Contacts & Clock remain accessible.',
              style: TextStyle(
                fontSize: 13,
                color: NightGuardColors.textSecondary,
                height: 1.35,
              ),
            ),
            const SizedBox(height: 18),
            Row(
              children: [
                for (var i = 0; i < QuickLockBottomSheet.presets.length; i++) ...[
                  if (i > 0) const SizedBox(width: 10),
                  Expanded(
                    child: _PresetChip(
                      minutes: QuickLockBottomSheet.presets[i],
                      selected:
                          _selectedMinutes == QuickLockBottomSheet.presets[i],
                      onTap: () => setState(
                        () => _selectedMinutes = QuickLockBottomSheet.presets[i],
                      ),
                    ),
                  ),
                ],
              ],
            ),
            const SizedBox(height: 20),
            FilledButton.icon(
              onPressed: () => Navigator.pop(context, _selectedMinutes),
              icon: const Icon(Icons.lock_clock_rounded, size: 18),
              label: Text(
                'Lock for $_selectedMinutes Minutes',
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
              style: FilledButton.styleFrom(
                backgroundColor: NightGuardColors.indigo,
                padding: const EdgeInsets.symmetric(vertical: 14),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _PresetChip extends StatelessWidget {
  final int minutes;
  final bool selected;
  final VoidCallback onTap;

  const _PresetChip({
    required this.minutes,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 160),
        padding: const EdgeInsets.symmetric(vertical: 14),
        decoration: BoxDecoration(
          color: selected
              ? NightGuardColors.indigo.withValues(alpha: 0.24)
              : NightGuardColors.canvas,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(
            color: selected
                ? NightGuardColors.indigoSoft
                : NightGuardColors.border,
            width: selected ? 1.5 : 1,
          ),
        ),
        child: Center(
          child: Text(
            '${minutes}m',
            style: TextStyle(
              fontSize: 15,
              fontWeight: FontWeight.w700,
              color: selected
                  ? NightGuardColors.textPrimary
                  : NightGuardColors.textSecondary,
            ),
          ),
        ),
      ),
    );
  }
}
