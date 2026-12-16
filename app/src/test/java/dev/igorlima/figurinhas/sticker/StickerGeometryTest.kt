package dev.igorlima.figurinhas.sticker

import org.junit.Assert.assertEquals
import org.junit.Test

class StickerGeometryTest {
    @Test fun landscape_fitsWidth() = assertEquals(RectI(16, 136, 480, 240), fitInto(1000, 500, 16))
    @Test fun portrait_fitsHeight() = assertEquals(RectI(136, 16, 240, 480), fitInto(500, 1000, 16))
    @Test fun square_fillsInset() = assertEquals(RectI(28, 28, 456, 456), fitInto(300, 300, 28))
}
