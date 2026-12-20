package com.nightguard.detox.platform.overlay

enum class EscapeState {
    LOCKED,
    LAUNCHING,
    IN_ALLOWED_APP
}

enum class EscapeAction {
    NONE,
    STAY_ALLOWED,
    RESTORE_OVERLAY
}

class AllowedAppEscapeTracker(
    private val launchGraceMs: Long = DEFAULT_LAUNCH_GRACE_MS
) {
    companion object {
        const val DEFAULT_LAUNCH_GRACE_MS = 3_500L
    }

    var state: EscapeState = EscapeState.LOCKED
        private set

    val isEscapeActive: Boolean
        get() = state != EscapeState.LOCKED

    var currentAllowedPackage: String? = null
        private set

    private var allowedPackages: Set<String> = emptySet()
    private var launchStartedAtMs: Long = 0L

    fun beginLaunch(allowedPackages: Set<String>, nowMs: Long) {
        this.allowedPackages = allowedPackages.mapNotNull(SessionUtilityPolicy::normalizePackage).toSet()
        this.state = EscapeState.LAUNCHING
        this.launchStartedAtMs = nowMs
        this.currentAllowedPackage = null
    }

    fun onForegroundPackage(packageName: String?, nowMs: Long): EscapeAction {
        if (state == EscapeState.LOCKED) return EscapeAction.NONE
        val pkg = SessionUtilityPolicy.normalizePackage(packageName) ?: return onTick(nowMs)
        val isAllowed = SessionUtilityPolicy.isAllowedDuringEscape(pkg, allowedPackages)

        return when (state) {
            EscapeState.LAUNCHING -> {
                if (isAllowed) {
                    state = EscapeState.IN_ALLOWED_APP
                    currentAllowedPackage = pkg
                    EscapeAction.STAY_ALLOWED
                } else if ((nowMs - launchStartedAtMs) >= launchGraceMs) {
                    reset()
                    EscapeAction.RESTORE_OVERLAY
                } else {
                    EscapeAction.STAY_ALLOWED
                }
            }

            EscapeState.IN_ALLOWED_APP -> {
                if (isAllowed) {
                    currentAllowedPackage = pkg
                    EscapeAction.STAY_ALLOWED
                } else {
                    reset()
                    EscapeAction.RESTORE_OVERLAY
                }
            }

            EscapeState.LOCKED -> EscapeAction.NONE
        }
    }

    fun onTick(nowMs: Long): EscapeAction {
        if (state == EscapeState.LOCKED) return EscapeAction.NONE
        if (state == EscapeState.LAUNCHING && (nowMs - launchStartedAtMs) >= launchGraceMs) {
            reset()
            return EscapeAction.RESTORE_OVERLAY
        }
        return EscapeAction.STAY_ALLOWED
    }

    fun onScreenOff(dialerPackages: Set<String>): EscapeAction {
        if (state == EscapeState.LOCKED) return EscapeAction.NONE
        if (state == EscapeState.IN_ALLOWED_APP &&
            SessionUtilityPolicy.isDialerOrCallPackage(currentAllowedPackage, dialerPackages)
        ) {
            return EscapeAction.STAY_ALLOWED
        }
        reset()
        return EscapeAction.RESTORE_OVERLAY
    }

    fun reset() {
        state = EscapeState.LOCKED
        allowedPackages = emptySet()
        launchStartedAtMs = 0L
        currentAllowedPackage = null
    }
}
