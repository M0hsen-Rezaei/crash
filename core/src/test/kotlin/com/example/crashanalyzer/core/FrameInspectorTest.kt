package com.example.crashanalyzer.core

import kotlin.test.Test
import kotlin.test.assertEquals

class FrameInspectorTest {
    private val w = 100
    private val h = 200
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val orange = 0xFFDD8833.toInt()

    private fun verdict(pixel: (x: Int, y: Int) -> Int) =
        FrameInspector.inspect(IntArray(w * h) { pixel(it % w, it / w) }, w, h).verdict

    @Test fun blackFrameIsBlank() = assertEquals(FrameVerdict.BLANK, verdict { _, _ -> black })

    @Test fun systemBarsAloneDoNotCountAsContent() =
        assertEquals(FrameVerdict.BLANK, verdict { _, y -> if (y < 16 || y >= 184) white else black })

    @Test fun flatColourIsBlank() = assertEquals(FrameVerdict.BLANK, verdict { _, _ -> white })

    @Test fun pageWithAButtonHasContent() =
        assertEquals(FrameVerdict.HAS_CONTENT, verdict { _, y -> if (y in 100..120) orange else white })
}
