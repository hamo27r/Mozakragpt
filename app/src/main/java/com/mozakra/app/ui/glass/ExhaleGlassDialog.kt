/*
 * Exhale-inspired glass modal adapted for Mozakragpt.
 * Original Exhale components are GPL-3.0; this host adapter uses Mozakra's existing glass renderer.
 */
package com.mozakra.app.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mozakra.app.ui.glass.material.GlassRole

/**
 * A centered Exhale-style modal: glass card, soft spring entrance, clear title/body/action hierarchy.
 * API intentionally mirrors Material3 AlertDialog slots to make existing app dialogs easy to migrate.
 */
@Composable
fun ExhaleGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "exhale-dialog-enter"
    )
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp, max = 440.dp)
                .graphicsLayer {
                    scaleX = progress
                    scaleY = progress
                    alpha = ((progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
                },
            shape = RoundedCornerShape(30.dp),
            contentPadding = 20.dp,
            materialRole = GlassRole.Menu,
            behindColor = androidx.compose.ui.graphics.Color(0xFF182338)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (title != null) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) { title() }
                }
                if (text != null) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) { text() }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (dismissButton != null) dismissButton()
                    confirmButton()
                }
            }
        }
    }
}
