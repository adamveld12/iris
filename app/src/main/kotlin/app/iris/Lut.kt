package app.iris

import java.nio.ByteBuffer

/** A 3D LUT with [size]^3 RGB entries as bytes (red varies fastest). */
class Lut(val size: Int, val rgb: ByteBuffer)

/** Pure parser for the `.cube` format. */
fun parseCube(text: String): Lut {
    var size = 0
    val values = ArrayList<Float>()
    text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
        val parts = line.split(Regex("\\s+"))
        when {
            parts[0] == "LUT_3D_SIZE" -> size = parts[1].toInt()
            parts[0][0].let { it.isDigit() || it == '-' || it == '.' } -> parts.forEach { values.add(it.toFloat()) }
        }
    }
    require(size > 0 && values.size == size * size * size * 3) { "Bad .cube file" }
    val buf = ByteBuffer.allocateDirect(values.size)
    values.forEach { buf.put((it.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()) }
    buf.rewind()
    return Lut(size, buf)
}
