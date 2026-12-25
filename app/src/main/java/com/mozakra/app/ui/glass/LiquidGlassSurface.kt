package com.mozakra.app.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import android.app.ActivityManager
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
import com.mozakra.app.ui.glass.backdrop.backdrops.LocalBackdropNestingDepth
import com.mozakra.app.ui.glass.backdrop.backdrops.MAX_BACKDROP_NESTING_DEPTH
import com.mozakra.app.ui.glass.backdrop.drawBackdrop
import com.mozakra.app.ui.glass.backdrop.isRenderEffectSupported
import com.mozakra.app.ui.glass.backdrop.isRuntimeShaderSupported
import com.mozakra.app.ui.glass.backdrop.effects.blur
import com.mozakra.app.ui.glass.backdrop.effects.colorControls
import com.mozakra.app.ui.glass.backdrop.effects.lens
import com.mozakra.app.ui.glass.backdrop.highlight.Highlight
import com.mozakra.app.ui.glass.backdrop.highlight.HighlightStyle
import com.mozakra.app.ui.glass.backdrop.shadow.Shadow
import com.mozakra.app.ui.glass.material.GlassMaterial
import com.mozakra.app.ui.glass.material.GlassRole
import com.mozakra.app.ui.glass.material.GlassTier
import com.mozakra.app.ui.glass.material.ExhaleGlassTokens
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalGlassIntensity = compositionLocalOf { ExhaleGlassTokens.DefaultIntensity }
val LocalGlassReducedTransparency = compositionLocalOf { false }
val LocalLiquidGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * Mozakra's shared glass surface foundation.
 *
 * Uses the vendored Kyant0 Backdrop v2 rendering pipeline for captured pixels,
 * GPU blur and AGSL lens refraction, with a shader-lit specular edge and restrained neutral material tint.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    contentPadding: Dp = 18.dp,
    dockMaterial: Boolean = false,
    materialRole: GlassRole? = null,
    behindColor: Color = Color(0xFF10182A),
    content: @Composable ColumnScope.() -> Unit
) {
    val intensity = ExhaleGlassTokens.intensity(LocalGlassIntensity.current)
    val glassRole = materialRole ?: if (dockMaterial) GlassRole.Dock else GlassRole.Pill
    val behindLuminance = behindColor.luminance()
    val glassSpec = GlassMaterial.spec(glassRole, behindLuminance)
    val materialTint = GlassMaterial.surfaceTint(Color.Unspecified, behindLuminance, intensity)
    val lightAngle = rememberGlassLightAngle(enabled = dockMaterial)
    val backdrop = LocalLiquidGlassBackdrop.current
    val backdropNestingDepth = LocalBackdropNestingDepth.current
    val context = LocalContext.current
    // Keep the full optical pipeline on capable devices, but honour platform and power limits.
    // This also makes the material's documented Flat/Blur/Full tiers affect the live renderer.
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val activityManager = remember(context) {
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    }
    val glassTier = if (backdropNestingDepth > MAX_BACKDROP_NESTING_DEPTH) {
        // Beyond the one permitted capture level, avoid adding another GPU render pass.
        GlassTier.Flat
    } else {
        GlassMaterial.tier(
            blur = isRenderEffectSupported(),
            refraction = isRuntimeShaderSupported(),
            batterySaver = powerManager?.isPowerSaveMode == true,
            reduceTransparency = LocalGlassReducedTransparency.current,
            lowRam = activityManager?.isLowRamDevice == true
        )
    }
    val capturedGlass = if (backdrop != null && glassTier != GlassTier.Flat) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                // Saturation and frost are available on API 31+.
                colorControls(saturation = glassSpec.saturation)
                // Small surfaces are sampled below full resolution to reduce GPU cost;
                // the dock stays at full resolution so its moving edge remains crisp.
                blur((glassSpec.blurDp * intensity.blurScale).dp.toPx())
                // AGSL refraction is API 33+. Older devices retain the same material and blur.
                if (glassTier == GlassTier.Full) {
                    lens(
                        refractionHeight = (glassSpec.refractionHeightDp * intensity.refractionScale).dp.toPx(),
                        refractionAmount = (glassSpec.refractionAmountDp * intensity.refractionScale).dp.toPx(),
                        depthEffect = true,
                        chromaticAberrationAmount = glassSpec.chromaticAberration
                    )
                }
            },
            highlight = {
                Highlight(
                    width = (0.5f * intensity.rimScale).dp,
                    blurRadius = (0.25f * intensity.rimScale).dp,
                    alpha = (if (dockMaterial) 1f else 0.7f) * intensity.rimScale.coerceIn(0f, 1f),
                    style = HighlightStyle.Default(
                        color = Color.White.copy(alpha = if (dockMaterial) 0.5f else 0.75f),
                        angle = lightAngle(),
                        falloff = 1f,
                        shade = if (dockMaterial) null else Color(0xFFB8D9F4)
                    )
                )
            },
            shadow = {
                Shadow(
                    radius = glassSpec.shadowRadiusDp.dp,
                    offset = DpOffset(0.dp, glassSpec.shadowOffsetDp.dp),
                    color = Color.Black.copy(alpha = glassSpec.shadowAlpha)
                )
            },
            onDrawSurface = {
                drawRect(materialTint)
            },
            backdropScale = glassSpec.backdropScale
        )
    } else {
        Modifier.background(materialTint)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(capturedGlass)
            .touchGlow(shape)
            .specularRim(shape, strength = if (dockMaterial) 0.42f else 0.55f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}


/**
 * Low-cost device-tilt lighting. The sensor is active only while this glass surface is composed,
 * and remains at its resting angle when motion is disabled or battery saver is active.
 */
@Composable
private fun rememberGlassLightAngle(enabled: Boolean): () -> Float {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val angle = remember { mutableFloatStateOf(45f) }
    DisposableEffect(context, lifecycle, enabled) {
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
        if (!enabled || !animationsEnabled || power?.isPowerSaveMode == true || manager == null || sensor == null) {
            angle.floatValue = 45f
            onDispose { }
        } else {
            var smoothed = 45f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val roll = (event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                    val pitch = ((event.values[1] / SensorManager.GRAVITY_EARTH) - 0.57f).coerceIn(-1f, 1f)
                    val target = 45f + roll * 40f - pitch * 15f
                    smoothed += (target - smoothed) * 0.12f
                    if (kotlin.math.abs(smoothed - angle.floatValue) >= 0.4f) {
                        angle.floatValue = smoothed
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            fun start() { manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
            fun stop() { manager.unregisterListener(listener) }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> start()
                    Lifecycle.Event.ON_PAUSE -> stop()
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
            onDispose {
                lifecycle.removeObserver(observer)
                stop()
            }
        }
    }
    return remember(angle) { { angle.floatValue } }
}
