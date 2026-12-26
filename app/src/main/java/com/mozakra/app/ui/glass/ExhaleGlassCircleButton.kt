/*
 * Adapted from Exhale GlassCircleButton.kt (GPL-3.0).
 * Original: https://github.com/ozyern/exhale
 * Copyright (C) 2026 Exhale contributors.
 * Simplified for Mozakra's GlassPlates host and Compose APIs.
 */
package com.mozakra.app.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mozakra.app.ui.glass.material.GlassRole

/**
 * Exhale-style floating round glass action control, rendered through Mozakra's
 * registered glass plate when a backdrop host is present; otherwise translucent fallback.
 */
@Composable
fun ExhaleGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = CircleShape,
    fallbackColor: Color = Color.White.copy(alpha = 0.12f),
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 520f),
        label = "exhale-glass-button-press"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .shadow(8.dp, shape, clip = false)
            .clip(shape)
            .background(fallbackColor)
            .glassPlate(shape = shape, role = GlassRole.Pill)
            .specularRim(shape, strength = 0.42f, width = 0.7.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    ) {
        content()
    }
}
