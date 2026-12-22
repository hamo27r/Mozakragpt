package com.mozakra.app.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import com.mozakra.app.ui.glass.backdrop.backdrops.LayerBackdrop
import com.mozakra.app.ui.glass.backdrop.drawBackdrop
import com.mozakra.app.ui.glass.backdrop.effects.lens
import com.mozakra.app.ui.glass.backdrop.highlight.Highlight
import com.mozakra.app.ui.glass.backdrop.shadow.Shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalGlassIntensity = compositionLocalOf { 1f }
val LocalLiquidGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Mozakra's shared glass surface foundation.
 *
 * Uses the vendored Kyant0 Backdrop v2 rendering pipeline for captured pixels,
 * GPU blur and AGSL lens refraction, then layers Mozakra's animated tint and rims.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val intensity = LocalGlassIntensity.current.coerceIn(0.5f, 1.5f)
    val transition = rememberInfiniteTransition(label = "mozakra-glass")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glass-reflection-phase"
    )

    val backdrop = LocalLiquidGlassBackdrop.current
    val hazeState = LocalHazeState.current
    val hazeLayer = hazeState?.let { state ->
        Modifier.hazeEffect(
            state = state,
            style = HazeStyle(
                backgroundColor = Color(0xFF101B30),
                tint = HazeTint(Color(0x66101B30)),
                blurRadius = 26.dp,
                noiseFactor = 0.04f
            )
        )
    } ?: Modifier
    val capturedGlass = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // Let the user's glass-intensity setting affect the optical response,
                // not only the decorative tint layered above the captured pixels.
                lens(
                    refractionHeight = (24f * intensity).dp.toPx(),
                    refractionAmount = (18f * intensity).dp.toPx(),
                    depthEffect = true,
                    // Subtle RGB dispersion at the curved rim reinforces the
                    // optical edge without tinting the readable center.
                    chromaticAberration = true,
                    chromaticAberrationAmount = (0.16f * intensity).coerceIn(0.08f, 0.24f)
                )
            },
            highlight = {
                Highlight(
                    width = (1f * intensity).dp,
                    blurRadius = (1f * intensity).dp,
                    alpha = (0.42f * intensity).coerceIn(0f, 0.8f)
                )
            },
            shadow = { Shadow.Default },
            onDrawSurface = { drawRect(Color(0x66101B30)) }
        )
    } else {
        Modifier.background(Color(0xFF101B30))
    }

    Box(
        modifier = modifier
            .shadow(26.dp, shape, clip = false, ambientColor = Color(0x664B8BCB), spotColor = Color(0x885B9ED8))
            .clip(shape)
            .then(hazeLayer)
            .then(capturedGlass)
    ) {
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFBDEBFF).copy(alpha = (.09f + .025f * phase) * intensity),
                        Color(0xFF638DBB).copy(alpha = .07f * intensity),
                        Color(0xFF1B2C47).copy(alpha = .22f * intensity),
                        Color(0xFF101B30).copy(alpha = .28f * intensity)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 1200f)
                )
            )
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = (.035f + .045f * phase) * intensity),
                        Color(0xFF77DDF5).copy(alpha = .055f * intensity),
                        Color.Transparent
                    ),
                    start = Offset(phase * 700f - 250f, 0f),
                    end = Offset(phase * 700f + 450f, 1100f)
                )
            )
        )
        // Soft localized light blooms create the curved, illuminated glass edge.
        // They remain subtle so text contrast is preserved across dark backgrounds.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBFEAFF).copy(alpha = .16f * intensity),
                            Color(0xFF8CCBFF).copy(alpha = .055f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(0f, 0f),
                        radius = 520f
                    )
                )
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF77DDF5).copy(alpha = .10f * intensity),
                            Color(0xFF7C9EFF).copy(alpha = .035f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(900f, 1200f),
                        radius = 460f
                    )
                )
        )
        Box(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(1.2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(.78f),
                            Color(0xFFB7E9FF).copy(.55f),
                            Color.White.copy(.10f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFF8DDCF4).copy(.25f), Color.White.copy(.20f), Color.Transparent)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy((.43f + .12f * phase) * intensity),
                            Color(0xFF9BDDF7).copy(.28f * intensity),
                            Color.White.copy(.08f),
                            Color(0xFF8DCBFF).copy(.18f * intensity)
                        )
                    ),
                    shape = shape
                )
                .padding(18.dp),
            content = content
        )
    }
}
