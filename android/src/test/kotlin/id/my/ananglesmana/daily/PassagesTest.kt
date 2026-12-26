package id.my.ananglesmana.daily

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PassagesTest {
    private val passages = File("src/main/res/raw/passages.txt").readLines()

    @Test
    fun `semua ayat masuk tepat sekali dan berurutan`() {
        var surah = 1
        var previous = 0
        var verses = 0
        for (passage in passages) {
            val (s, first, last) = passage.split(" ").map(String::toInt)
            if (s != surah) {
                assertEquals(surah + 1, s)
                surah = s
                previous = 0
            }
            assertEquals(passage, previous + 1, first)
            assertTrue(passage, last >= first)
            verses += last - first + 1
            previous = last
        }
        assertEquals(114, surah)
        assertEquals(6236, verses)
        assertTrue(passages.containsAll(listOf("107 4 7", "52 1 10", "94 5 6")))
    }

    /** Di web tiap surah satu kata, tiap angka heksa panjang satu bagian. */
    @Test
    fun `daftar di web sama dengan daftar di widget`() {
        val web = Regex("const PASSAGES='([^']+)'").find(File("../index.html").readText())!!.groupValues[1]
        val decoded = web.split(" ").flatMapIndexed { i, surah ->
            var next = 1
            surah.map { length ->
                val first = next
                next += length.digitToInt(16)
                "${i + 1} $first ${next - 1}"
            }
        }
        assertEquals(passages, decoded)
    }

    @Test
    fun `ayat harian tidak berulang selama setahun kabisat penuh`() {
        val start = LocalDate.of(2028, 1, 1)
        val year = (0L until 366).map { dailyPassage(passages, 12345, start.plusDays(it)) }
        assertEquals(366, year.toSet().size)
        assertEquals(year[0], dailyPassage(passages, 12345, start))
    }

    @Test
    fun `nomor ayat hanya muncul kalau ayatnya bersambung`() {
        assertEquals("ا", arabicText(listOf("ا"), 6))
        assertEquals("ا ﴿٩﴾ ب ﴿١٠﴾", arabicText(listOf("ا", "ب"), 9))
    }
}
