package com.zen.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.zen.launcher.launcher.LauncherActivity
import com.zen.launcher.updates.UpdateChecker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp")
class LauncherFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = RuntimeEnvironment.getApplication()
    private lateinit var scenario: ActivityScenario<LauncherActivity>

    @Before
    fun setUp() {
        UpdateChecker.checksOnLaunch = false
        app.installFakeApp("maps", "Maps")
        app.installFakeApp("social", "Social", ApplicationInfo.CATEGORY_SOCIAL)
        app.installFakeApp("notes", "Notes")
        app.getSharedPreferences("zen_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("onboarding_done", true)
            .putStringSet("allowed_packages", setOf("maps", "social"))
            .putString("allowed_package_order", "maps|social")
            .commit()
        start()
        waitFor("Maps")
    }

    @After
    fun tearDown() = scenario.close()

    private fun start() {
        scenario = ActivityScenario.launch(LauncherActivity::class.java)
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun openedPackage(): String? {
        compose.waitForIdle()
        return shadowOf(app).nextStartedActivity?.component?.packageName
    }

    private fun swipeUpOnHome() = compose.onRoot().performTouchInput { swipeUp() }

    /** Runs half a second by hand, for use while the clock does not advance by itself. */
    private fun step() = repeat(5) {
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
    }

    private fun startCountdown() {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Social").performClick()
        step()
        compose.onNodeWithText("opening in 3").assertExists()
    }

    private fun openSettings() {
        compose.onRoot().performTouchInput { longClick(center.copy(y = height * 0.7f)) }
        waitFor("Settings")
    }

    @Test
    fun `an app without a pause opens on the first tap`() {
        compose.onNodeWithText("Maps").performClick()
        assertEquals("maps", openedPackage())
        assertEquals(1, app.zen.store.stats.opens)
    }

    @Test
    fun `a paused app counts down and then opens by itself`() {
        startCountdown()
        assertNull(shadowOf(app).nextStartedActivity)
        compose.mainClock.advanceTimeBy(3_500)
        assertEquals("social", shadowOf(app).nextStartedActivity?.component?.packageName)
    }

    @Test
    fun `tapping elsewhere cancels the pause`() {
        startCountdown()
        compose.onRoot().performTouchInput {
            down(center.copy(y = height * 0.7f))
            up()
        }
        compose.mainClock.advanceTimeBy(5_000)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `leaving Zen cancels the pause`() {
        startCountdown()
        scenario.moveToState(Lifecycle.State.CREATED)
        compose.mainClock.advanceTimeBy(5_000)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `swiping up finds and opens an app that is not on the home screen`() {
        compose.onNodeWithText("Notes").assertDoesNotExist()
        swipeUpOnHome()
        waitFor("Notes")
        compose.onNode(hasText("Search apps")).performTextInput("not")
        compose.onNodeWithText("Maps").assertDoesNotExist()
        compose.onNodeWithText("Notes").performClick()
        assertEquals("notes", openedPackage())
    }

    @Test
    fun `Home and Back both leave settings`() {
        openSettings()
        compose.onNodeWithText("Opening pause").performClick()
        waitFor("Use opening pause")
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Settings")
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Maps")

        openSettings()
        scenario.onActivity {
            it.startActivityFromHome()
        }
        waitFor("Maps")
        compose.onNodeWithText("Settings").assertDoesNotExist()
    }

    // Typing a new name is not covered here: Robolectric never goes idle once a dialog shows a text field.
    @Test
    fun `long press can remove an app and home shows custom names`() {
        app.zen.store.rename("maps", "My Maps")
        waitFor("My Maps")
        compose.onNodeWithText("My Maps").performTouchInput { longClick() }
        compose.onNodeWithText("Remove from home").performClick()
        compose.waitForIdle()
        assertEquals(listOf("social"), app.zen.store.homeApps)
        compose.onNodeWithText("My Maps").assertDoesNotExist()
    }

    @Test
    fun `settings show the installed version and an update check`() {
        openSettings()
        compose.onNodeWithText("Installed: ${UpdateChecker.currentVersion}").assertExists()
        compose.onNodeWithText("Check for updates").assertExists()
    }

    @Test
    fun `apps are switched on and off with real switches`() {
        openSettings()
        compose.onNodeWithText("Home screen apps").performClick()
        waitFor("Notes")
        compose.onNodeWithText("Maps").assertIsOn()
        compose.onNodeWithText("Notes").assertIsOff().performClick()
        compose.waitForIdle()
        assertEquals(listOf("maps", "social", "notes"), app.zen.store.homeApps)
    }

    @Test
    fun `dragging the handle reorders the home screen`() {
        openSettings()
        compose.onNodeWithText("Home screen apps").performClick()
        waitFor("Notes")
        val row = compose.onNodeWithText("Maps").fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput {
            down(Offset(row.left - 20f, row.center.y))
            repeat(12) { moveBy(Offset(0f, 6f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("social", "maps"), app.zen.store.homeApps)
    }

    @Test
    fun `installing and removing apps updates the lists`() {
        shadowOf(app.packageManager).removeActivity(ComponentName("maps", "maps.Main"))
        app.zen.apps.refresh()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Maps").fetchSemanticsNodes().isEmpty() }
        app.installFakeApp("maps", "Maps")
        app.zen.apps.refresh()
        waitFor("Maps")
    }

    /** What the system does when Home is pressed and this singleTask activity already exists. */
    private fun LauncherActivity.startActivityFromHome() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val method = android.app.Activity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java)
        method.isAccessible = true
        method.invoke(this, home)
    }
}
