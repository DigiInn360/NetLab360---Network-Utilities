package com.digiinn360.netlab.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/**
 * Centralized M3 motion tokens (see m3.material.io/styles/motion/easing-and-duration).
 * Screens should build [tween] specs from these instead of hardcoding durations/easings,
 * so entrance/exit/state-change animation feel stays consistent app-wide.
 */
object AppMotion {
    // ── Easing curves ──────────────────────────────────────────────────────────
    // NetLab 360 "lock on" motion (DESIGN.md): strong ease-out for anything entering or
    // changing state, so movement starts immediately and settles precisely. No bounce.
    val EaseOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut: Easing = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = EaseOut
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    // ── Duration tokens (ms) ────────────────────────────────────────────────────
    const val DurationShort = 100
    const val DurationExit = 180
    const val DurationMedium = 260
    const val DurationLong = 420

    /** Entrance / expanding transitions — content appearing, growing, moving in. */
    fun <T> enter(durationMillis: Int = DurationMedium): FiniteAnimationSpec<T> = tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    /** Exit / collapsing transitions — content disappearing, shrinking, moving out. */
    fun <T> exit(durationMillis: Int = DurationExit): FiniteAnimationSpec<T> = tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    /** Non-spatial changes — color/alpha crossfades with no shape or position change. */
    fun <T> effect(durationMillis: Int = DurationMedium): FiniteAnimationSpec<T> = tween(durationMillis = durationMillis, easing = Standard)
}
