package com.mozakra.app.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import com.mozakra.app.ui.glass.backdrop.backdrops.LayerBackdrop
import com.mozakra.app.ui.glass.backdrop.drawBackdrop
import com.mozakra.app.ui.glass.backdrop.effects.blur
import com.mozakra.app.ui.glass.backdrop.effects.colorControls
import com.mozakra.app.ui.glass.backdrop.effects.lens
import com.mozakra.app.ui.glass.backdrop.highlight.Highlight
import com.mozakra.app.ui.glass.backdrop.shadow.Shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalGlassIntensity = compositionLocalOf { 1f }
val LocalLiquidGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }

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

    val lightAngle = rememberGlassLightAngle()
    val backdrop = LocalLiquidGlassBackdrop.current
    val capturedGlass = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // Saturation and a light frost precede the rounded-edge lens refraction.
                colorControls(saturation = 1.45f)
                blur((2f * intensity).dp.toPx())
                lens(
                    refractionHeight = (24f * intensity).dp.toPx(),
                    refractionAmount = (24f * intensity).dp.toPx(),
                    depthEffect = true,
                    chromaticAberrationAmount = (0.08f * intensity).coerceIn(0f, 0.12f)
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
            onDrawSurface = { drawRect(Color(0x44101B30)) }
        )
    } else {
        Modifier.background(Color(0x44101B30))
    }

    Box(
        modifier = modifier
            .shadow(26.dp, shape, clip = false, ambientColor = Color(0x664B8BCB), spotColor = Color(0x885B9ED8))
            .clip(shape)
            .then(capturedGlass)
            .exhaleSpecularRim(shape, intensity, phase, lightAngle)
    ) {
        // Soft localized light blooms create the curved, illuminated glass edge.
        // They remain subtle so text contrast is preserved across dark backgrounds.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFBFEAFF).copy(alpha = .105f * intensity),
                            Color(0xFF8CCBFF).copy(alpha = .035f * intensity),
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
                            Color(0xFF77DDF5).copy(alpha = .075f * intensity),
                            Color(0xFF7C9EFF).copy(alpha = .025f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(900f, 1200f),
                        radius = 460f
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}

 
/**
 * A restrained specular bevel: brightest at the upper-left, almost absent along
 * the sides, with a softer return highlight at the lower-right.
 */
private fun Modifier.exhaleSpecularRim(
    shape: androidx.compose.ui.graphics.Shape,
    intensity: Float,
    phase: Float,
    lightAngle: Float
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val edge = Path().apply { addOutline(outline) }
    val radians = lightAngle * (PI.toFloat() / 180f)
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val reach = (size.width * size.width + size.height * size.height).let { kotlin.math.sqrt(it) } * 0.5f
    val direction = Offset(cos(radians), sin(radians))
    val lightStart = center - direction * reach
    val lightEnd = center + direction * reach
    val light = Brush.linearGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.76f),
            0.12f to Color.White.copy(alpha = 0.22f),
            0.48f to Color.White.copy(alpha = 0.045f),
            0.82f to Color(0xFFBDEBFF).copy(alpha = 0.10f),
            1f to Color.White.copy(alpha = 0.48f + 0.08f * phase)
        ),
        start = lightStart,
        end = lightEnd
    )
    onDrawWithContent {
        drawContent()
        clipPath(edge) {
            // Build the bevel from two soft, nested light catches rather than a single outline.
            // This follows the same optical principle as Exhale's multi-step specular rim.
            drawPath(
                path = edge,
                brush = light,
                alpha = (0.58f * intensity).coerceIn(0f, 1f),
                style = Stroke(width = 0.8.dp.toPx())
            )
            drawPath(
                path = edge,
                brush = light,
                alpha = (0.16f * intensity).coerceIn(0f, 0.3f),
                style = Stroke(width = 2.0.dp.toPx())
            )
            drawPath(
                path = edge,
                color = Color.White.copy(alpha = 0.035f * intensity),
                style = Stroke(width = 3.2.dp.toPx())
            )
        }
    }
}


/**
 * Low-cost device-tilt lighting. The sensor is active only while this glass surface is composed,
 * and remains at its resting angle when motion is disabled or battery saver is active.
 */
@Composable
private fun rememberGlassLightAngle(): Float {
    val context = LocalContext.current
    val angle = remember { mutableFloatStateOf(45f) }
    DisposableEffect(context) {
        val animationsEnabled = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!animationsEnabled || power?.isPowerSaveMode == true || manager == null || sensor == null) {
            onDispose { }
        } else {
            var smoothed = 45f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = (event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                    val y = (event.values[1] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                    val target = (45f + x * 34f - (y - 0.55f) * 12f).coerceIn(8f, 82f)
                    smoothed += (target - smoothed) * 0.12f
                    if (kotlin.math.abs(smoothed - angle.floatValue) >= 0.4f) {
                        angle.floatValue = smoothed
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { manager.unregisterListener(listener) }
        }
    }
    return angle.floatValue
}
