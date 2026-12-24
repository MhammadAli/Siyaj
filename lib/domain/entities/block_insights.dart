/// Single day's aggregate block count for 7-day local insights.
class DailyBlockPoint {
  final String dayKey;
  final int total;

  const DailyBlockPoint({
    required this.dayKey,
    required this.total,
  });

  String get dayLetter {
    final parts = dayKey.split('-');
    if (parts.length != 3) return '•';
    final year = int.tryParse(parts[0]);
    final month = int.tryParse(parts[1]);
    final day = int.tryParse(parts[2]);
    if (year == null || month == null || day == null) return '•';
    final dt = DateTime.utc(year, month, day);
    return switch (dt.weekday) {
      DateTime.monday => 'M',
      DateTime.tuesday => 'T',
      DateTime.wednesday => 'W',
      DateTime.thursday => 'T',
      DateTime.friday => 'F',
      DateTime.saturday => 'S',
      DateTime.sunday => 'S',
      _ => '•',
    };
  }

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is DailyBlockPoint &&
          other.dayKey == dayKey &&
          other.total == total;

  @override
  int get hashCode => Object.hash(dayKey, total);
}

/// Rolling 7-day aggregate block statistics stored locally (counts only, zero URLs).
class BlockInsights {
  final List<DailyBlockPoint> days;
  final Map<String, int> byCategory;
  final Map<String, int> byPeriod;
  final String peakPeriod;

  const BlockInsights({
    this.days = const [],
    this.byCategory = const {},
    this.byPeriod = const {},
    this.peakPeriod = '',
  });

  const BlockInsights.empty() : this();

  int get total7d => days.fold<int>(0, (sum, d) => sum + d.total);

  factory BlockInsights.fromMap(Object? raw) {
    if (raw is! Map) return const BlockInsights.empty();

    final rawDays = raw['days'];
    final days = <DailyBlockPoint>[];
    if (rawDays is List) {
      for (final item in rawDays) {
        if (item is Map) {
          final key = item['dayKey'] as String? ?? '';
          final total = (item['total'] as num?)?.toInt() ?? 0;
          if (key.isNotEmpty) {
            days.add(DailyBlockPoint(dayKey: key, total: total));
          }
        }
      }
    }

    Map<String, int> parseIntMap(Object? source) {
      if (source is! Map) return const {};
      final out = <String, int>{};
      for (final entry in source.entries) {
        final k = entry.key;
        final v = (entry.value as num?)?.toInt();
        if (k is String && v != null) {
          out[k] = v;
        }
      }
      return Map<String, int>.unmodifiable(out);
    }

    return BlockInsights(
      days: List<DailyBlockPoint>.unmodifiable(days),
      byCategory: parseIntMap(raw['byCategory']),
      byPeriod: parseIntMap(raw['byPeriod']),
      peakPeriod: raw['peakPeriod'] as String? ?? '',
    );
  }

  static bool _daysEqual(List<DailyBlockPoint> a, List<DailyBlockPoint> b) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (var i = 0; i < a.length; i++) {
      if (a[i] != b[i]) return false;
    }
    return true;
  }

  static bool _mapEqual(Map<String, int> a, Map<String, int> b) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (final entry in a.entries) {
      if (b[entry.key] != entry.value) return false;
    }
    return true;
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is BlockInsights &&
        _daysEqual(other.days, days) &&
        _mapEqual(other.byCategory, byCategory) &&
        _mapEqual(other.byPeriod, byPeriod) &&
        other.peakPeriod == peakPeriod;
  }

  @override
  int get hashCode => Object.hash(
    Object.hashAll(days),
    Object.hashAllUnordered(
      byCategory.entries.map((e) => Object.hash(e.key, e.value)),
    ),
    Object.hashAllUnordered(
      byPeriod.entries.map((e) => Object.hash(e.key, e.value)),
    ),
    peakPeriod,
  );
}
