package com.nightguard.detox.domain.engine

/**
 * Pure Kotlin monotonic-hardened cooldown calculator for delayed disable switches
 * (24h for Drugs/Gambling/Dating categories, 72h for Prevent Uninstall).
 */
object CooldownState {
    const val CATEGORY_DISABLE_COOLDOWN_MS: Long = 24L * 60L * 60L * 1_000L
    const val BLACKLIST_REMOVAL_COOLDOWN_MS: Long = 24L * 60L * 60L * 1_000L
    const val PREVENT_UNINSTALL_COOLDOWN_MS: Long = 72L * 60L * 60L * 1_000L
    const val SCREEN_GUARD_DISABLE_COOLDOWN_MS: Long = 72L * 60L * 60L * 1_000L

    data class CooldownAnchor(
        val remainingAtAnchorMs: Long,
        val anchorWallMs: Long,
        val anchorElapsedMs: Long
    )

    fun start(
        durationMs: Long,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): CooldownAnchor {
        return CooldownAnchor(
            remainingAtAnchorMs = durationMs.coerceAtLeast(0L),
            anchorWallMs = nowWallMs,
            anchorElapsedMs = nowElapsedMs
        )
    }

    fun evaluateRemainingMs(
        anchor: CooldownAnchor?,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Long {
        if (anchor == null || anchor.remainingAtAnchorMs <= 0L) return 0L
        val elapsedMs = if (nowElapsedMs >= anchor.anchorElapsedMs) {
            // Same boot session: monotonic clock cannot be tricked by changing device date/time.
            nowElapsedMs - anchor.anchorElapsedMs
        } else {
            // Device rebooted since anchor was recorded: fall back to elapsed wall time.
            (nowWallMs - anchor.anchorWallMs).coerceAtLeast(0L)
        }
        return (anchor.remainingAtAnchorMs - elapsedMs).coerceAtLeast(0L)
    }

    fun reanchor(
        anchor: CooldownAnchor?,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): CooldownAnchor? {
        if (anchor == null) return null
        val remaining = evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
        if (remaining <= 0L) return null
        return CooldownAnchor(
            remainingAtAnchorMs = remaining,
            anchorWallMs = nowWallMs,
            anchorElapsedMs = nowElapsedMs
        )
    }
}
