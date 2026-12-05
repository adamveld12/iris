package app.iris.designsystem.tokens

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.iris.designsystem.R

/** Doto, a dot-matrix face (OFL), for numbers and status read-outs. */
@OptIn(ExperimentalTextApi::class)
private val dot = FontFamily(Font(R.font.doto, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))))

private fun dotStyle(size: Int, line: Int) = TextStyle(fontFamily = dot, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp)

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/** Dot styles for numbers and status, plain sans for labels. Colors come from [IrisColors]. */
data class IrisTypography(
    val dotLarge: TextStyle = dotStyle(48, 56),
    val dotMedium: TextStyle = dotStyle(24, 28),
    val dotSmall: TextStyle = dotStyle(14, 18),
    val labelLarge: TextStyle = sans(16, 22, FontWeight.Medium),
    val labelMedium: TextStyle = sans(12, 16, FontWeight.Medium),
    val body: TextStyle = sans(14, 20),
)
