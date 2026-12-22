package com.mozakra.app.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * Adds a restrained, additive light spot that follows a finger across a glass surface.
 *
 * Pointer observation runs in the Initial pass and never consumes events, so controls
 * inside the surface continue to receive their normal clicks, drags, and scroll gestures.
 * This is a Mozakra implementation inspired by the interaction language of Exhale;
 * it does not copy Exhale source code.
 */
@Composable
fun Modifier.touchGlow(shape: Shape): Modifier {
    val glowProgress = remember { Animatable(0f) }
    val touchPosition = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    val drawing = Modifier.drawWithContent {
        drawContent()
        val intensity = glowProgress.value
        if (intensity > 0.001f) {
            drawRect(
                color = Color.White.copy(alpha = 0.025f * intensity),
                blendMode = BlendMode.Plus
            )
            val radius = (size.minDimension * 1.35f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.17f * intensity),
                    0.48f to Color.White.copy(alpha = 0.075f * intensity),
                    1f to Color.Transparent,
                    center = Offset(
                        touchPosition.value.x.coerceIn(0f, size.width),
                        touchPosition.value.y.coerceIn(0f, size.height)
                    ),
                    radius = radius
                ),
                blendMode = BlendMode.Plus
            )
        }
    }

    val tracking = Modifier.pointerInput(glowProgress, touchPosition) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            touchPosition.snapTo(down.position)
            val brighten = launch {
                glowProgress.animateTo(
                    1f,
                    spring(dampingRatio = 0.72f, stiffness = 420f)
                )
            }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    touchPosition.snapTo(change.position)
                }
            } finally {
                brighten.cancel()
                glowProgress.animateTo(
                    0f,
                    spring(dampingRatio = 0.82f, stiffness = 260f)
                )
            }
        }
    }

    return clip(shape).then(drawing).then(tracking)
}
