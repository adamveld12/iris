package app.iris

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import java.time.LocalDate
import java.util.Locale

/** The two watermark lines: stock and format, then the live exposure and the date. */
fun watermarkLines(stockId: String, format: Format, exposure: Exposure, date: LocalDate): List<String> = listOf(
    "${stockName(stockId)} · ${format.label}".uppercase(Locale.ROOT),
    "ISO ${exposure.iso} · 1/${Math.round(1e9 / exposure.nanos)} · '${"%02d %02d %02d".format(date.year % 100, date.monthValue, date.dayOfMonth)}"
)

/** Rasterises text lines into a mask: white dots on transparent, the lines left-aligned, one [WATERMARK_LINE_PX] tall each. */
interface WatermarkRaster {
    fun raster(lines: List<String>): Bitmap
}

const val WATERMARK_LINE_PX = 48

/** Draws the lines with the design system's dot-matrix font. */
class DotWatermarkRaster(context: Context) : WatermarkRaster {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, app.iris.designsystem.R.font.doto)
        fontVariationSettings = "'wght' 700"
        color = android.graphics.Color.WHITE
        textSize = WATERMARK_LINE_PX * 0.8f
    }

    override fun raster(lines: List<String>): Bitmap {
        val width = lines.maxOf { paint.measureText(it) }.toInt() + 1
        return Bitmap.createBitmap(width, WATERMARK_LINE_PX * lines.size, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            lines.forEachIndexed { i, line -> canvas.drawText(line, 0f, WATERMARK_LINE_PX * (i + 0.78f), paint) }
        }
    }
}
