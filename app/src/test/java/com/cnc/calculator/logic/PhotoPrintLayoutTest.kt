package com.cnc.calculator.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoPrintLayoutTest {
    @Test fun printDimensionsConvertMillimetresAt300Dpi() {
        assertEquals(1181, PrintSize(100, 150).widthPx)
        assertEquals(1772, PrintSize(100, 150).heightPx)
        assertEquals(3508, PrintSize(210, 297).heightPx)
    }

    @Test fun fillCanMoveTheCropAcrossTheFullPhoto() {
        val left = printPlacement(400f, 200f, 100f, 150f, true, 0f, .5f)
        val right = printPlacement(400f, 200f, 100f, 150f, true, 1f, .5f)
        assertEquals(0f, left.left, 0.001f)
        assertEquals(-200f, right.left, 0.001f)
        assertEquals(300f, right.width, 0.001f)
        assertEquals(150f, right.height, 0.001f)
    }

    @Test fun fitCentersTheWholePhotoRegardlessOfCropPosition() {
        val layout = printPlacement(400f, 200f, 100f, 150f, false, 1f, 0f)
        assertEquals(PrintPlacement(0f, 50f, 100f, 50f), layout)
    }
}
