package com.hh.sweepscape

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.hh.sweepscape.content.*
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceContrastTest {
    private fun checkContrast(foreground: Color, background: Color, minimum: Float = 4.5f) {
        val a = foreground.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
        assertTrue("$foreground on $background has contrast $ratio, expected at least $minimum", ratio >= minimum)
    }

    @Test fun panelAndCardLabels() {
        for (surface in panelStops + Color.White + softMint) {
            for (text in listOf(ink, sub, accent, copper, plum, danger)) checkContrast(text, surface)
        }
    }

    @Test fun primaryAndExitButtons() {
        for (stop in primaryStops) checkContrast(Color.White, stop)
        checkContrast(danger, alertPressed)
    }

    @Test fun switchThumbAndFocusRing() {
        for (track in listOf(accent, switchOff)) checkContrast(Color.White, track, 3f)
        checkContrast(focusRing, softMint, 3f)
    }
}
