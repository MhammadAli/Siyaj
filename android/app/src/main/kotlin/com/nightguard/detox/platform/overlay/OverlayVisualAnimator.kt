package com.nightguard.detox.platform.overlay

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.nightguard.detox.R

/**
 * Hardware-composited overlay animations (GPU transform/alpha only, zero bitmaps):
 * - Penalty mode: Siyaj Gate Slam (~620ms one-shot) with optional warning shake on Strike 4.
 * - Detox & Cool-Down modes: Slow breathing glow synced to the 14s inhale/hold/exhale cycle,
 *   automatically skipped when the screen is off.
 */
class OverlayVisualAnimator {

    private var fenceContainer: View? = null
    private var fenceEmblem: View? = null
    private var breathHalo: View? = null
    private var gateSlamContainer: View? = null
    private var gateLeft: View? = null
    private var gateRight: View? = null
    private var gateLock: View? = null
    private var gateImpactRing: View? = null

    private var activeAnimatorSet: AnimatorSet? = null
    private var lastBreathPhase: OverlayGroundingCoach.BreathPhase? = null
    private var density: Float = 1f

    fun bindView(rootView: View) {
        density = rootView.resources.displayMetrics.density.coerceAtLeast(1f)
        fenceContainer = rootView.findViewById(R.id.overlay_fence_container)
        fenceEmblem = rootView.findViewById(R.id.overlay_fence_emblem)
        breathHalo = rootView.findViewById(R.id.overlay_breath_halo)
        gateSlamContainer = rootView.findViewById(R.id.overlay_gate_slam_container)
        gateLeft = rootView.findViewById(R.id.overlay_gate_left)
        gateRight = rootView.findViewById(R.id.overlay_gate_right)
        gateLock = rootView.findViewById(R.id.overlay_gate_lock)
        gateImpactRing = rootView.findViewById(R.id.overlay_gate_impact_ring)
    }

    fun showPenaltyGateSlam(isStrikeWarning: Boolean) {
        stop()

        fenceContainer?.visibility = View.GONE
        val container = gateSlamContainer ?: return
        val left = gateLeft ?: return
        val right = gateRight ?: return
        val lock = gateLock ?: return
        val ring = gateImpactRing ?: return

        container.visibility = View.VISIBLE
        container.translationX = 0f

        val slidePx = 56f * density
        val shakePx = 6f * density

        left.translationX = -slidePx
        left.scaleX = 0.86f
        left.alpha = 0.4f

        right.translationX = slidePx
        right.scaleX = 0.86f
        right.alpha = 0.4f

        lock.scaleX = 0.2f
        lock.scaleY = 0.2f
        lock.alpha = 0f

        ring.scaleX = 0.65f
        ring.scaleY = 0.65f
        ring.alpha = 0f

        val slamInterp = DecelerateInterpolator(1.6f)
        val slamSet = AnimatorSet().apply {
            duration = 320L
            interpolator = slamInterp
            playTogether(
                ObjectAnimator.ofFloat(left, View.TRANSLATION_X, -slidePx, 0f),
                ObjectAnimator.ofFloat(left, View.SCALE_X, 0.86f, 1f),
                ObjectAnimator.ofFloat(left, View.ALPHA, 0.4f, 1f),
                ObjectAnimator.ofFloat(right, View.TRANSLATION_X, slidePx, 0f),
                ObjectAnimator.ofFloat(right, View.SCALE_X, 0.86f, 1f),
                ObjectAnimator.ofFloat(right, View.ALPHA, 0.4f, 1f)
            )
        }

        val lockPop = AnimatorSet().apply {
            startDelay = 260L
            duration = 340L
            interpolator = OvershootInterpolator(2.2f)
            playTogether(
                ObjectAnimator.ofFloat(lock, View.SCALE_X, 0.2f, 1f),
                ObjectAnimator.ofFloat(lock, View.SCALE_Y, 0.2f, 1f),
                ObjectAnimator.ofFloat(lock, View.ALPHA, 0f, 1f)
            )
        }

        val ringPulse = AnimatorSet().apply {
            startDelay = 260L
            duration = 340L
            interpolator = DecelerateInterpolator()
            playTogether(
                ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.65f, 1.38f),
                ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.65f, 1.38f),
                ObjectAnimator.ofFloat(ring, View.ALPHA, 0.75f, 0f)
            )
        }

        val all = mutableListOf<android.animation.Animator>(slamSet, lockPop, ringPulse)
        if (isStrikeWarning) {
            val shake = ObjectAnimator.ofFloat(
                container,
                View.TRANSLATION_X,
                0f,
                -shakePx,
                shakePx,
                -shakePx * 0.6f,
                shakePx * 0.6f,
                0f
            ).apply {
                startDelay = 260L
                duration = 280L
            }
            all.add(shake)
        }

        activeAnimatorSet = AnimatorSet().apply {
            playTogether(all)
            start()
        }
    }

    fun showBreathingFence() {
        stop()

        gateSlamContainer?.visibility = View.GONE
        fenceContainer?.visibility = View.VISIBLE

        fenceEmblem?.apply {
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        breathHalo?.apply {
            scaleX = 1f
            scaleY = 1f
            alpha = 0.26f
        }
        lastBreathPhase = null
    }

    fun onBreathingTick(
        phase: OverlayGroundingCoach.BreathPhase,
        isScreenInteractive: Boolean
    ) {
        if (!isScreenInteractive) {
            breathHalo?.animate()?.cancel()
            fenceEmblem?.animate()?.cancel()
            lastBreathPhase = null
            return
        }
        if (phase == lastBreathPhase) return
        lastBreathPhase = phase

        val interp = AccelerateDecelerateInterpolator()
        when (phase) {
            OverlayGroundingCoach.BreathPhase.INHALE -> {
                breathHalo?.animate()
                    ?.scaleX(1.26f)
                    ?.scaleY(1.26f)
                    ?.alpha(0.68f)
                    ?.setDuration(3_700L)
                    ?.setInterpolator(interp)
                    ?.start()
                fenceEmblem?.animate()
                    ?.scaleX(1.06f)
                    ?.scaleY(1.06f)
                    ?.setDuration(3_700L)
                    ?.setInterpolator(interp)
                    ?.start()
            }

            OverlayGroundingCoach.BreathPhase.HOLD -> {
                // Hold gently at current expanded scale without starting extra animations.
            }

            OverlayGroundingCoach.BreathPhase.EXHALE -> {
                breathHalo?.animate()
                    ?.scaleX(1.0f)
                    ?.scaleY(1.0f)
                    ?.alpha(0.25f)
                    ?.setDuration(5_600L)
                    ?.setInterpolator(interp)
                    ?.start()
                fenceEmblem?.animate()
                    ?.scaleX(1.0f)
                    ?.scaleY(1.0f)
                    ?.setDuration(5_600L)
                    ?.setInterpolator(interp)
                    ?.start()
            }
        }
    }

    fun stop() {
        activeAnimatorSet?.cancel()
        activeAnimatorSet = null
        breathHalo?.animate()?.cancel()
        fenceEmblem?.animate()?.cancel()
        gateLeft?.animate()?.cancel()
        gateRight?.animate()?.cancel()
        gateLock?.animate()?.cancel()
        gateImpactRing?.animate()?.cancel()
        gateSlamContainer?.animate()?.cancel()
        lastBreathPhase = null
    }
}
