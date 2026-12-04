package com.dynatech2012.kamleonuserapp.diagnostics

import com.dynatech2012.kamleonuserapp.analytics.AppScreen
import com.dynatech2012.kamleonuserapp.analytics.Metric
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenNamesTest {
    private val destinations = File("src/main/res/navigation").listFiles().orEmpty().flatMap { graph ->
        Regex("""<fragment[^>]*?android:id="@\+id/(\w+)"""").findAll(graph.readText()).map { it.groupValues[1] }
    }.toSet()

    @Test fun everyDestinationOfTheGraphsHasAName() {
        assertTrue("graphs not found", destinations.size >= 10)
        destinations.forEach { assertNotEquals("$it has no name", it, screenNameOfDestination(it)) }
    }

    @Test fun analyticsAndNavigationAgree() {
        listOf(
            AppScreen.Home to "homeFragment",
            AppScreen.MyDataOverview to "analyticFragment",
            AppScreen.MetricDetail(Metric.HYDRATION) to "graphicsFragment",
            AppScreen.Account to "settingFragment",
        ).forEach { (screen, destination) ->
            assertEquals(screenNameOf(screen.section, screen.view), screenNameOfDestination(destination))
        }
        assertEquals("qr-scan", screenNameOf(AppScreen.QrScan.section, AppScreen.QrScan.view))
    }

    @Test fun theContainerOfTheTabsSaysNothing() = assertNull(screenNameOfDestination("tabFragment"))

    @Test fun anUnknownDestinationKeepsItsName() = assertEquals("newFragment", screenNameOfDestination("newFragment"))
}
