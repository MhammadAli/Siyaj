package com.nightguard.detox.domain.engine

/**
 * Pure Kotlin/JVM progressive cool-down state machine for repeated block incidents.
 *
 * Rules:
 * - 5 distinct strikes inside a 5-minute rolling window trigger a cool-down.
 * - Events within 10 seconds of the last counted strike are deduplicated.
 * - Strike 4 emits a warning targeting the upcoming cool-down duration.
 * - Progressive escalation: 5m -> 15m -> 30m (capped).
 * - Escalation resets to 5m after 2 hours clean following the actual end of the last cool-down.
 */
object RepeatBlockCooldownEngine {

    const val STRIKE_THRESHOLD = 5
    const val WARNING_STRIKE_COUNT = 4
    const val STRIKE_WINDOW_MS = 5L * 60L * 1_000L
    const val STRIKE_DEDUP_MS = 10L * 1_000L
    const val ESCALATION_RESET_CLEAN_MS = 2L * 60L * 60L * 1_000L

    val ESCALATION_DURATIONS_MS = longArrayOf(
        5L * 60L * 1_000L,
        15L * 60L * 1_000L,
        30L * 60L * 1_000L
    )

    data class StrikeSample(
        val wallMs: Long,
        val elapsedMs: Long
    )

    data class RepeatBlockState(
        val strikes: List<StrikeSample> = emptyList(),
        val escalationLevel: Int = 0,
        val lastCooldownEndWallMs: Long = 0L,
        val lastCooldownEndElapsedMs: Long = 0L,
        val activeCooldownAnchor: CooldownState.CooldownAnchor? = null
    )

    sealed class StrikeOutcome {
        data class AlreadyInCooldown(
            val remainingMs: Long,
            val cooldownDurationMinutes: Int
        ) : StrikeOutcome()

        data class Deduplicated(
            val strikeCount: Int,
            val nextCooldownMinutes: Int
        ) : StrikeOutcome()

        data class StrikeRecorded(
            val strikeCount: Int,
            val strikesRemaining: Int,
            val isWarning: Boolean,
            val nextCooldownMinutes: Int
        ) : StrikeOutcome()

        data class CooldownTriggered(
            val durationMs: Long,
            val durationMinutes: Int,
            val escalationLevel: Int
        ) : StrikeOutcome()
    }

    fun elapsedBetween(
        fromWallMs: Long,
        fromElapsedMs: Long,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Long {
        return if (fromElapsedMs > 0L && nowElapsedMs >= fromElapsedMs) {
            nowElapsedMs - fromElapsedMs
        } else {
            (nowWallMs - fromWallMs).coerceAtLeast(0L)
        }
    }

    fun durationForEscalationLevel(level: Int): Long {
        val index = level.coerceIn(0, ESCALATION_DURATIONS_MS.lastIndex)
        return ESCALATION_DURATIONS_MS[index]
    }

    fun activeCooldownDurationMinutes(state: RepeatBlockState): Int {
        val levelIndex = (state.escalationLevel - 1).coerceAtLeast(0)
        return (durationForEscalationLevel(levelIndex) / 60_000L).toInt()
    }

    fun remainingCooldownMs(
        state: RepeatBlockState,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Long {
        return CooldownState.evaluateRemainingMs(
            anchor = state.activeCooldownAnchor,
            nowWallMs = nowWallMs,
            nowElapsedMs = nowElapsedMs
        )
    }

    fun reconcile(
        state: RepeatBlockState,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): RepeatBlockState {
        var escalationLevel = state.escalationLevel.coerceIn(0, ESCALATION_DURATIONS_MS.size)
        var lastEndWallMs = state.lastCooldownEndWallMs
        var lastEndElapsedMs = state.lastCooldownEndElapsedMs
        var activeAnchor = state.activeCooldownAnchor

        if (activeAnchor != null) {
            val remaining = CooldownState.evaluateRemainingMs(activeAnchor, nowWallMs, nowElapsedMs)
            if (remaining > 0L) {
                if (nowElapsedMs < activeAnchor.anchorElapsedMs) {
                    activeAnchor = CooldownState.reanchor(activeAnchor, nowWallMs, nowElapsedMs)
                }
            } else {
                val endedAnchor = activeAnchor
                activeAnchor = null
                lastEndWallMs = endedAnchor.anchorWallMs + endedAnchor.remainingAtAnchorMs
                lastEndElapsedMs = if (nowElapsedMs >= endedAnchor.anchorElapsedMs) {
                    endedAnchor.anchorElapsedMs + endedAnchor.remainingAtAnchorMs
                } else {
                    0L
                }
            }
        }

        if (activeAnchor == null && escalationLevel > 0) {
            val cleanMs = elapsedBetween(
                fromWallMs = lastEndWallMs,
                fromElapsedMs = lastEndElapsedMs,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            if (cleanMs >= ESCALATION_RESET_CLEAN_MS) {
                escalationLevel = 0
                lastEndWallMs = 0L
                lastEndElapsedMs = 0L
            }
        }

        val prunedStrikes = if (activeAnchor != null) {
            emptyList()
        } else {
            state.strikes.filter { sample ->
                elapsedBetween(
                    fromWallMs = sample.wallMs,
                    fromElapsedMs = sample.elapsedMs,
                    nowWallMs = nowWallMs,
                    nowElapsedMs = nowElapsedMs
                ) < STRIKE_WINDOW_MS
            }
        }

        return RepeatBlockState(
            strikes = prunedStrikes,
            escalationLevel = escalationLevel,
            lastCooldownEndWallMs = lastEndWallMs,
            lastCooldownEndElapsedMs = lastEndElapsedMs,
            activeCooldownAnchor = activeAnchor
        )
    }

    fun recordStrike(
        state: RepeatBlockState,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Pair<RepeatBlockState, StrikeOutcome> {
        val reconciled = reconcile(state, nowWallMs, nowElapsedMs)
        if (reconciled.activeCooldownAnchor != null) {
            return reconciled to StrikeOutcome.AlreadyInCooldown(
                remainingMs = remainingCooldownMs(reconciled, nowWallMs, nowElapsedMs),
                cooldownDurationMinutes = activeCooldownDurationMinutes(reconciled)
            )
        }

        val nextDurationMs = durationForEscalationLevel(reconciled.escalationLevel)
        val nextMinutes = (nextDurationMs / 60_000L).toInt()

        val lastStrike = reconciled.strikes.lastOrNull()
        if (lastStrike != null) {
            val sinceLastMs = elapsedBetween(
                fromWallMs = lastStrike.wallMs,
                fromElapsedMs = lastStrike.elapsedMs,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            if (sinceLastMs < STRIKE_DEDUP_MS) {
                return reconciled to StrikeOutcome.Deduplicated(
                    strikeCount = reconciled.strikes.size,
                    nextCooldownMinutes = nextMinutes
                )
            }
        }

        val updatedStrikes = reconciled.strikes + StrikeSample(nowWallMs, nowElapsedMs)
        if (updatedStrikes.size >= STRIKE_THRESHOLD) {
            val anchor = CooldownState.start(
                durationMs = nextDurationMs,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            val nextLevel = (reconciled.escalationLevel + 1).coerceAtMost(ESCALATION_DURATIONS_MS.size)
            val nextState = RepeatBlockState(
                strikes = emptyList(),
                escalationLevel = nextLevel,
                lastCooldownEndWallMs = 0L,
                lastCooldownEndElapsedMs = 0L,
                activeCooldownAnchor = anchor
            )
            return nextState to StrikeOutcome.CooldownTriggered(
                durationMs = nextDurationMs,
                durationMinutes = nextMinutes,
                escalationLevel = nextLevel
            )
        }

        val strikeCount = updatedStrikes.size
        val nextState = reconciled.copy(strikes = updatedStrikes)
        return nextState to StrikeOutcome.StrikeRecorded(
            strikeCount = strikeCount,
            strikesRemaining = STRIKE_THRESHOLD - strikeCount,
            isWarning = strikeCount == WARNING_STRIKE_COUNT,
            nextCooldownMinutes = nextMinutes
        )
    }

    fun formatWarningSubtitle(strikeCount: Int, nextCooldownMinutes: Int): String {
        return "Warning: $strikeCount of $STRIKE_THRESHOLD recent blocks. 1 more triggers a $nextCooldownMinutes-minute cool-down."
    }

    fun serializeStrikes(strikes: List<StrikeSample>): String {
        if (strikes.isEmpty()) return ""
        return strikes.joinToString(",") { "${it.wallMs}:${it.elapsedMs}" }
    }

    fun deserializeStrikes(raw: String?): List<StrikeSample> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = mutableListOf<StrikeSample>()
        for (token in raw.split(",")) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue
            val sep = trimmed.indexOf(':')
            if (sep <= 0 || sep >= trimmed.length - 1) continue
            val wall = trimmed.substring(0, sep).toLongOrNull() ?: continue
            val elapsed = trimmed.substring(sep + 1).toLongOrNull() ?: continue
            result.add(StrikeSample(wallMs = wall, elapsedMs = elapsed))
        }
        return result
    }
}
