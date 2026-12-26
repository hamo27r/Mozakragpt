@file:android.annotation.SuppressLint("NewApi")
/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 */
package com.mozakra.app.ui.glass.backdrop.effects

import androidx.annotation.FloatRange
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.ui.util.fastCoerceAtMost
import com.mozakra.app.ui.glass.backdrop.BackdropEffectScope
import com.mozakra.app.ui.glass.backdrop.internal.RoundedRectRefractionShaderString
import com.mozakra.app.ui.glass.backdrop.internal.RoundedRectRefractionWithDispersionShaderString
import com.mozakra.app.ui.glass.backdrop.internal.RuntimeShaderEffect
import com.mozakra.app.ui.glass.backdrop.isRuntimeShaderSupported

fun BackdropEffectScope.lens(
    @FloatRange(from = 0.0) refractionHeight: Float,
    @FloatRange(from = 0.0) refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false,
    fastCircleMap: Boolean = false,
    @FloatRange(from = 0.0, to = 1.0) chromaticAberrationAmount: Float =
        if (chromaticAberration) 1f else 0f,
) {
    if (!isRuntimeShaderSupported()) return
    if (refractionHeight <= 0f || refractionAmount <= 0f) return

    // Effects can be refreshed before the draw node has a measured size. Compose's
    // Size.Unspecified throws when width/minDimension is read, so skip this frame.
    if (size == Size.Unspecified || size.width <= 0f || size.height <= 0f) return

    if (padding > 0f) {
        padding = (padding - refractionHeight).fastCoerceAtLeast(0f)
    }

    try {
        val cornerRadii = cornerRadii
        val effect =
            if (cornerRadii != null) {
                val dispersion = chromaticAberrationAmount.coerceIn(0f, 1f)
                val shader =
                    if (dispersion <= 0f) {
                        obtainRuntimeShader(
                            "Refraction",
                            RoundedRectRefractionShaderString
                        )
                    } else {
                        obtainRuntimeShader(
                            "RefractionWithDispersion",
                            RoundedRectRefractionWithDispersionShaderString
                        )
                    }
                shader.apply {
                    val w = size.width
                    val h = size.height
                    setFloatUniform("halfSize", w * 0.5f, h * 0.5f)
                    setFloatUniform("minHalf", minOf(w, h) * 0.5f)
                    setFloatUniform("offset", -padding, -padding)
                    setFloatUniform("cornerRadii", cornerRadii)
                    setFloatUniform("refractionHeight", refractionHeight)
                    setFloatUniform("refractionAmount", -refractionAmount)
                    setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
                    setIntUniform("circleMapMode", if (fastCircleMap) 1 else 0)
                    if (dispersion > 0f) {
                        setFloatUniform("chromaticAberration", dispersion)
                    }
                }
                RuntimeShaderEffect(shader, "content")
            } else {
                throwUnsupportedSDFException()
            }
        effect(effect)
    } catch (failure: RuntimeException) {
        // Unsupported/broken AGSL implementations must degrade to an ordinary glass surface.
        android.util.Log.w("MozakraGlass", "Refraction shader unavailable; skipping lens effect.", failure)
    }
}

// Vendored change: support for io.github.kyant0:shapes' RoundedRectangularShape was
// dropped so the vendored sources have no external dependency; this app only passes
// CornerBasedShape here.
private val BackdropEffectScope.cornerRadii: FloatArray?
    get() {
        val size = size
        if (size == Size.Unspecified || size.width <= 0f || size.height <= 0f) return null
        val maxRadius = size.minDimension / 2f
        return when (val shape = shape) {
            is AbsoluteRoundedCornerShape -> {
                val topLeft = shape.topStart.toPx(size, this)
                val topRight = shape.topEnd.toPx(size, this)
                val bottomRight = shape.bottomEnd.toPx(size, this)
                val bottomLeft = shape.bottomStart.toPx(size, this)
                floatArrayOf(
                    topLeft.fastCoerceAtMost(maxRadius),
                    topRight.fastCoerceAtMost(maxRadius),
                    bottomRight.fastCoerceAtMost(maxRadius),
                    bottomLeft.fastCoerceAtMost(maxRadius)
                )
            }

            is CornerBasedShape -> {
                val isLtr = layoutDirection == LayoutDirection.Ltr
                val topLeft =
                    if (isLtr) shape.topStart.toPx(size, this)
                    else shape.topEnd.toPx(size, this)
                val topRight =
                    if (isLtr) shape.topEnd.toPx(size, this)
                    else shape.topStart.toPx(size, this)
                val bottomRight =
                    if (isLtr) shape.bottomEnd.toPx(size, this)
                    else shape.bottomStart.toPx(size, this)
                val bottomLeft =
                    if (isLtr) shape.bottomStart.toPx(size, this)
                    else shape.bottomEnd.toPx(size, this)
                floatArrayOf(
                    topLeft.fastCoerceAtMost(maxRadius),
                    topRight.fastCoerceAtMost(maxRadius),
                    bottomRight.fastCoerceAtMost(maxRadius),
                    bottomLeft.fastCoerceAtMost(maxRadius)
                )
            }

            else -> null
        }
    }

private fun throwUnsupportedSDFException(): Nothing {
    throw UnsupportedOperationException(
        "Only RoundedRectangularShape or CornerBasedShape is supported in lens effects."
    )
}
