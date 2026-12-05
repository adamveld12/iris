package app.iris

/**
 * Per-stock facts that are not in its LUT: [speed] is the film speed (ISO); [negative] stocks (Vision3) show dirt on the film as
 * white on the print, reversal stocks as dark; [halation] is the RGB fraction of light reflected back off the film base into each
 * layer, spread over a Gaussian radius of [halationMm] mm (green layer; red is 1.4x, blue 0.7x).
 */
data class StockInfo(
    val speed: Int, val negative: Boolean = false,
    val halation: FloatArray = floatArrayOf(0.07f, 0.02f, 0.004f), val halationMm: Float = 0.04f
)

private val STOCKS = mapOf(
    "vision3_50d" to StockInfo(50, true, floatArrayOf(0.10f, 0.03f, 0.006f), 0.045f),
    "vision3_200t" to StockInfo(200, true, floatArrayOf(0.10f, 0.03f, 0.006f), 0.045f),
    "vision3_500t" to StockInfo(500, true, floatArrayOf(0.13f, 0.04f, 0.008f), 0.045f),
    "ektachrome_100d" to StockInfo(100),
    "tri_x" to StockInfo(400, halation = floatArrayOf(0.04f, 0.04f, 0.04f)),
    "kodachrome_inspired" to StockInfo(64)
)

/** Facts about a stock from its versioned id such as `vision3_500t@1`; unknown stocks count as ISO 100. */
fun stockInfo(id: String): StockInfo = STOCKS[id.substringBefore('@')] ?: StockInfo(100)

private fun stockVersion(id: String) = id.substringAfter('@', "0").toIntOrNull() ?: 0

/** The latest version of each stock from the versioned ids (`vision3_500t@1`, `vision3_500t@2`, ...), sorted by id. */
fun latestStocks(ids: List<String>): List<String> =
    ids.groupBy { it.substringBefore('@') }.values.map { versions -> versions.maxBy(::stockVersion) }.sorted()

private val NAMES = mapOf(
    "vision3_50d" to "Vision3 50D",
    "vision3_200t" to "Vision3 200T",
    "vision3_500t" to "Vision3 500T",
    "ektachrome_100d" to "Ektachrome 100D",
    "tri_x" to "Tri-X",
    "kodachrome_inspired" to "Kodachrome*"
)

/** Display name of a stock from its versioned id, without the version; the * marks "inspired by". Unknown stocks show their base id. */
fun stockName(id: String): String = id.substringBefore('@').let { NAMES[it] ?: it }
