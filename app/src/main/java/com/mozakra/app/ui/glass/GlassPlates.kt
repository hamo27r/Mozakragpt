/*
 * Adapted from Exhale GlassPlates.kt (GPL-3.0).
 * Original: https://github.com/ozyern/exhale
 * Copyright (C) 2026 Exhale contributors.
 * Adapted for Mozakra's LiquidGlassSurface and LayerBackdrop APIs.
 */
package com.mozakra.app.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.mozakra.app.ui.glass.backdrop.backdrops.LayerBackdrop
import com.mozakra.app.ui.glass.liquidDroplet
import com.mozakra.app.ui.glass.DropletGeometry
import com.mozakra.app.ui.glass.DropletOptics
import com.mozakra.app.ui.glass.touchGlow
import com.mozakra.app.ui.glass.material.GlassRole
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt

/**
 * Registers glass controls so their pixels are excluded from the page capture and replayed
 * above it. Layout and touch targets remain at their original positions.
 */
@Stable
class GlassPlates {
    internal val plates = mutableStateListOf<Plate>()
    internal var origin: LayoutCoordinates? = null

    @Stable
    internal class Plate(val content: GraphicsLayer) {
        var rect by mutableStateOf(Rect.Zero)
        var shape: Shape by mutableStateOf(androidx.compose.ui.graphics.RectangleShape)
        var role by mutableStateOf(GlassRole.Pill)
        var alpha: () -> Float by mutableStateOf({ 1f })
        var lit: () -> Float by mutableStateOf({ 0f })
    }
}

val LocalGlassPlates = staticCompositionLocalOf<GlassPlates?> { null }
val LocalGlassPlateFade = staticCompositionLocalOf<() -> Float> { { 1f } }

/** Combines an ancestor transition fade with a child fade for the separately drawn plate. */
@Composable
fun withGlassPlateFade(fade: () -> Float): () -> Float {
    val parent = LocalGlassPlateFade.current
    val latest by rememberUpdatedState(fade)
    return remember(parent) { { parent() * latest() } }
}

/**
 * Marks a control for drawing above the page capture. With no GlassPlates provider this modifier
 * is a no-op, so ordinary screens keep their existing rendering.
 */
fun Modifier.glassPlate(
    shape: Shape,
    role: GlassRole = GlassRole.Pill,
    lit: () -> Float = { 0f },
): Modifier = composed {
    val plates = LocalGlassPlates.current ?: return@composed this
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
            // Deliberately do not draw here: the host replays this layer above the glass.
            content.record { this@drawWithContent.drawContent() }
        }
}

/** Draws the glass surface and then the registered control content at its original bounds. */
@Composable
fun GlassPlatesHost(
    plates: GlassPlates,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdrop) {
        Box(modifier.fillMaxSize().onPlaced { plates.origin = it }) {
            for (plate in plates.plates) {
                key(plate) {
                    Box(
                        Modifier
                            .layout { measurable, constraints ->
                                val rect = plate.rect
                                val width = rect.width.roundToInt().coerceAtLeast(0)
                                val height = rect.height.roundToInt().coerceAtLeast(0)
                                val placeable = measurable.measure(Constraints.fixed(width, height))
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.place(rect.left.roundToInt(), rect.top.roundToInt())
                                }
                            }
                            .graphicsLayer {
                                alpha = plate.alpha().coerceIn(0f, 1f)
                                if (plate.rect.isEmpty) alpha = 0f
                            }
                    ) {
                        val optics = remember(plate.role) {
                            val lens = plate.role == GlassRole.Lens
                            DropletOptics(
                                blurDp = if (lens) 4f else 8f,
                                saturation = 1.8f,
                                lensHeightDp = if (lens) 8f else 12f,
                                lensAmountDp = if (lens) 12f else 16f,
                                dispersion = 0.25f,
                                rimAlpha = if (lens) 0.82f else 0.68f,
                                rimWidthDp = 0.8f,
                                innerShade = 0.04f,
                                sealed = false,
                                depth = true,
                                legibility = 0.05f,
                                shade = 0.04f,
                                shadowAlpha = 0f,
                                gain = 1.04f,
                                dark = true,
                            )
                        }
                        Box(
                            Modifier.fillMaxSize()
                                .liquidDroplet(backdrop, optics) { size ->
                                    // Backdrop effects may be evaluated before Compose has supplied
                                    // a real draw size. Never read dimensions from Size.Unspecified:
                                    // it throws and crashes the main thread on affected devices.
                                    if (size == Size.Unspecified || size.width <= 0f || size.height <= 0f) {
                                        null
                                    } else {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        DropletGeometry(
                                            panelCenter = center,
                                            panelSize = size,
                                            cornerRadius = size.minDimension / 2f,
                                            dropCenter = center,
                                            dropRadius = 0f,
                                            neck = 1f,
                                        )
                                    }
                                }
                                .clip(plate.shape)
                                .touchGlow(plate.shape)
                                .drawWithContent {
                                    drawContent()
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

/** Wraps page content and places registered glass plates above it. */
@Composable
fun GlassPlatesLayout(
    plates: GlassPlates,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        CompositionLocalProvider(LocalGlassPlates provides plates) {
            content()
        }
        GlassPlatesHost(plates = plates, backdrop = backdrop, modifier = Modifier.fillMaxSize())
    }
}
