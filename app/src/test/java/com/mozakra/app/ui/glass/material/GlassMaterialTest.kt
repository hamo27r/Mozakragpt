package com.mozakra.app.ui.glass.material

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMaterialTest {
    @Test
    fun darknessCurveHasStableEndpoints() {
        assertEquals(0f, GlassMaterial.darkness(GlassMaterial.NotDark), 0.0001f)
        assertEquals(1f, GlassMaterial.darkness(GlassMaterial.NearBlack), 0.0001f)
        assertEquals(0.5f, GlassMaterial.darkness((GlassMaterial.NotDark + GlassMaterial.NearBlack) / 2f), 0.0001f)
    }

    @Test
    fun darkBackgroundStrengthensRimAndRefraction() {
        val bright = GlassMaterial.spec(GlassRole.Pill, 0.8f)
        val dark = GlassMaterial.spec(GlassRole.Pill, 0.005f)

        assertTrue(dark.rimAlpha > bright.rimAlpha)
        assertTrue(dark.innerGlowAlpha > bright.innerGlowAlpha)
        assertTrue(dark.refractionAmountDp > bright.refractionAmountDp)
    }

    @Test
    fun surfaceTintRemainsWithinDesignedAlphaRange() {
        val luminances = listOf(0f, 0.02f, 0.05f, 0.12f, 0.4f, 0.8f, 1f)
        luminances.forEach { luminance ->
            val alpha = GlassMaterial.surfaceTint(Color.Unspecified, luminance).alpha
            assertTrue("alpha must be finite at luminance=$luminance", alpha.isFinite())
            assertTrue("alpha=$alpha at luminance=$luminance", alpha in 0f..1f)
        }
        // Compose packs color alpha into a finite-precision channel, so use a
        // perceptual tolerance rather than comparing the packed value exactly.
        assertEquals(
            GlassMaterial.ClearTintAlphaMax,
            GlassMaterial.surfaceTint(Color.Unspecified, 0f).alpha,
            0.01f
        )
        assertEquals(
            GlassMaterial.TintAlphaMax,
            GlassMaterial.surfaceTint(Color.Unspecified, 1f).alpha,
            0.01f
        )
    }

    @Test
    fun glassTierHonoursPlatformAndAccessibilityFallbacks() {
        assertEquals(
            GlassTier.Flat,
            GlassMaterial.tier(blur = true, refraction = true, reduceTransparency = true)
        )
        assertEquals(
            GlassTier.Flat,
            GlassMaterial.tier(blur = true, refraction = true, batterySaver = true)
        )
        assertEquals(GlassTier.Blur, GlassMaterial.tier(blur = true, refraction = false))
        assertEquals(GlassTier.Full, GlassMaterial.tier(blur = true, refraction = true))
    }

    @Test
    fun glassTierFallsBackForMissingPlatformFeaturesAndConstrainedDevices() {
        assertEquals(GlassTier.Flat, GlassMaterial.tier(blur = false, refraction = false))
        assertEquals(GlassTier.Blur, GlassMaterial.tier(blur = true, refraction = false))
        assertEquals(GlassTier.Flat, GlassMaterial.tier(blur = true, refraction = true, lowRam = true))
        assertEquals(GlassTier.Flat, GlassMaterial.tier(blur = true, refraction = true, batterySaver = true))
    }

    @Test
    fun contrastChoosesReadableInkForLightAndDarkGlass() {
        val light = GlassMaterial.glassContrast(
            behind = Color.White,
            tint = GlassMaterial.NeutralTint.copy(alpha = 0.2f)
        )
        val dark = GlassMaterial.glassContrast(
            behind = Color.Black,
            tint = Color(0xFF303040).copy(alpha = 0.15f)
        )

        assertTrue(light.ratio >= GlassMaterial.MinTextContrast)
        assertTrue(dark.ratio >= GlassMaterial.MinTextContrast)
        assertTrue(light.label.luminance() < 0.5f)
        assertTrue(dark.label.luminance() > 0.5f)
    }
}
