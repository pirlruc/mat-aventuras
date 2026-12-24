package pt.mataventuras.app.ui.parent

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream

/** Plain text on A4 pages. */
internal object PdfPages {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 40f
    private const val STEP = 18f

    /** Lines that fit one page. */
    val linesPerPage: Int = ((HEIGHT - 2 * MARGIN) / STEP).toInt()

    /** Writes every line. Long ones wrap, and a full page starts another. */
    fun write(
        lines: List<String>,
        output: OutputStream,
    ) {
        val paint = ink()
        val document = PdfDocument()
        try {
            pagesOf(lines) { paint.measureText(it) <= WIDTH - 2 * MARGIN }.forEachIndexed { index, page ->
                val sheet = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, index + 1).create())
                draw(sheet.canvas, page, paint)
                document.finishPage(sheet)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    /** [lines] wrapped so that each one [fits], in pages. */
    fun pagesOf(
        lines: List<String>,
        fits: (String) -> Boolean,
    ): List<List<String>> = lines.flatMap { wrap(it, fits) }.chunked(linesPerPage)

    private fun wrap(
        line: String,
        fits: (String) -> Boolean,
    ): List<String> {
        if (fits(line)) return listOf(line)
        val indent = line.takeWhile { it == ' ' }
        return line.trim().split(' ').fold(listOf(indent)) { done, word ->
            val longer = if (done.last().isBlank()) done.last() + word else "${done.last()} $word"
            if (fits(longer) || done.last().isBlank()) done.dropLast(1) + longer else done + (indent + word)
        }
    }

    private fun draw(
        canvas: Canvas,
        lines: List<String>,
        paint: Paint,
    ) = lines.forEachIndexed { index, line -> canvas.drawText(line, MARGIN, MARGIN + STEP * (index + 1), paint) }

    private fun ink(): Paint =
        Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isAntiAlias = true
        }
}
