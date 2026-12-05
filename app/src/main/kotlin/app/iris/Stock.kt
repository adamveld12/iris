package app.iris

/** Per-stock facts that are not in its LUT: [speed] is the film speed (ISO); [monochrome] stocks bloom white instead of orange-red. */
data class StockInfo(val speed: Int, val monochrome: Boolean = false)

private val STOCKS = mapOf(
    "vision3_50d" to StockInfo(50),
    "vision3_200t" to StockInfo(200),
    "vision3_500t" to StockInfo(500),
    "ektachrome_100d" to StockInfo(100),
    "tri_x" to StockInfo(400, true),
    "kodachrome_inspired" to StockInfo(64)
)

/** Facts about a stock from its versioned id such as `vision3_500t@1`; unknown stocks count as ISO 100. */
fun stockInfo(id: String): StockInfo = STOCKS[id.substringBefore('@')] ?: StockInfo(100)
