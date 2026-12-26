/*
 * Adapted from Exhale GlassPlates.kt (GPL-3.0).
 * Original: https://github.com/ozyern/exhale
 * Copyright (C) 2026 Exhale contributors.
 * Adapted for Mozakra's LiquidGlassSurface and LayerBackdrop APIs.
 */
package com.mozakra.app.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.localBoundingBoxOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.mozakra.app.ui.glass.backdrop.backdrops.LayerBackdrop

/**
 * Registry for glass controls that must be drawn above a clean, non-glass page capture.
 * Controls keep their normal layout and touch targets; only their drawing is replayed by the host.
 */
@Stable
class GlassPlates {
    internal val plates = mutableStateListOf<Plate>()
    internal var origin: LayoutCoordinates? = null

    @Stable
    internal class Plate(val content: androidx.compose.ui.graphics.layer.GraphicsLayer) {
        var rect by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
        var shape: Shape by mutableStateOf(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        var role: GlassRole by mutableStateOf(GlassRole.Pill)
        var alpha: () -> Float by mutableStateOf({ 1f })
        var lit: () -> Float by mutableStateOf({ 0f })
    }
}

val LocalGlassPlates = staticCompositionLocalOf<GlassPlates?> { null }
val LocalGlassPlateFade = staticCompositionLocalOf<() -> Float> { { 1f } }

/** Combines a parent transition fade with a child fade without forcing draw-time recomposition. */
@Composable
fun withGlassPlateFade(fade: () -> Float): () -> Float {
    val parent = LocalGlassPlateFade.current
    val latest by rememberUpdatedState(fade)
    return remember(parent) { { parent() * latest() } }
}

/**
 * Registers this control with [GlassPlatesHost]. Without a registry, it remains an ordinary
 * in-place control and is not hidden.
 */
fun Modifier.glassPlate(
    shape: Shape,
    role: GlassRole = GlassRole.Pill,
    lit: () -> Float = { 0f },
): Modifier = composed {
    val plates = LocalGlassPlates.current
    if (plates == null) return@composed this

    val content = rememberGraphicsLayer()
    val fade = LocalGlassPlateFade.current
    val plate = remember(content) { GlassPlates.Plate(content) }
    SideEffect {
        plate.shape = shape
        plate.role = role
        plate.alpha = fade
        plate.lit = lit
    }
    DisposableEffect(plates, plate) {
        plates.plates.add(plate)
        onDispose { plates.plates.remove(plate) }
    }
    this
        .onGloballyPositioned { coordinates ->
            val origin = plates.origin?.takeIf { it.isAttached } ?: return@onGloballyPositioned
            if (coordinates.isAttached) {
                plate.rect = origin.localBoundingBoxOf(coordinates, clipBounds = false)
            }
        }
        .drawWithContent {
            // Keep the page recording free of glass and replay this control above it.
            content.record { this@drawWithContent.drawContent() }
        }
}

/**
 * Place this after the page content in the same full-screen Box. The supplied backdrop must be
 * the page capture that excludes registered glass controls.
 */
@Composable
fun GlassPlatesHost(
    plates: GlassPlates,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdrop) {
      Box(modifier.fillMaxSize().onPlaced { plates.origin = it }) {
        for (plate in plates.plates) {
            key(plate) {
                val rect = plate.rect
                if (!rect.isEmpty) {
                    val x = with(density) { rect.left.toDp() }
                    val y = with(density) { rect.top.toDp() }
                    val width = with(density) { rect.width.toDp() }
                    val height = with(density) { rect.height.toDp() }
                    Box(Modifier.offset(x, y).size(width, height).graphicsLayer { alpha = plate.alpha().coerceIn(0f, 1f) }) {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxSize(),
                            shape = plate.shape,
                            contentPadding = 0.dp,
                            materialRole = plate.role,
                        ) {
                            Box(
                                Modifier.fillMaxSize().drawWithContent {
                                    drawLayer(plate.content)
                                    val light = plate.lit().coerceIn(0f, 0.5f)
                                    if (light > 0f) drawRect(Color.White.copy(alpha = light))
                                }
                            )
                        }
                    }
                }
            }
        }
      }
    }
}

/** Wrap page content and draw registered glass plates above it. */
@Composable
fun GlassPlatesLayout(
    plates: GlassPlates,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalGlassPlates provides plates) {
            content()
        }
        GlassPlatesHost(plates = plates, backdrop = backdrop)
    }
}
