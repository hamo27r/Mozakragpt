/*
 * Exhale-style glass page sheet adapter for Mozakragpt.
 * Adapted pattern from Exhale (GPL-3.0), rendered with host LiquidGlassSurface.
 */
package com.mozakra.app.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun ExhaleGlassPageSheet(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    content: @Composable () -> Unit,
    actions: (@Composable () -> Unit)? = null,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f),
        label = "exhale-page-sheet-enter"
    )
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
                    .graphicsLayer {
                        translationY = (1f - progress) * 90.dp.toPx()
                        alpha = progress
                    },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
                contentPadding = 22.dp,
                materialRole = com.mozakra.app.ui.glass.material.GlassRole.Sheet,
                behindColor = androidx.compose.ui.graphics.Color(0xFF182338)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.fillMaxWidth()) { title() }
                    Box(Modifier.fillMaxWidth()) { content() }
                    actions?.let { Box(Modifier.fillMaxWidth()) { it() } }
                }
            }
        }
    }
}
