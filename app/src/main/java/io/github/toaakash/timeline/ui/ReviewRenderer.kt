package io.github.toaakash.timeline.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateFormat
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Mood
import io.github.toaakash.timeline.timeline.YearReview
import io.github.toaakash.timeline.timeline.pageBreaks
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Draws the year in review (F118). The page is a stack of blocks: the image has them all in one column,
 * and the PDF starts a new A4 page whenever the next block doesn't fit (F119).
 */
internal class ReviewRenderer(private val context: Context, private val images: ImageStore) {
    private class Block(val height: Int, val draw: (Canvas) -> Unit)

    private val locale = context.resources.configuration.locales[0]

    suspend fun toImage(review: YearReview): Bitmap = withContext(Dispatchers.Default) {
        val blocks = blocks(review)
        val bitmap = Bitmap.createBitmap(WIDTH, blocks.sumOf { it.height } + MARGIN * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAPER)
        canvas.translate(MARGIN.toFloat(), MARGIN.toFloat())
        blocks.forEach {
            it.draw(canvas)
            canvas.translate(0f, it.height.toFloat())
        }
        bitmap
    }

    suspend fun writePdf(review: YearReview, out: OutputStream) = withContext(Dispatchers.IO) {
        val blocks = blocks(review)
        val document = PdfDocument()
        try {
            pageBreaks(blocks.map { it.height }, PAGE_HEIGHT - MARGIN * 2).forEachIndexed { index, range ->
                // Points for A4, scaled so that the drawing can use the same sizes as the image.
                val page = document.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, index + 1).create())
                val canvas = page.canvas
                canvas.drawColor(PAPER)
                canvas.scale(A4_WIDTH.toFloat() / WIDTH, A4_WIDTH.toFloat() / WIDTH)
                canvas.translate(MARGIN.toFloat(), MARGIN.toFloat())
                range.forEach {
                    blocks[it].draw(canvas)
                    canvas.translate(0f, blocks[it].height.toFloat())
                }
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private suspend fun blocks(review: YearReview): List<Block> = buildList {
        add(text(context.getString(R.string.year_review_title, review.year), 96f, INK, bold = true, after = 8))
        add(
            text(
                context.getString(R.string.year_review_stats, review.cardCount, review.photoCount, review.journalDays),
                34f, MUTED, after = 48,
            ),
        )
        if (review.top.isNotEmpty()) {
            add(heading(R.string.year_review_top))
            review.top.forEach { add(moment(it)) }
        }
        val photos = review.photos.mapNotNull { images.load(it, PHOTO_EDGE) }
        if (photos.isNotEmpty()) {
            add(heading(R.string.year_review_photos))
            photos.chunked(PHOTOS_PER_ROW).forEach { add(photoRow(it)) }
        }
        if (review.moods.isNotEmpty()) {
            add(heading(R.string.year_review_moods))
            add(moodBar(review.moods))
            val counts = Mood.entries.filter { it in review.moods }.joinToString("    ") {
                "${it.emoji} " + context.getString(R.string.mood_count, context.getString(it.label), review.moods.getValue(it))
            }
            add(text(counts, 32f, INK, after = 40))
        }
        if (review.people.isNotEmpty()) {
            add(heading(R.string.year_review_people))
            val names = review.people.joinToString("    ") { (person, count) -> "${person.label()} ($count)" }
            add(text(names, 36f, INK, after = 24))
        }
    }

    private fun heading(id: Int) = text(context.getString(id), 40f, ACCENT, bold = true, after = 20)

    private fun layout(text: String, size: Float, color: Int, width: Int, bold: Boolean = false, maxLines: Int = 20): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun text(text: String, size: Float, color: Int, bold: Boolean = false, after: Int): Block {
        val layout = layout(text, size, color, INNER, bold)
        return Block(layout.height + after) { layout.draw(it) }
    }

    /** One of the top cards: a photo or its emoji, then the date, title and the start of the notes. */
    private suspend fun moment(card: Card): Block {
        val photo = card.previewImage?.let { images.load(it, PHOTO_EDGE) }
        val left = MOMENT_PHOTO + 32
        val width = INNER - left
        val lines = listOfNotNull(
            layout(dateText(card), 28f, MUTED, width, maxLines = 1),
            layout(card.title, 42f, INK, width, bold = true, maxLines = 2),
            card.notes?.let { layout(it, 30f, MUTED, width, maxLines = 3) },
        )
        val textHeight = lines.sumOf { it.height + 6 }
        val height = maxOf(MOMENT_PHOTO, textHeight)
        val emoji = layout(card.emoji ?: card.title.take(1).uppercase(locale), 84f, ACCENT, MOMENT_PHOTO, bold = true, maxLines = 1)
        return Block(height + 36) { canvas ->
            val frame = RectF(0f, 0f, MOMENT_PHOTO.toFloat(), MOMENT_PHOTO.toFloat())
            if (photo != null) {
                drawPhoto(canvas, photo, frame)
            } else {
                canvas.drawRoundRect(frame, CORNER, CORNER, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PANEL })
                canvas.save()
                canvas.translate((MOMENT_PHOTO - emoji.getLineWidth(0)) / 2f, (MOMENT_PHOTO - emoji.height) / 2f)
                emoji.draw(canvas)
                canvas.restore()
            }
            canvas.save()
            canvas.translate(left.toFloat(), (height - textHeight) / 2f)
            lines.forEach {
                it.draw(canvas)
                canvas.translate(0f, it.height + 6f)
            }
            canvas.restore()
        }
    }

    private fun photoRow(photos: List<Bitmap>): Block {
        val size = (INNER - GAP * (PHOTOS_PER_ROW - 1)) / PHOTOS_PER_ROW
        return Block(size + GAP) { canvas ->
            photos.forEachIndexed { index, photo ->
                val x = index * (size + GAP).toFloat()
                drawPhoto(canvas, photo, RectF(x, 0f, x + size, size.toFloat()))
            }
        }
    }

    /** Fills [frame] with the middle of [photo]. */
    private fun drawPhoto(canvas: Canvas, photo: Bitmap, frame: RectF) {
        val side = minOf(photo.width, photo.height)
        val x = (photo.width - side) / 2
        val y = (photo.height - side) / 2
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(frame, CORNER, CORNER, Path.Direction.CW) })
        canvas.drawBitmap(photo, Rect(x, y, x + side, y + side), frame, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    private fun moodBar(moods: Map<Mood, Int>): Block {
        val total = moods.values.sum().toFloat()
        return Block(48 + 20) { canvas ->
            var x = 0f
            Mood.entries.forEach { mood ->
                val width = INNER * (moods[mood] ?: 0) / total
                canvas.drawRect(x, 0f, x + width, 48f, Paint().apply { color = mood.color.toInt() })
                x += width
            }
        }
    }

    private fun dateText(card: Card): String {
        fun DatePoint.text(): String {
            val skeleton = when (precision) {
                DatePrecision.Year -> "yyyy"
                DatePrecision.Month -> "MMMyyyy"
                else -> "dMMMyyyy"
            }
            return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
        }
        return listOfNotNull(card.start.text(), card.end?.takeIf { card.isRange }?.text()).joinToString(" – ")
    }

    private companion object {
        const val WIDTH = 1080
        const val A4_WIDTH = 595
        const val A4_HEIGHT = 842
        const val PAGE_HEIGHT = WIDTH * A4_HEIGHT / A4_WIDTH
        const val MARGIN = 72
        const val INNER = WIDTH - MARGIN * 2
        const val GAP = 16
        const val CORNER = 24f
        const val MOMENT_PHOTO = 180
        const val PHOTOS_PER_ROW = 3
        const val PHOTO_EDGE = 400
        const val PAPER = 0xFF16203A.toInt()
        const val PANEL = 0xFF27345A.toInt()
        const val INK = 0xFFF4F6FB.toInt()
        const val MUTED = 0xFFB9C3D9.toInt()
        const val ACCENT = 0xFFFFC46B.toInt()
    }
}
