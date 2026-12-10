package alrawdhi.musahafmadina

import alrawdhi.musahafmadina.data.local.QuranAssetsRepository
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MushafAssetsAndSajdahTest {

    @Test
    fun all604WebpPagesAndCalibratedBoundsArePresentAndValid() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = QuranAssetsRepository(context)
        repo.ensureInitialized()

        val assetPages = context.assets.list("pages")?.toSet().orEmpty()
        assertEquals(604, assetPages.size)
        for (page in 1..604) {
            val expectedName = String.format("page%03d.webp", page)
            assertTrue("Missing $expectedName", expectedName in assetPages)

            val bounds = repo.getBoundsForPage(page)
            assertTrue("Empty bounds on page $page", bounds.isNotEmpty())
            for (b in bounds) {
                assertTrue("Invalid X on p$page: ${b.minX}..${b.maxX}", b.minX in 0..b.maxX && b.maxX <= 1024)
                assertTrue("Invalid Y on p$page: ${b.minY}..${b.maxY}", b.minY in 0..b.maxY && b.maxY <= 1656)
            }
        }

        for (samplePage in listOf(1, 2, 3, 50, 176, 187, 454, 604)) {
            val header = context.assets.open(String.format("pages/page%03d.webp", samplePage)).use { input ->
                ByteArray(30).also { buf ->
                    val read = input.read(buf)
                    assertEquals("Short WebP header on page $samplePage", 30, read)
                }
            }
            assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBP", String(header, 8, 4, Charsets.US_ASCII))
            val chunk = String(header, 12, 4, Charsets.US_ASCII)
            val width: Int
            val height: Int
            if (chunk == "VP8L") {
                val packed = (header[21].toInt() and 0xFF) or
                    ((header[22].toInt() and 0xFF) shl 8) or
                    ((header[23].toInt() and 0xFF) shl 16) or
                    ((header[24].toInt() and 0xFF) shl 24)
                width = (packed and 0x3FFF) + 1
                height = ((packed ushr 14) and 0x3FFF) + 1
            } else {
                assertEquals("VP8X", chunk)
                width = ((header[24].toInt() and 0xFF) or
                    ((header[25].toInt() and 0xFF) shl 8) or
                    ((header[26].toInt() and 0xFF) shl 16)) + 1
                height = ((header[27].toInt() and 0xFF) or
                    ((header[28].toInt() and 0xFF) shl 8) or
                    ((header[29].toInt() and 0xFF) shl 16)) + 1
            }
            assertEquals(1080, width)
            assertEquals(1722, height)
            val bmp = repo.loadPageBitmap(samplePage)
            assertNotNull("Failed to load page asset stream for page $samplePage", bmp)
        }
    }

    @Test
    fun allFifteenOfficialHafsSajdahPositionsAreDetected() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = QuranAssetsRepository(context)
        repo.ensureInitialized()

        val expectedSajdahKeys = setOf(
            "7:206", "13:15", "16:50", "17:109", "19:58",
            "22:18", "22:77", "25:60", "27:26", "32:15",
            "38:24", "41:38", "53:62", "84:21", "96:19"
        )
        val actualSajdahKeys = repo.getAllAyahs()
            .filter { it.hasSajda }
            .map { "${it.surah}:${it.ayah}" }
            .toSet()

        assertEquals(expectedSajdahKeys, actualSajdahKeys)

        val arafSajdah = repo.getAyah(7, 206)!!
        val label = repo.sajdahLabelForAyah(arafSajdah)
        assertNotNull(label)
        assertTrue(label!!.contains("سجدة"))
        assertTrue(label.contains("206"))

        val fatiha1 = repo.getAyah(1, 1)!!
        assertNull(repo.sajdahLabelForAyah(fatiha1))
    }
}
