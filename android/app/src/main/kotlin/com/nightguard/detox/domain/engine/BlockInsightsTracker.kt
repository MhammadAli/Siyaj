package com.nightguard.detox.domain.engine

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin/JVM local aggregate tracker for 7-day protection insights and clean streak.
 * Stores aggregate counts by category and time-of-day only — never URLs, domains, or search queries.
 */
object BlockInsightsTracker {

    const val SOURCE_CONTENT = "content"
    const val SOURCE_SOCIAL = "social"
    const val SOURCE_AI = "ai"
    const val SOURCE_APP = "app"
    const val SOURCE_TAMPER = "tamper"

    const val PERIOD_MORNING = "morning"
    const val PERIOD_AFTERNOON = "afternoon"
    const val PERIOD_EVENING = "evening"
    const val PERIOD_NIGHT = "night"

    private const val MS_PER_DAY = 24L * 60L * 60L * 1_000L

    data class DailyBucket(
        val dayKey: String,
        val content: Int = 0,
        val social: Int = 0,
        val ai: Int = 0,
        val app: Int = 0,
        val tamper: Int = 0,
        val morning: Int = 0,
        val afternoon: Int = 0,
        val evening: Int = 0,
        val night: Int = 0
    ) {
        val total: Int
            get() = content + social + ai + app + tamper
    }

    data class InsightsSnapshot(
        val days: List<Pair<String, Int>>,
        val byCategory: Map<String, Int>,
        val byPeriod: Map<String, Int>,
        val peakPeriod: String
    )

    fun dayKeyForMillis(
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        return formatCalendarDayKey(cal)
    }

    fun periodForHour(hour24: Int): String = when (hour24.coerceIn(0, 23)) {
        in 6..11 -> PERIOD_MORNING
        in 12..17 -> PERIOD_AFTERNOON
        in 18..21 -> PERIOD_EVENING
        else -> PERIOD_NIGHT
    }

    fun shouldResetCleanStreak(source: String): Boolean {
        return source == SOURCE_CONTENT || source == SOURCE_AI
    }

    fun daysBetweenDayKeys(fromKey: String?, toKey: String): Int {
        val fromCal = parseDayKeyUtc(fromKey) ?: return 0
        val toCal = parseDayKeyUtc(toKey) ?: return 0
        val diffMs = toCal.timeInMillis - fromCal.timeInMillis
        if (diffMs <= 0L) return 0
        return (diffMs / MS_PER_DAY).toInt()
    }

    fun last7DayKeys(todayKey: String): List<String> {
        val base = parseDayKeyUtc(todayKey) ?: return listOf(todayKey)
        val keys = ArrayList<String>(7)
        for (offset in -6..0) {
            val cal = (base.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            keys.add(formatCalendarDayKey(cal))
        }
        return keys
    }

    fun recordEvent(
        buckets: Map<String, DailyBucket>,
        nowMs: Long,
        source: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Map<String, DailyBucket> {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val todayKey = formatCalendarDayKey(cal)
        val period = periodForHour(cal.get(Calendar.HOUR_OF_DAY))
        val keepKeys = last7DayKeys(todayKey).toSet()

        val existing = buckets[todayKey] ?: DailyBucket(dayKey = todayKey)
        val updated = when (source) {
            SOURCE_CONTENT -> existing.copy(content = existing.content + 1)
            SOURCE_SOCIAL -> existing.copy(social = existing.social + 1)
            SOURCE_AI -> existing.copy(ai = existing.ai + 1)
            SOURCE_APP -> existing.copy(app = existing.app + 1)
            SOURCE_TAMPER -> existing.copy(tamper = existing.tamper + 1)
            else -> existing.copy(content = existing.content + 1)
        }.let { b ->
            when (period) {
                PERIOD_MORNING -> b.copy(morning = b.morning + 1)
                PERIOD_AFTERNOON -> b.copy(afternoon = b.afternoon + 1)
                PERIOD_EVENING -> b.copy(evening = b.evening + 1)
                else -> b.copy(night = b.night + 1)
            }
        }

        val next = LinkedHashMap<String, DailyBucket>()
        for (key in keepKeys) {
            if (key == todayKey) {
                next[key] = updated
            } else {
                buckets[key]?.let { next[key] = it }
            }
        }
        return next
    }

    fun buildSnapshot(
        buckets: Map<String, DailyBucket>,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): InsightsSnapshot {
        val todayKey = dayKeyForMillis(nowMs, timeZone)
        val orderedKeys = last7DayKeys(todayKey)

        var content = 0
        var social = 0
        var ai = 0
        var app = 0
        var tamper = 0
        var morning = 0
        var afternoon = 0
        var evening = 0
        var night = 0

        val days = ArrayList<Pair<String, Int>>(orderedKeys.size)
        for (key in orderedKeys) {
            val bucket = buckets[key]
            val total = bucket?.total ?: 0
            days.add(key to total)
            if (bucket != null) {
                content += bucket.content
                social += bucket.social
                ai += bucket.ai
                app += bucket.app
                tamper += bucket.tamper
                morning += bucket.morning
                afternoon += bucket.afternoon
                evening += bucket.evening
                night += bucket.night
            }
        }

        val byCategory = linkedMapOf(
            SOURCE_CONTENT to content,
            SOURCE_SOCIAL to social,
            SOURCE_AI to ai,
            SOURCE_APP to app,
            SOURCE_TAMPER to tamper
        )
        val byPeriod = linkedMapOf(
            PERIOD_MORNING to morning,
            PERIOD_AFTERNOON to afternoon,
            PERIOD_EVENING to evening,
            PERIOD_NIGHT to night
        )

        val total7d = content + social + ai + app + tamper
        val peakPeriod = if (total7d <= 0) {
            ""
        } else {
            byPeriod.entries.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ""
        }

        return InsightsSnapshot(
            days = days,
            byCategory = byCategory,
            byPeriod = byPeriod,
            peakPeriod = peakPeriod
        )
    }

    fun serialize(buckets: Map<String, DailyBucket>): String {
        if (buckets.isEmpty()) return ""
        return buckets.values
            .sortedBy { it.dayKey }
            .joinToString("\n") { b ->
                "${b.dayKey}|${b.content}|${b.social}|${b.ai}|${b.app}|${b.tamper}|${b.morning}|${b.afternoon}|${b.evening}|${b.night}"
            }
    }

    fun deserialize(raw: String?): Map<String, DailyBucket> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, DailyBucket>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val parts = trimmed.split("|")
            if (parts.size < 10) continue
            val key = parts[0].trim()
            if (parseDayKeyUtc(key) == null) continue
            val content = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val social = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val ai = parts[3].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val app = parts[4].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val tamper = parts[5].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val morning = parts[6].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val afternoon = parts[7].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val evening = parts[8].toIntOrNull()?.coerceAtLeast(0) ?: continue
            val night = parts[9].toIntOrNull()?.coerceAtLeast(0) ?: continue
            out[key] = DailyBucket(
                dayKey = key,
                content = content,
                social = social,
                ai = ai,
                app = app,
                tamper = tamper,
                morning = morning,
                afternoon = afternoon,
                evening = evening,
                night = night
            )
        }
        return out
    }

    private fun formatCalendarDayKey(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun parseDayKeyUtc(dayKey: String?): Calendar? {
        if (dayKey.isNullOrBlank()) return null
        val parts = dayKey.trim().split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (year < 1970 || month !in 1..12 || day !in 1..31) return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
