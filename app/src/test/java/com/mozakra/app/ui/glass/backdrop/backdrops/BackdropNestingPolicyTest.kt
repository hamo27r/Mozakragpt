package com.mozakra.app.ui.glass.backdrop.backdrops

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropNestingPolicyTest {
    @Test
    fun allowsExactlyOneCaptureLevel() {
        assertTrue(canCaptureBackdropAtDepth(0))
        assertFalse(canCaptureBackdropAtDepth(MAX_BACKDROP_NESTING_DEPTH))
        assertFalse(canCaptureBackdropAtDepth(MAX_BACKDROP_NESTING_DEPTH + 1))
    }

    @Test
    fun switchesToFlatGlassOnlyBeyondTheLimit() {
        assertFalse(shouldUseFlatGlassAtDepth(MAX_BACKDROP_NESTING_DEPTH))
        assertTrue(shouldUseFlatGlassAtDepth(MAX_BACKDROP_NESTING_DEPTH + 1))
    }
}
