/*
 * Exhale IosSettingsGroup-inspired grouped glass settings rows, adapted for Mozakra.
 * Exhale source is GPL-3.0; this adapter uses the host's shared LiquidGlassSurface renderer.
 */
package com.mozakra.app.ui.glass

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ExhaleGlassSettingsItem(
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val leading: (@Composable () -> Unit)? = null,
    val trailing: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
    val enabled: Boolean = true,
)

/** Inset-grouped section with a single glass card and text-column inset separators. */
@Composable
fun ExhaleGlassSettingsGroup(
    title: String? = null,
    items: List<ExhaleGlassSettingsItem>,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().animateContentSize(tween(220))) {
        title?.let {
            Text(
                text = it,
                color = Color(0xFF9BAAC1),
                fontSize = androidx.compose.ui.unit.TextUnit.Unspecified,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp)
            )
        }
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            contentPadding = 0.dp,
            materialRole = com.mozakra.app.ui.glass.material.GlassRole.Pill,
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(
                            Modifier.padding(start = if (item.leading != null) 58.dp else 16.dp)
                                .fillMaxWidth().height(0.7.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = item.enabled && item.onClick != null) { item.onClick?.invoke() }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item.leading?.let {
                            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { it() }
                            Spacer(Modifier.width(14.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            item.title()
                            item.description?.invoke()
                        }
                        item.trailing?.let {
                            Spacer(Modifier.width(12.dp))
                            it()
                        }
                    }
                }
            }
        }
    }
}
