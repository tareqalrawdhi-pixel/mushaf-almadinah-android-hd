package alrawdhi.musahafmadina.share

import alrawdhi.musahafmadina.R
import alrawdhi.musahafmadina.data.model.AyahRecord
import alrawdhi.musahafmadina.data.model.ShareCardTheme
import alrawdhi.musahafmadina.data.model.TafsirSource
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

object AyahShareHelper {

    fun shareVerbatimText(context: Context, ayah: AyahRecord, surahName: String) {
        val text = "﴿${ayah.textUthmani}﴾\n[$surahName: آية ${ayah.ayah}]"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الآية الكريمة"))
    }

    fun formatVerbatimTafsirText(
        ayah: AyahRecord,
        surahName: String,
        source: TafsirSource,
        tafsirText: String
    ): String {
        return buildString {
            append("﴿${ayah.textUthmani}﴾\n")
            append("[$surahName: الآية ${ayah.ayah}]\n\n")
            append("${source.arabicTitle}:\n")
            append(tafsirText)
        }
    }

    fun shareTafsirText(
        context: Context,
        ayah: AyahRecord,
        surahName: String,
        source: TafsirSource,
        tafsirText: String
    ) {
        val body = formatVerbatimTafsirText(ayah, surahName, source, tafsirText)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة ${source.arabicTitle}"))
    }

    fun copyTafsirText(
        context: Context,
        ayah: AyahRecord,
        surahName: String,
        source: TafsirSource,
        tafsirText: String
    ) {
        val body = formatVerbatimTafsirText(ayah, surahName, source, tafsirText)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(source.arabicTitle, body))
    }

    fun shareTafsirCard(
        context: Context,
        ayah: AyahRecord,
        surahName: String,
        source: TafsirSource,
        tafsirText: String,
        cardTheme: ShareCardTheme = ShareCardTheme.PARCHMENT_GOLD
    ) {
        val width = 1080
        val amiriTypeface: Typeface = ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.SERIF
        val cairoTypeface: Typeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.SANS_SERIF

        val bgColor: Int
        val borderColor: Int
        val textColor: Int
        val accentColor: Int
        when (cardTheme) {
            ShareCardTheme.PARCHMENT_GOLD -> {
                bgColor = 0xFFFAF5EA.toInt()
                borderColor = 0xFFB88A2E.toInt()
                textColor = 0xFF1D1915.toInt()
                accentColor = 0xFF0F4C3A.toInt()
            }
            ShareCardTheme.EMERALD_NIGHT -> {
                bgColor = 0xFF0E1B16.toInt()
                borderColor = 0xFFD4AF5A.toInt()
                textColor = 0xFFEFE8D8.toInt()
                accentColor = 0xFFD4AF5A.toInt()
            }
            ShareCardTheme.ROYAL_IVORY -> {
                bgColor = 0xFFF4ECDA.toInt()
                borderColor = 0xFF8C6820.toInt()
                textColor = 0xFF281D12.toInt()
                accentColor = 0xFF5C3D1E.toInt()
            }
        }

        val textWidth = width - 190
        val verseText = "﴿ ${ayah.textUthmani} ﴾"
        val versePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 46f
            typeface = amiriTypeface
        }
        val verseLayout = StaticLayout.Builder.obtain(verseText, 0, verseText.length, versePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.12f)
            .build()

        val tafsirPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 32f
            typeface = cairoTypeface
        }
        val tafsirLayout = StaticLayout.Builder.obtain(tafsirText, 0, tafsirText.length, tafsirPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1.15f)
            .build()

        val height = maxOf(960, 290 + verseLayout.height + 90 + tafsirLayout.height + 160)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)

        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = borderColor
        }
        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = borderColor
            alpha = 190
        }
        canvas.drawRoundRect(RectF(34f, 34f, width - 34f, height - 34f), 28f, 28f, outerPaint)
        canvas.drawRoundRect(RectF(52f, 52f, width - 52f, height - 52f), 20f, 20f, innerPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 36f
            typeface = amiriTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$surahName • الآية ${ayah.ayah}", width / 2f, 128f, headerPaint)

        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2.5f
            alpha = 180
        }
        canvas.drawLine(width * 0.25f, 154f, width * 0.75f, 154f, divPaint)

        canvas.save()
        canvas.translate(95f, 196f)
        verseLayout.draw(canvas)
        canvas.restore()

        val sourceY = 196f + verseLayout.height + 46f
        val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 30f
            typeface = cairoTypeface
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${source.arabicTitle}:", width - 95f, sourceY, sourcePaint)

        canvas.save()
        canvas.translate(95f, sourceY + 26f)
        tafsirLayout.draw(canvas)
        canvas.restore()

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            alpha = 200
            textSize = 25f
            typeface = cairoTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("القرآن الكريم - مصحف المدينة النبوية • الصفحة ${ayah.page}", width / 2f, height - 80f, footerPaint)

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "tafsir_${ayah.surah}_${ayah.ayah}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$surahName - آية ${ayah.ayah} (${source.arabicTitle})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة بطاقة التفسير"))
    }

    fun renderCardBitmap(
        context: Context,
        ayah: AyahRecord,
        surahName: String,
        cardTheme: ShareCardTheme
    ): Bitmap {
        val width = 1080
        val amiriTypeface: Typeface = ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.SERIF
        val cairoTypeface: Typeface = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.SANS_SERIF

        val bgColor: Int
        val borderColor: Int
        val textColor: Int
        val accentColor: Int
        when (cardTheme) {
            ShareCardTheme.PARCHMENT_GOLD -> {
                bgColor = 0xFFFAF5EA.toInt()
                borderColor = 0xFFB88A2E.toInt()
                textColor = 0xFF1D1915.toInt()
                accentColor = 0xFF0F4C3A.toInt()
            }
            ShareCardTheme.EMERALD_NIGHT -> {
                bgColor = 0xFF0E1B16.toInt()
                borderColor = 0xFFD4AF5A.toInt()
                textColor = 0xFFEFE8D8.toInt()
                accentColor = 0xFFD4AF5A.toInt()
            }
            ShareCardTheme.ROYAL_IVORY -> {
                bgColor = 0xFFF4ECDA.toInt()
                borderColor = 0xFF8C6820.toInt()
                textColor = 0xFF281D12.toInt()
                accentColor = 0xFF5C3D1E.toInt()
            }
        }

        val verseText = "﴿ ${ayah.textUthmani} ﴾"
        val versePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 54f
            typeface = amiriTypeface
        }

        val textWidth = width - 190
        val staticLayout = StaticLayout.Builder.obtain(verseText, 0, verseText.length, versePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(14f, 1.15f)
            .build()

        val height = maxOf(820, staticLayout.height + 420)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        canvas.drawColor(bgColor)

        // Subtle geometric corner watermarks
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = borderColor
            alpha = 34
        }
        drawEightPointStar(canvas, 130f, 130f, 95f, watermarkPaint)
        drawEightPointStar(canvas, width - 130f, 130f, 95f, watermarkPaint)
        drawEightPointStar(canvas, 130f, height - 130f, 95f, watermarkPaint)
        drawEightPointStar(canvas, width - 130f, height - 130f, 95f, watermarkPaint)

        // Double ornamental Islamic frame
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = borderColor
        }
        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = borderColor
            alpha = 190
        }
        canvas.drawRoundRect(RectF(34f, 34f, width - 34f, height - 34f), 28f, 28f, outerPaint)
        canvas.drawRoundRect(RectF(52f, 52f, width - 52f, height - 52f), 20f, 20f, innerPaint)

        // Top Surah badge
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 38f
            typeface = amiriTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$surahName • الآية ${ayah.ayah}", width / 2f, 132f, headerPaint)

        // Divider line under title
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2.5f
            alpha = 180
        }
        canvas.drawLine(width * 0.25f, 158f, width * 0.75f, 158f, divPaint)

        // Draw exact unmodified Quran verse centered
        canvas.save()
        val topOffset = ((height - staticLayout.height) / 2f).coerceAtLeast(210f)
        canvas.translate(95f, topOffset)
        staticLayout.draw(canvas)
        canvas.restore()

        // Footer attribution
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            alpha = 200
            textSize = 26f
            typeface = cairoTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("القرآن الكريم - مصحف المدينة النبوية • الصفحة ${ayah.page}", width / 2f, height - 88f, footerPaint)

        return bitmap
    }

    fun shareDesignedCard(
        context: Context,
        ayah: AyahRecord,
        surahName: String,
        cardTheme: ShareCardTheme
    ) {
        val bitmap = renderCardBitmap(context, ayah, surahName, cardTheme)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "ayah_${ayah.surah}_${ayah.ayah}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$surahName - آية ${ayah.ayah}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة بطاقة الآية"))
    }

    fun shareJsonFile(context: Context, fileName: String, jsonContent: String) {
        val dir = File(context.filesDir, "sync_exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(jsonContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة ملف المزامنة مع جهاز قريب"))
    }

    private fun drawEightPointStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val half = radius * 0.72f
        canvas.drawRect(cx - half, cy - half, cx + half, cy + half, paint)
        canvas.save()
        canvas.rotate(45f, cx, cy)
        canvas.drawRect(cx - half, cy - half, cx + half, cy + half, paint)
        canvas.restore()
        // Inner decorative circle
        val angleStep = Math.PI / 4
        for (i in 0 until 8) {
            val angle = i * angleStep
            val x = cx + (radius * 0.9f * cos(angle)).toFloat()
            val y = cy + (radius * 0.9f * sin(angle)).toFloat()
            canvas.drawCircle(x, y, 2.5f, paint)
        }
    }
}
