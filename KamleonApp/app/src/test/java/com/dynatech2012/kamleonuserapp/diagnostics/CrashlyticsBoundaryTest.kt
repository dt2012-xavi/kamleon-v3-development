package com.dynatech2012.kamleonuserapp.diagnostics

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Everything sent to Crashlytics goes through Diagnostics, which keeps personal data out. */
class CrashlyticsBoundaryTest {
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" || it.extension == "java" }.toList()

    private fun filesMentioning(text: String) = sources.filter { text in it.readText() }.map { it.path }

    @Test fun onlyTheDiagnosticsPackageTalksToCrashlytics() {
        assertTrue("sources not found", sources.size > 50)
        assertEquals(emptyList<String>(), filesMentioning("FirebaseCrashlytics").filterNot { "/diagnostics/" in it })
    }

    @Test fun nobodyIsIdentifiedInTheReports() = assertEquals(emptyList<String>(), filesMentioning("setUserId"))
}
