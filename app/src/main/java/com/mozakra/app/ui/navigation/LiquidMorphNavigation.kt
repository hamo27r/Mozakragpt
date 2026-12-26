package com.mozakra.app.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class LiquidNavEntry(
    val key: String,
    val icon: ImageVector,
    val title: String
)

/**
 * A glass-dock navigation row with a single spring-driven liquid indicator.
 * The indicator stretches while travelling, then settles into a soft capsule
 * around the selected destination. The dock itself remains the host glass surface.
 */
@Composable
fun LiquidMorphNavigation(
    route: String,
    entries: List<Triple<String, ImageVector, String>>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedTint: Color = Color(0xFFF5F8FF),
    idleTint: Color = Color(0xFFAAB7CC),
    labelTint: Color = Color(0xFFAAB7CC)
) {
    if (entries.isEmpty()) return

    val selectedIndex = entries.indexOfFirst { it.first == route }.coerceAtLeast(0)
    val layoutDirection = LocalLayoutDirection.current
    val visualIndex = if (layoutDirection == LayoutDirection.Rtl) {
        entries.lastIndex - selectedIndex
    } else {
        selectedIndex
    }
    val animatedIndex = remember { Animatable(visualIndex.toFloat()) }
    val stretch = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(visualIndex) {
        val distance = abs(visualIndex - animatedIndex.value)
        scope.launch {
            stretch.snapTo(1f)
            stretch.animateTo(
                targetValue = (1f + (distance * 0.16f).coerceAtMost(0.52f)),
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 650f)
            )
            stretch.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f)
            )
        }
        animatedIndex.animateTo(
            targetValue = visualIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(80.dp)) {
        val cellWidth = maxWidth / entries.size
        val indicatorWidth = 48.dp
        val indicatorHeight = 36.dp
        val indicatorX = cellWidth * animatedIndex.value +
            (cellWidth - indicatorWidth) / 2

        Canvas(
            modifier = Modifier
                .offset(x = indicatorX, y = 7.dp)
                .size(indicatorWidth, indicatorHeight)
                .graphicsLayer {
                    scaleX = stretch.value
                    scaleY = 1f - ((stretch.value - 1f).coerceAtLeast(0f) * 0.12f)
                }
        ) {
            drawLiquidPill()
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEachIndexed { index, entry ->
                val selected = entry.first == route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigate(entry.first) }
                        .padding(top = 7.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = entry.second,
                        contentDescription = entry.third,
                        tint = if (selected) selectedTint else idleTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = entry.third,
                        color = if (selected) selectedTint else labelTint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawLiquidPill() {
    val w = size.width
    val h = size.height
    val midY = h * 0.5f
    val radius = h * 0.5f

    // The side lobe and narrow neck create the liquid "pull" seen during travel.
    val body = Path().apply {
        moveTo(radius, 0f)
        cubicTo(w * 0.12f, 0f, w * 0.04f, h * 0.20f, w * 0.04f, midY)
        cubicTo(w * 0.04f, h * 0.80f, w * 0.12f, h, radius, h)
        lineTo(w - radius, h)
        cubicTo(w * 0.88f, h, w * 0.96f, h * 0.80f, w * 0.96f, midY)
        cubicTo(w * 0.96f, h * 0.20f, w * 0.88f, 0f, w - radius, 0f)
        close()
    }

    drawPath(
        path = body,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF33445F), Color(0xFF111827), Color(0xFF070B16))
        )
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)
        ),
        topLeft = Offset(w * 0.13f, 1.dp.toPx()),
        size = Size(w * 0.74f, h * 0.30f),
        cornerRadius = CornerRadius(radius)
    )
    drawRoundRect(
        color = Color(0xFF9CC4FF).copy(alpha = 0.20f),
        topLeft = Offset(w * 0.12f, h - 2.dp.toPx()),
        size = Size(w * 0.76f, 1.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx())
    )
}
