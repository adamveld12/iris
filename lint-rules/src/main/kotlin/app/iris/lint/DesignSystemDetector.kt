package app.iris.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.skipParenthesizedExprDown

/** Keeps screens on the design system. Runs on :app only; :designsystem is where the raw APIs are allowed. */
class DesignSystemDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java, USimpleNameReferenceExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val method = node.resolve() ?: return
            val pkg = context.evaluator.getPackage(method)?.qualifiedName
            val name = unmangled(method)
            if (pkg == MATERIAL3 && name[0].isUpperCase()) {
                context.report(RAW_MATERIAL_COMPONENT, node, context.getLocation(node), "Use the design system `I` component instead of material3 `$name`")
            }
            if (pkg == GRAPHICS && name == "Color") {
                context.report(HARDCODED_COLOR, node, context.getLocation(node), "Use a `Iris.colors` token instead of a color literal")
            }
            if (name == "Text" && pkg == MATERIAL3 || name == "BasicText" && pkg == FOUNDATION_TEXT) {
                context.evaluator.computeArgumentMapping(node, method).forEach { (argument, parameter) ->
                    if (parameter.name in TEXT_STYLE_PARAMETERS) {
                        context.report(RAW_TEXT_STYLE, argument, context.getLocation(argument), "Use a `Iris.typography` style instead of `${parameter.name}`")
                    }
                }
            }
        }

        override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression) {
            val parent = node.uastParent as? UQualifiedReferenceExpression
            // Color.White does not resolve (its getter is name-mangled), so match the `Color` companion qualifier and the selector's name.
            val color = (parent?.selector as? USimpleNameReferenceExpression)?.identifier
            if ((node.resolve() as? PsiClass)?.qualifiedName == COLOR_COMPANION && color in PALETTE) {
                context.report(HARDCODED_COLOR, parent, context.getLocation(parent), "Use a `Iris.colors` token instead of `Color.$color`")
            }
            val method = node.resolve() as? PsiMethod ?: return
            if (method.name in DIMENSION_UNITS && context.evaluator.getPackage(method)?.qualifiedName == UNIT && isNonZeroLiteral(parent?.receiver)) {
                context.report(HARDCODED_DIMENSION, parent, context.getLocation(parent), "Use a `Iris.spacing`, `sizes` or `typography` token instead of a literal")
            }
        }
    }

    companion object {
        private const val MATERIAL3 = "androidx.compose.material3"
        private const val FOUNDATION_TEXT = "androidx.compose.foundation.text"
        private const val GRAPHICS = "androidx.compose.ui.graphics"
        private const val UNIT = "androidx.compose.ui.unit"
        private const val COLOR_COMPANION = "androidx.compose.ui.graphics.Color.Companion"
        private val TEXT_STYLE_PARAMETERS = setOf("fontSize", "style")
        private val DIMENSION_UNITS = setOf("getDp", "getSp")
        private val PALETTE = setOf("White", "Black", "Gray", "DarkGray", "LightGray", "Red", "Green", "Blue", "Yellow", "Cyan", "Magenta")

        /** `0.dp` and `0.sp` carry no design decision, so only other literals are reported. */
        private fun isNonZeroLiteral(receiver: UExpression?) =
            (receiver?.skipParenthesizedExprDown() as? ULiteralExpression)?.let { (it.value as? Number)?.toDouble() != 0.0 } == true

        /** Compose value-class parameters (Color, TextUnit) mangle function names, e.g. `Text--4IGK_g`. */
        private fun unmangled(method: PsiMethod) = method.name.substringBefore('-')

        private fun rule(id: String, summary: String) = Issue.create(
            id, summary, "$summary. Screens take their look from `:designsystem` so it stays in one place.",
            Category.CORRECTNESS, 5, Severity.ERROR, Implementation(DesignSystemDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )

        val RAW_MATERIAL_COMPONENT = rule("RawMaterialComponent", "material3 component used outside the design system")
        val HARDCODED_COLOR = rule("HardcodedColor", "Hard-coded color outside the design system tokens")
        val HARDCODED_DIMENSION = rule("HardcodedDimension", "Hard-coded dp or sp literal outside the design system tokens")
        val RAW_TEXT_STYLE = rule("RawTextStyle", "Text styled with fontSize or style outside the design system")
        val ALL = listOf(RAW_MATERIAL_COMPONENT, HARDCODED_COLOR, HARDCODED_DIMENSION, RAW_TEXT_STYLE)
    }
}
