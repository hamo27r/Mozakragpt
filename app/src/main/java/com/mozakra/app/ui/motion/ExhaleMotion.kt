package com.mozakra.app.ui.motion

// Adapted from Exhale (https://github.com/ozyern/exhale), GPL-3.0.
// Copyright (C) 2026 Convx contributors and Exhale contributors.
// Modified for Mozakra on 2026-12-23.

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * The springs the app's glass moves on. Every one takes over the velocity of whatever it interrupts, so a
 * finger can catch a surface half way and let go of it again.
 */
object ExhaleMotion {
    /** A lens under a finger: a dock droplet, a pressed pill. Swells past its size and rings once. */
    const val FluidStiffness = 300f
    const val FluidDamping = 0.6f

    /** Glass arriving: a menu spreading, a sheet docking. */
    const val SettleStiffness = 600f
    const val SettleDamping = 0.86f

    /** Glass leaving, or a fade that rides along with something moving. Never passes its target. */
    const val CrispStiffness = 900f

    fun <T> fluid(visibilityThreshold: T? = null): SpringSpec<T> = spring(FluidDamping, FluidStiffness, visibilityThreshold)
    fun <T> settle(visibilityThreshold: T? = null): SpringSpec<T> = spring(SettleDamping, SettleStiffness, visibilityThreshold)
    fun <T> crisp(visibilityThreshold: T? = null): SpringSpec<T> = spring(1f, CrispStiffness, visibilityThreshold)
}

/** Respect the system animator scale and the app's reduce-motion preference. */
fun <T> motionOrSnap(reduceMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (reduceMotion) androidx.compose.animation.core.snap() else spec
