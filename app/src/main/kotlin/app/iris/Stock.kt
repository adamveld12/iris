package app.iris

/**
 * Per-stock facts that are not in its LUT: [speed] is the film speed (ISO); [monochrome] stocks bloom white instead of orange-red;
 * [negative] stocks (Vision3) show dirt on the film as white on the print, reversal stocks as dark.
 */
data class StockInfo(val speed: Int, val monochrome: Boolean = false, val negative: Boolean = false)

private val STOCKS = mapOf(
    "vision3_50d" to StockInfo(50, negative = true),
    "vision3_200t" to StockInfo(200, negative = true),
    "vision3_500t" to StockInfo(500, negative = true),
    "ektachrome_100d" to StockInfo(100),
    "tri_x" to StockInfo(400, true),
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
