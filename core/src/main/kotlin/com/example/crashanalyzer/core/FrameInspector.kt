package com.example.crashanalyzer.core

enum class FrameVerdict { BLANK, HAS_CONTENT }

data class FrameStats(val darkFraction: Float, val dominantFraction: Float, val verdict: FrameVerdict)

/**
 * Decides whether a captured frame holds any picture. A FLAG_SECURE window is
 * captured as black while system bars stay visible, so the top and bottom
 * bands are ignored. All bounds are relative to the frame size.
 */
object FrameInspector {
    private const val EDGE_BAND = 0.12f
    private const val STEP = 4
    private const val DARK_LUMA = 16
    private const val BLANK_LIMIT = 0.995f

    fun inspect(pixels: IntArray, width: Int, height: Int): FrameStats {
        require(width > 0 && height > 0 && pixels.size >= width * height) { "Invalid frame" }
        val top = (height * EDGE_BAND).toInt()
        val bottom = height - top
        val buckets = IntArray(4096) // 4 bits per colour channel
        var dark = 0
        var total = 0
        for (y in top until bottom step STEP) {
            for (x in 0 until width step STEP) {
                val p = pixels[y * width + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                if ((r * 299 + g * 587 + b * 114) / 1000 < DARK_LUMA) dark++
                buckets[((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)]++
                total++
            }
        }
        val darkFraction = dark.toFloat() / total
        val dominantFraction = buckets.max().toFloat() / total
        val blank = darkFraction >= BLANK_LIMIT || dominantFraction >= BLANK_LIMIT
        return FrameStats(darkFraction, dominantFraction, if (blank) FrameVerdict.BLANK else FrameVerdict.HAS_CONTENT)
    }
}
