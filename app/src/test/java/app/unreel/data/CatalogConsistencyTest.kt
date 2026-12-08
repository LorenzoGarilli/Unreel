package app.unreel.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The package list lives in three places; this test fails if they drift apart. */
class CatalogConsistencyTest {
    private val catalog = AppCatalog.apps.flatMap { it.packages }.toSortedSet()
    private fun file(p: String) = listOf(File("src/main/$p"), File("app/src/main/$p")).first { it.exists() }.readText()

    @Test fun manifestQueriesMatchCatalog() {
        val queried = Regex("""<package android:name="([^"]+)"""").findAll(file("AndroidManifest.xml"))
            .map { it.groupValues[1] }.toSortedSet()
        assertEquals(catalog, queried)
    }

    @Test fun accessibilityConfigMatchesCatalog() {
        val names = Regex("""android:packageNames="([^"]+)"""").find(file("res/xml/accessibility_service_config.xml"))!!
            .groupValues[1].split(',').map { it.trim() }.toSortedSet()
        assertEquals(catalog, names)
    }
}
