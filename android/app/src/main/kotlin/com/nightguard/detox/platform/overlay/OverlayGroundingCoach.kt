package com.nightguard.detox.platform.overlay

/**
 * Pure Kotlin/JVM helper supplying a 14-second breathing cue and rotating
 * grounding prompts during Detox sessions and Repeat-Block cool-downs.
 */
object OverlayGroundingCoach {

    const val BREATH_CYCLE_SECONDS = 14
    const val PROMPT_ROTATION_SECONDS = 20

    val PROMPTS: List<String> = listOf(
        "Put the phone face-down and take three slow breaths.",
        "Urges peak and fade within minutes. Let this wave pass.",
        "Stand up, stretch, or grab a glass of water.",
        "Every pause rewires your focus and builds self-control.",
        "Step away from the screen for a moment and reset.",
        "Phone, Contacts, and Clock stay available below if needed."
    )

    data class GroundingFrame(
        val breathingCue: String,
        val prompt: String,
        val isInhale: Boolean
    )

    fun frameForElapsedSeconds(elapsedSeconds: Long): GroundingFrame {
        val safeSeconds = elapsedSeconds.coerceAtLeast(0L)
        val cycleSec = (safeSeconds % BREATH_CYCLE_SECONDS).toInt()
        val (cue, isInhale) = when (cycleSec) {
            in 0..3 -> "Breathe in • ${4 - cycleSec}s" to true
            in 4..7 -> "Hold gently • ${8 - cycleSec}s" to false
            else -> "Breathe out • ${14 - cycleSec}s" to false
        }
        val promptIndex = ((safeSeconds / PROMPT_ROTATION_SECONDS) % PROMPTS.size).toInt()
        return GroundingFrame(
            breathingCue = cue,
            prompt = PROMPTS[promptIndex],
            isInhale = isInhale
        )
    }
}
