package app.iris

/**
 * Per-stock facts that are not in its LUT: [speed] is the film speed (ISO); [negative] stocks (Vision3) show dirt on the film as
 * white on the print, reversal stocks as dark; [halation] is the RGB fraction of light reflected back off the film base into each
 * layer (fitted to the datasheet MTF below 30 cycles/mm where there is one; rem-jet stocks show none, so they get a faint 2%), spread over a Gaussian radius of [halationMm] mm (green layer; red is 1.4x, blue 0.7x). [grainUm] is the grain cell size on the
 * film in micrometres and [grainStops] the grain noise sigma in stops of exposure at mid-grey (starting estimates, except the datasheet stocks: see tools/lutgen/data/<stock>/NOTES.md); a [mono] stock has
 * one grain pattern for all three channels.
 */
data class StockInfo(
    val speed: Int, val negative: Boolean = false,
    val halation: FloatArray = floatArrayOf(0.07f, 0.02f, 0.004f), val halationMm: Float = 0.04f,
    val grainUm: Float = 8f, val grainStops: Float = 0.07f, val mono: Boolean = false,
    /** Balanced for tungsten light (T); otherwise for daylight (D). */
    val tungsten: Boolean = false
)

private val STOCKS = mapOf(
    "vision3_50d" to StockInfo(50, true, floatArrayOf(0.02f, 0.006f, 0.001f), 0.045f, 6f, 0.075f),
    "vision3_200t" to StockInfo(200, true, floatArrayOf(0.02f, 0.006f, 0.001f), 0.045f, 8f, 0.086f, tungsten = true),
    "vision3_250d" to StockInfo(250, true, floatArrayOf(0.02f, 0.006f, 0.001f), 0.045f, 8f, 0.079f),
    "vision3_500t" to StockInfo(500, true, floatArrayOf(0.02f, 0.006f, 0.001f), 0.045f, 10f, 0.086f, tungsten = true),
    "ektachrome_100d" to StockInfo(100, halation = floatArrayOf(0.21f, 0.12f, 0.10f), halationMm = 0.045f, grainUm = 7f, grainStops = 0.088f),
    "tri_x" to StockInfo(200, halation = floatArrayOf(0.12f, 0.12f, 0.12f), grainUm = 12f, grainStops = 0.03f, mono = true),
    "kodachrome_inspired" to StockInfo(64, halation = floatArrayOf(0.02f, 0.006f, 0.001f), grainUm = 5f, grainStops = 0.05f)
)

/** Facts about a stock from its versioned id such as `vision3_500t@1`; unknown stocks count as ISO 100. */
fun stockInfo(id: String): StockInfo = STOCKS[id.substringBefore('@')] ?: StockInfo(100)

private fun stockVersion(id: String) = id.substringAfter('@', "0").toIntOrNull() ?: 0

/** Dot-matrix detail line of a stock: ISO and T (tungsten) or D (daylight), e.g. `500 · T`; black-and-white stocks show the ISO only. */
fun stockDetail(id: String): String = stockInfo(id).let { if (it.mono) "${it.speed}" else "${it.speed} · ${if (it.tungsten) 'T' else 'D'}" }

/** The latest version of each stock from the versioned ids (`vision3_500t@1`, `vision3_500t@2`, ...), sorted by id. */
fun latestStocks(ids: List<String>): List<String> =
    ids.groupBy { it.substringBefore('@') }.values.map { versions -> versions.maxBy(::stockVersion) }.sorted()

private val NAMES = mapOf(
    "vision3_50d" to "Vision3 50D",
    "vision3_200t" to "Vision3 200T",
    "vision3_250d" to "Vision3 250D",
    "vision3_500t" to "Vision3 500T",
    "ektachrome_100d" to "Ektachrome 100D",
    "tri_x" to "Tri-X",
    "kodachrome_inspired" to "Kodachrome*"
)

/** Display name of a stock from its versioned id, without the version; the * marks "inspired by". Unknown stocks show their base id. */
fun stockName(id: String): String = id.substringBefore('@').let { NAMES[it] ?: it }

/** Colour and strength of the sprocket hole rim: orange on colour negative, white-grey on black and white, faint warm white on colour reversal. */
fun rimColour(stock: StockInfo): FloatArray = when {
    stock.negative -> floatArrayOf(0.9f, 0.405f, 0.09f)
    stock.mono -> floatArrayOf(0.85f, 0.85f, 0.85f)
    else -> floatArrayOf(0.5f, 0.46f, 0.4f)
}
