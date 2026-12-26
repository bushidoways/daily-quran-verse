package id.my.ananglesmana.daily

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class GlassTintTest {
    private fun luminance(rgb: List<Double>) = rgb
        .map { it / 255 }
        .map { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        .let { (r, g, b) -> 0.2126 * r + 0.7152 * g + 0.0722 * b }

    @Test
    fun `teks terjemahan tetap terbaca di wallpaper putih polos, apa pun rona kacanya`() {
        val steps = listOf(0, 64, 128, 192, 255)
        for (r in steps) for (g in steps) for (b in steps) {
            val tint = glassTint((r shl 16) or (g shl 8) or b)
            val alpha = (tint ushr 24) / 255.0
            val behind = listOf(16, 8, 0).map { (tint shr it and 0xFF) * alpha + 255 * (1 - alpha) }
            val text = behind.map { 255 * 0.92 + it * 0.08 } // @color/soft
            val contrast = (luminance(text) + 0.05) / (luminance(behind) + 0.05)
            assertTrue("rgb($r, $g, $b) cuma $contrast", contrast >= 4.5)
        }
    }
}
