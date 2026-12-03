package de.solvex.plansync.funktionen.logo

import de.solvex.plansync.data.*
import org.junit.Assert.*
import org.junit.Test

class LogoCropTest {
    @Test fun wholeSquareStartsCenteredAndUncropped() {
        val crop = logoCrop(500, 500, 256f, 96f, 1f, 0f, 0f)
        assertEquals(80f, crop.left, .01f)
        assertEquals(0f, crop.top, .01f)
        assertEquals(96f, crop.width, .01f)
        assertEquals(96f, crop.height, .01f)
    }

    @Test fun panStopsAtImageEdgesWithoutExposingMoreBackground() {
        val left = logoCrop(800, 300, 256f, 96f, 2f, -100f, -100f)
        val right = logoCrop(800, 300, 256f, 96f, 2f, 100f, 100f)
        assertEquals(-256f, left.left, .01f)
        assertEquals(-96f, left.top, .01f)
        assertEquals(0f, right.left, .01f)
        assertEquals(0f, right.top, .01f)
    }

    @Test fun previewAndExportUseTheSameNormalizedCrop() {
        for ((width, height) in listOf(1600 to 900, 400 to 1200, 3000 to 100)) {
            for (zoom in listOf(1f, 2.4f, 6f)) {
                val output = logoCrop(width, height, 256f, 96f, zoom, -.7f, .2f)
                val preview = logoCrop(width, height, 800f, 300f, zoom, -.7f, .2f)
                assertEquals(output.left / 256, preview.left / 800, .0001f)
                assertEquals(output.top / 96, preview.top / 300, .0001f)
                assertEquals(output.width / 256, preview.width / 800, .0001f)
                assertEquals(output.height / 96, preview.height / 300, .0001f)
            }
        }
    }
}
