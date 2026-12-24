package com.mozakra.app.ui.glass.backdrop.internal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundedRectShaderGeometryTest {
    @Test
    fun asymmetricRoundedCornersUseCoordinatesRelativeToSurfaceCenter() {
        val shaders = listOf(
            RoundedRectRefractionShaderString,
            RoundedRectRefractionWithDispersionShaderString,
            DefaultHighlightShaderString,
            AmbientHighlightShaderString
        )

        shaders.forEach { shader ->
            assertTrue(
                "Each rounded-rectangle shader must select its corner from centered coordinates",
                shader.contains("radiusAt(centeredCoord, cornerRadii)")
            )
            assertFalse(
                "Raw top-left-origin coordinates select the wrong corner for asymmetric shapes",
                shader.contains("radiusAt(coord, cornerRadii)")
            )
        }
    }
}
