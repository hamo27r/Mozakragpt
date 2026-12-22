package com.mozakra.app.ui.glass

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
import com.mozakra.app.ui.glass.backdrop.highlight.HighlightStyle
import com.mozakra.app.ui.glass.backdrop.shadow.Shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
                    alpha = (0.58f * intensity).coerceIn(0f, 0.85f),
                    style = HighlightStyle.Default(
                        angle = lightAngle(),
                        falloff = 1f,
                        shade = Color(0xFFB8D9F4)
                    )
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}


/**
 * Low-cost device-tilt lighting. The sensor is active only while this glass surface is composed,
 * and remains at its resting angle when motion is disabled or battery saver is active.
 */
@Composable
private fun rememberGlassLightAngle(): () -> Float {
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
    return remember(angle) { { angle.floatValue } }
}
