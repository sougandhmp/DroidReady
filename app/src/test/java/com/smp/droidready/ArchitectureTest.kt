package com.smp.droidready

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps the Clean Architecture dependency rule: source files may only look inwards. */
class ArchitectureTest {
    private val root = File("src/main/java/com/smp/droidready")

    private fun forbidden(layer: String, banned: List<String>): List<String> {
        val files = File(root, layer).walk().filter { it.extension == "kt" }.toList()
        assertTrue("No sources found in $layer", files.isNotEmpty())
        return files.flatMap { file ->
            file.readLines()
                .filter { line -> line.startsWith("import ") && banned.any { line.startsWith("import $it") } }
                .map { "${file.name}: $it" }
        }
    }

    private val app = "com.smp.droidready."

    @Test
    fun domainDependsOnNoAndroidOrOuterLayer() = assertEquals(
        emptyList<String>(),
        forbidden(
            "domain",
            listOf("android.", "androidx.", "dagger.", "retrofit2.", "okhttp3.",
                "${app}data", "${app}presentation", "${app}di."),
        ),
    )

    @Test
    fun coreIsPlainKotlin() = assertEquals(
        emptyList<String>(),
        forbidden("core", listOf("android.", "androidx.", "${app}data", "${app}presentation")),
    )

    @Test
    fun presentationDoesNotUseDataDirectly() = assertEquals(
        emptyList<String>(),
        forbidden("presentation", listOf("${app}data", "androidx.room", "retrofit2.", "androidx.datastore")),
    )

    @Test
    fun dataDoesNotUsePresentation() = assertEquals(
        emptyList<String>(),
        forbidden("data", listOf("${app}presentation")),
    )
}
