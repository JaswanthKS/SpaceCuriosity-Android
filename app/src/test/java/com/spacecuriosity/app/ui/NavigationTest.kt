package com.spacecuriosity.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Taps through the real app, offline, to the native pages and back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp-420dpi", application = android.app.Application::class)
class NavigationTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    // A closed port as the proxy keeps the test away from the live site.
    private val proxy = listOf("http", "https").flatMap { listOf("$it.proxyHost" to "127.0.0.1", "$it.proxyPort" to "9") }

    @Before fun goOffline() = proxy.forEach { (key, value) -> System.setProperty(key, value) }
    @After fun goOnline() = proxy.forEach { (key, _) -> System.clearProperty(key) }

    private fun back() = rule.onNodeWithContentDescription("Back").performClick()

    @Test fun nativePagesOpenAndGoBack() {
        rule.setContent { SpaceCuriosityTheme { SpaceRoot() } }

        rule.onNodeWithText("Statistics").performScrollTo().performClick()
        rule.onNodeWithText("Spaceflight statistics").assertIsDisplayed()
        back()

        rule.onNodeWithText("Track").performClick()
        rule.onNodeWithText("Space stations").performClick()
        rule.onNodeWithText("International Space Station").assertIsDisplayed()
        rule.onNodeWithText("Tiangong").performClick()
        rule.onNodeWithText("Explore in 3D").performClick()
        rule.onNodeWithText("Station modules").assertDoesNotExist()
        rule.onNodeWithText("Explore in 3D").assertIsDisplayed()
        back()
        rule.onNodeWithText("Mengtian").assertIsDisplayed()
        rule.onNodeWithText("ISS").performClick()
        rule.onNodeWithText("Live map").performClick()
        rule.onNodeWithText("Live stations").assertIsDisplayed()
        rule.onNodeWithText("Stations and crews").performClick()
        rule.onNodeWithText("Station modules").assertIsDisplayed()
        back()
        back()
        back()

        rule.onNodeWithText("Who is in space").performClick()
        rule.onNodeWithContentDescription("Open this page on SpaceCuriosity").assertIsDisplayed()
        back()
        rule.onNodeWithText("Spaceflight Statistics").performClick()
        rule.onNodeWithContentDescription("Open the full statistics on SpaceCuriosity").assertIsDisplayed()
        back()

        rule.onNodeWithText("Launches").performClick()
        rule.onNodeWithContentDescription("Spaceflight statistics").performClick()
        rule.onNodeWithContentDescription("Open the full statistics on SpaceCuriosity").assertIsDisplayed()
        back()

        rule.onNodeWithText("Explore").performClick()
        // Explore is longer than the screen, so each row is scrolled to first.
        val explore = rule.onAllNodes(hasScrollToNodeAction()).onFirst()
        listOf("Juno", "Sky Tonight", "Satellites", "Statistics").forEach {
            explore.performScrollToNode(hasText(it))
            rule.onNodeWithText(it).assertIsDisplayed()
        }
        explore.performScrollToNode(hasText("Explore in 3D"))

        rule.onNodeWithText("Explore in 3D").performClick()
        rule.onNodeWithText("Hubble").performClick()
        rule.onNodeWithText("Chandra").performClick()
        rule.onNodeWithText("James Webb").assertDoesNotExist()
        rule.onNodeWithText("Launches").assertDoesNotExist() // 3D views hide the tabs
        back()
        rule.onNodeWithText("Rovers").performClick()
        rule.onNodeWithText("Curiosity").assertIsDisplayed()
        back() // to every group again
        rule.onNodeWithText("James Webb").assertIsDisplayed()
        back()

        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("International Space Station").performScrollTo().performClick()
        rule.onNodeWithText("Explore in 3D").assertIsDisplayed()
        back()
        rule.onNodeWithText("International Space Station").assertIsDisplayed()
    }

    @Test fun aWidgetOpensItsPage() {
        rule.setContent { SpaceCuriosityTheme { SpaceRoot(widgetPage = "station3d\tiss\t") } }
        rule.onNodeWithText("Explore in 3D").assertIsDisplayed()
        back()
        rule.onNodeWithText("Explore in 3D").assertDoesNotExist()
    }
}
