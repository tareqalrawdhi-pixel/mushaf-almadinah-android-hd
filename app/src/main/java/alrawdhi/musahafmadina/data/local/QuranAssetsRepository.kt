package alrawdhi.musahafmadina.data.local

import alrawdhi.musahafmadina.data.model.AyahBound
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.JuzCatalog
import alrawdhi.musahafmadina.data.model.JuzInfo
import alrawdhi.musahafmadina.data.model.SurahInfo
import alrawdhi.musahafmadina.data.model.TafsirSource
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

class QuranAssetsRepository(private val context: Context) {

    private val initMutex = Mutex()
    private val tafsirMutex = Mutex()
    private val boundsMutex = Mutex()

    @Volatile
    private var initialized = false

    private var surahsList: List<SurahInfo> = emptyList()
    private var allAyahs: List<AyahRecord> = emptyList()
    private var ayahsByPageMap: Map<Int, List<AyahRecord>> = emptyMap()
    private var ayahsBySurahMap: Map<Int, List<AyahRecord>> = emptyMap()
    private var ayahByKeyMap: Map<String, AyahRecord> = emptyMap()
    private var juzListCache: List<JuzInfo> = emptyList()
    private var hizbQuarterStartGlobalMap: Map<Int, Int> = emptyMap()
    private var searchCorpus: List<Pair<AyahRecord, String>> = emptyList()

    private var boundsByPageMap: Map<Int, List<AyahBound>>? = null
    private val tafsirCache = mutableMapOf<TafsirSource, Map<String, String>>()

    private val pageBitmapCache = object : LruCache<Int, Bitmap>(10) {
        override fun entryRemoved(evicted: Boolean, key: Int?, oldValue: Bitmap?, newValue: Bitmap?) {
            // Let GC reclaim naturally; Compose ImageBitmap holds references briefly during transitions
        }
    }

    suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                val jsonText = readTextAsset("quran_data.json")
                val root = JSONObject(jsonText)
                val surahsArr = root.getJSONArray("surahs")
                val parsedSurahs = ArrayList<SurahInfo>(surahsArr.length())
                for (i in 0 until surahsArr.length()) {
                    val obj = surahsArr.getJSONObject(i)
                    parsedSurahs.add(
                        SurahInfo(
                            number = obj.getInt("n"),
                            name = obj.getString("name"),
                            isMeccan = obj.getString("type") == "M",
                            ayahCount = obj.getInt("count"),
                            startPage = obj.getInt("page")
                        )
                    )
                }

                val ayahsArr = root.getJSONArray("ayahs")
                val parsedAyahs = ArrayList<AyahRecord>(ayahsArr.length())
                val corpus = ArrayList<Pair<AyahRecord, String>>(ayahsArr.length())
                val byKey = HashMap<String, AyahRecord>(ayahsArr.length())
                val juzStarts = HashMap<Int, AyahRecord>(30)
                val hizbStarts = HashMap<Int, Int>(240)

                for (i in 0 until ayahsArr.length()) {
                    val obj = ayahsArr.getJSONObject(i)
                    val record = AyahRecord(
                        globalNumber = obj.getInt("g"),
                        surah = obj.getInt("s"),
                        ayah = obj.getInt("a"),
                        page = obj.getInt("p"),
                        juz = obj.getInt("j"),
                        hizbQuarter = obj.getInt("h"),
                        hasSajda = obj.optBoolean("sj", false),
                        textUthmani = obj.getString("u"),
                        textClean = obj.getString("c")
                    )
                    parsedAyahs.add(record)
                    corpus.add(record to normalizeArabic(record.textClean))
                    byKey["${record.surah}:${record.ayah}"] = record
                    if (!juzStarts.containsKey(record.juz)) {
                        juzStarts[record.juz] = record
                    }
                    if (!hizbStarts.containsKey(record.hizbQuarter)) {
                        hizbStarts[record.hizbQuarter] = record.globalNumber
                    }
                }

                surahsList = parsedSurahs
                allAyahs = parsedAyahs
                ayahsByPageMap = parsedAyahs.groupBy { it.page }
                ayahsBySurahMap = parsedAyahs.groupBy { it.surah }
                ayahByKeyMap = byKey
                hizbQuarterStartGlobalMap = hizbStarts
                searchCorpus = corpus
                juzListCache = (1..30).mapNotNull { j ->
                    val first = juzStarts[j] ?: return@mapNotNull null
                    JuzInfo(
                        number = j,
                        arabicName = JuzCatalog.juzNames.getOrElse(j - 1) { "الجزء $j" },
                        startSurah = first.surah,
                        startAyah = first.ayah,
                        startPage = first.page
                    )
                }
                initialized = true
            }
        }
    }

    suspend fun getSurahs(): List<SurahInfo> {
        ensureInitialized()
        return surahsList
    }

    suspend fun getJuzList(): List<JuzInfo> {
        ensureInitialized()
        return juzListCache
    }

    suspend fun getAyahsForPage(page: Int): List<AyahRecord> {
        ensureInitialized()
        return ayahsByPageMap[page].orEmpty()
    }

    suspend fun getAyahsForSurah(surah: Int): List<AyahRecord> {
        ensureInitialized()
        return ayahsBySurahMap[surah].orEmpty()
    }

    suspend fun getAyah(surah: Int, ayah: Int): AyahRecord? {
        ensureInitialized()
        return ayahByKeyMap["$surah:$ayah"]
    }

    suspend fun getAllAyahs(): List<AyahRecord> {
        ensureInitialized()
        return allAyahs
    }

    fun getSurahName(surahNumber: Int): String {
        return surahsList.getOrNull(surahNumber - 1)?.name ?: "سورة $surahNumber"
    }

    fun isHizbQuarterStartAyah(ayah: AyahRecord): Boolean {
        return hizbQuarterStartGlobalMap[ayah.hizbQuarter] == ayah.globalNumber
    }

    fun milestoneLabelForAyah(ayah: AyahRecord): String? {
        if (!isHizbQuarterStartAyah(ayah)) return null
        val h = ayah.hizbQuarter.coerceIn(1, 240)
        val juz = ayah.juz.coerceIn(1, 30)
        val hizb = ((h - 1) / 4) + 1
        val quarterInHizb = (h - 1) % 4
        val isJuzStart = (h - 1) % 8 == 0
        return when (quarterInHizb) {
            0 -> if (isJuzStart) "الجزء $juz" else "الحزب $hizb"
            1 -> "ربع الحزب $hizb"
            2 -> "نصف الحزب $hizb"
            else -> "ثلاثة أرباع الحزب $hizb"
        }
    }

    fun sajdahLabelForAyah(ayah: AyahRecord): String? {
        if (!ayah.hasSajda) return null
        val surahName = getSurahName(ayah.surah)
        return "موضع سجدة تلاوة • $surahName (${ayah.ayah})"
    }

    suspend fun getBoundsForPage(page: Int): List<AyahBound> {
        val current = boundsByPageMap
        if (current != null) return current[page].orEmpty()
        return boundsMutex.withLock {
            val cached = boundsByPageMap
            if (cached != null) return@withLock cached[page].orEmpty()
            withContext(Dispatchers.IO) {
                val jsonText = readTextAsset("ayah_bounds.json")
                val root = JSONObject(jsonText)
                val map = HashMap<Int, List<AyahBound>>(604)
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val pg = key.toIntOrNull() ?: continue
                    val arr = root.getJSONArray(key)
                    val list = ArrayList<AyahBound>(arr.length())
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONArray(i)
                        list.add(
                            AyahBound(
                                surah = item.getInt(0),
                                ayah = item.getInt(1),
                                minX = item.getInt(2),
                                minY = item.getInt(3),
                                maxX = item.getInt(4),
                                maxY = item.getInt(5)
                            )
                        )
                    }
                    map[pg] = list
                }
                boundsByPageMap = map
                map[page].orEmpty()
            }
        }
    }

    suspend fun loadPageBitmap(page: Int): Bitmap? = withContext(Dispatchers.IO) {
        val safePage = page.coerceIn(1, 604)
        pageBitmapCache.get(safePage)?.let { if (!it.isRecycled) return@withContext it }
        val fileName = String.format(Locale.US, "pages/page%03d.webp", safePage)
        runCatching {
            context.assets.open(fileName).use { stream ->
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()?.also { bmp ->
            pageBitmapCache.put(safePage, bmp)
        }
    }

    suspend fun getTafsirText(surah: Int, ayah: Int, source: TafsirSource): String {
        val map = getOrLoadTafsirMap(source)
        return map["$surah:$ayah"].orEmpty()
    }

    private suspend fun getOrLoadTafsirMap(source: TafsirSource): Map<String, String> {
        tafsirCache[source]?.let { return it }
        return tafsirMutex.withLock {
            tafsirCache[source]?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val assetName = when (source) {
                    TafsirSource.MUYASSAR -> "tafsir_muyassar.json"
                    TafsirSource.JALALAYN -> "tafsir_jalalayn.json"
                    TafsirSource.WORD_MEANINGS -> "word_meanings.json"
                }
                val root = JSONObject(readTextAsset(assetName))
                val map = HashMap<String, String>(6236)
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    map[key] = root.getString(key)
                }
                tafsirCache[source] = map
                map
            }
        }
    }

    suspend fun searchAyahs(rawQuery: String, limit: Int = 120): List<AyahRecord> {
        ensureInitialized()
        val normalized = normalizeArabic(rawQuery).trim()
        if (normalized.length < 2) return emptyList()
        return withContext(Dispatchers.Default) {
            val tokens = normalized.split(" ").filter { it.isNotBlank() }
            val results = ArrayList<AyahRecord>(minOf(limit, 64))
            for ((record, cleanNorm) in searchCorpus) {
                var matched = true
                for (token in tokens) {
                    if (!cleanNorm.contains(token)) {
                        matched = false
                        break
                    }
                }
                if (matched) {
                    results.add(record)
                    if (results.size >= limit) break
                }
            }
            results
        }
    }

    suspend fun searchSurahs(rawQuery: String): List<SurahInfo> {
        ensureInitialized()
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return surahsList
        val num = trimmed.toIntOrNull()
        val normQuery = normalizeArabic(trimmed)
        return surahsList.filter { surah ->
            (num != null && surah.number == num) ||
                normalizeArabic(surah.name).contains(normQuery)
        }
    }

    private fun readTextAsset(fileName: String): String {
        context.assets.open(fileName).use { raw ->
            BufferedReader(InputStreamReader(raw, Charsets.UTF_8)).use { reader ->
                return reader.readText()
            }
        }
    }

    companion object {
        private val DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")

        fun normalizeArabic(input: String): String {
            return DIACRITICS_REGEX.replace(input, "")
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ٱ', 'ا')
                .replace('ى', 'ي')
                .replace('ة', 'ه')
                .replace('ؤ', 'و')
                .replace('ئ', 'ي')
                .replace("سوره ", "")
                .replace("سورة ", "")
                .trim()
        }
    }
}
