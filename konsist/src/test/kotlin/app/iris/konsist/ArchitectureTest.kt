package app.iris.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withPackage
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

private const val DS = "app.iris.designsystem"
private val LEVELS = listOf("atoms", "molecules", "organisms")
private val designsystem = Konsist.scopeFromDirectory("designsystem/src/main")

class ArchitectureTest {
    @Test
    fun `every public composable in atoms, molecules and organisms has a preview`() {
        val previews = designsystem.functions().filter { it.hasAnnotationWithName("Preview") }
        designsystem.functions()
            .filter { it.hasPublicOrDefaultModifier && it.hasAnnotationWithName("Composable") && !it.hasAnnotationWithName("Preview") }
            .filter { f -> LEVELS.any { f.packagee?.name?.startsWith("$DS.$it") == true } }
            .assertTrue { f -> f.hasAnnotationWithName("PreviewedBy") || previews.any { it.text.contains("${f.name}(") } }
    }

    @Test
    fun `atoms do not depend on molecules or organisms`() = noImports("atoms", "molecules", "organisms")

    @Test
    fun `molecules do not depend on organisms`() = noImports("molecules", "organisms")

    /** Screens live in `app.iris.ui`, which the screen migration (PR 3) creates; until then this has nothing to check. */
    @Test
    fun `ui imports no material3`() {
        Konsist.scopeFromDirectory("app/src/main").files.withPackage("app.iris.ui..")
            .assertFalse { file -> file.imports.any { it.name.startsWith("androidx.compose.material3") } }
    }

    @Test
    fun `component names start with I and files sit in the package for their level`() {
        designsystem.files.filter { file -> LEVELS.any { file.path.contains("/$it/") } }.assertTrue { file ->
            val level = LEVELS.first { file.path.contains("/$it/") }
            file.packagee?.name == "$DS.$level" &&
                file.functions().filter { it.hasPublicOrDefaultModifier && it.hasAnnotationWithName("Composable") }.all { it.name.startsWith("I") }
        }
    }

    private fun noImports(level: String, vararg above: String) =
        designsystem.files.withPackage("$DS.$level..")
            .assertFalse { file -> file.imports.any { import -> above.any { import.name.startsWith("$DS.$it") } } }
}
