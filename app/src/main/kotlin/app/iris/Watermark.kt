package app.iris

import java.time.LocalDate

/** The two watermark lines: stock and format, then live exposure and the date, e.g. `ISO 400 · 1/40 · '26 12 07`. */
fun watermarkLines(state: State, date: LocalDate = LocalDate.now()): List<String> =
    if (state.watermark) watermarkLines(state.stock, state.format, state.exposure, date) else emptyList()

fun watermarkLines(stockId: String, format: Format, exposure: Exposure, date: LocalDate): List<String> = listOf(
    "${stockName(stockId)} · ${format.label}".uppercase(),
    "ISO ${exposure.iso} · 1/${Math.round(1e9 / exposure.nanos)} · '%02d %02d %02d".format(date.year % 100, date.monthValue, date.dayOfMonth),
)

/** A single-channel mask, [width] x [height] pixels, 255 where the LCD is lit. */
class WatermarkMask(val width: Int, val height: Int, val pixels: ByteArray)

/** Mask pixels per LCD cell. */
private const val CELL_PX = 3
private const val GLYPH_W = 5
private const val GLYPH_H = 7
private const val PITCH_X = GLYPH_W + 1
private const val PITCH_Y = GLYPH_H + 2

/** Letters and symbols as 5x7 dot glyphs: 35 bits, top row first. Digits are seven-segment instead (see [SEGMENTS]). */
private val DOTS: Map<Char, Long> = (
    "A3a31fc631 B7a31f463e C3a308422e D7a318c63e E7e10f421f F7e10f4210 G3a30bc62f H4631fc631 I38842108e J1c4210a4c " +
    "K4654c5251 L42108421f M4775ac631 N47359c631 O3a318c62e P7a31f4210 Q3a318d64d R7a31f5251 S3e107043e T7c8421084 " +
    "U46318c62e V46318c544 W4631ad771 X462a22a31 Y462a21084 Z7c222221f -0000f8000 *009575480 /042222210 .000000004 " +
    "'108800000 ·000020000"
    ).split(' ').associate { it[0] to it.substring(1).toLong(16) }

/** Seven-segment digits: bits a (top), b, c, d (bottom), e, f, g (middle) from the least significant bit. */
private val SEGMENTS = intArrayOf(0x3f, 0x06, 0x5b, 0x4f, 0x66, 0x6d, 0x7d, 0x07, 0x7f, 0x6f)

/** Each segment's cells in the 5x7 glyph as x0, y0, x1, y1, in the bit order of [SEGMENTS]. */
private val SEGMENT_CELLS = arrayOf(
    intArrayOf(1, 0, 3, 0), intArrayOf(4, 1, 4, 2), intArrayOf(4, 4, 4, 5), intArrayOf(1, 6, 3, 6),
    intArrayOf(0, 4, 0, 5), intArrayOf(0, 1, 0, 2), intArrayOf(1, 3, 3, 3),
)

/** The lit cells (x, y) of [ch] in its 5x7 glyph. */
private fun glyph(ch: Char): List<Pair<Int, Int>> =
    if (ch in '0'..'9') SEGMENT_CELLS.filterIndexed { bit, _ -> SEGMENTS[ch - '0'] shr bit and 1 == 1 }
        .flatMap { (x0, y0, x1, y1) -> (x0..x1).flatMap { x -> (y0..y1).map { y -> x to y } } }
    else DOTS[ch]?.let { bits -> (0 until GLYPH_W * GLYPH_H).filter { bits shr (34 - it) and 1L == 1L }.map { it % GLYPH_W to it / GLYPH_W } }.orEmpty()

/** Size of the mask for [lines] in LCD cells (width, height). */
fun watermarkCells(lines: List<String>): Pair<Int, Int> = (lines.maxOf { it.length } * PITCH_X - 1) to (lines.size * PITCH_Y - 2)

/** Rasterises [lines] (A-Z, 0-9, space and - * / . ' ·) with [CELL_PX] pixels per LCD cell. */
fun watermarkMask(lines: List<String>): WatermarkMask {
    val (cw, ch) = watermarkCells(lines)
    val w = cw * CELL_PX
    val pixels = ByteArray(w * ch * CELL_PX)
    lines.forEachIndexed { row, line ->
        line.forEachIndexed { col, c ->
            for ((gx, gy) in glyph(c)) for (dy in 0 until CELL_PX) for (dx in 0 until CELL_PX)
                pixels[((row * PITCH_Y + gy) * CELL_PX + dy) * w + (col * PITCH_X + gx) * CELL_PX + dx] = -1
        }
    }
    return WatermarkMask(w, ch * CELL_PX, pixels)
}
