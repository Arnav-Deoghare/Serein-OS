package com.zen.launcher

import android.app.Application
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import com.zen.launcher.launcher.LauncherActivity
import com.zen.launcher.updates.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp")
class FirstRunTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = RuntimeEnvironment.getApplication()

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `setup picks home apps, blocks nothing by itself and ends on the home screen`() {
        UpdateChecker.checksOnLaunch = false
        app.installFakeApp("notes", "Notes")
        ActivityScenario.launch(LauncherActivity::class.java).use {
            waitFor("Notes")
            compose.onNodeWithText("Notes").assertIsOff().performClick()
            compose.onNodeWithText("next").performClick()
            waitFor("Quiet the noise")
            compose.onNodeWithText("Notes").assertIsOff()
            compose.onNodeWithText("next").performClick()
            waitFor("Make it home")
            compose.onNodeWithText("finish").performClick()
            waitFor("all apps")
            compose.onNodeWithText("Notes").assertExists()
        }
        assertTrue(app.zen.store.onboardingDone)
        assertTrue("notes" in app.zen.store.homeApps)
        assertEquals(emptySet<String>(), app.zen.store.blockedApps)
    }
}
