package com.zen.launcher

import android.content.Context
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.BlockedLog
import com.zen.launcher.data.BlockedNotification
import com.zen.launcher.data.ClockFormat
import com.zen.launcher.data.Palette
import com.zen.launcher.data.Pattern
import com.zen.launcher.data.ZenStore
import com.zen.launcher.data.ZenTheme
import com.zen.launcher.data.searchApps
import com.zen.launcher.data.shouldBlock
import com.zen.launcher.ui.colors
import com.zen.launcher.ui.moved
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ZenStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("zen_prefs", Context.MODE_PRIVATE)

    @Test
    fun `nothing is blocked until the user picks an app`() {
        assertEquals(emptySet<String>(), ZenStore(context).blockedApps)
    }

    @Test
    fun `settings from version 0_1 are kept, except the notification allowlist`() {
        prefs.edit()
            .putStringSet("allowed_packages", setOf("a", "b", "c"))
            .putString("allowed_package_order", "c|a|gone")
            .putStringSet("allowed_notif_packages", setOf("a"))
            .putString("bg_theme", "WARM_DOTS")
            .putBoolean("is_24_hour", false)
            .apply()

        val store = ZenStore(context)

        assertEquals(listOf("c", "a", "b"), store.homeApps)
        assertEquals(ZenTheme(Palette.WARM, Pattern.DOTS), store.theme)
        assertEquals(ClockFormat.H12, store.clockFormat)
        assertEquals(emptySet<String>(), store.blockedApps)
        assertFalse(prefs.contains("allowed_notif_packages"))
    }

    @Test
    fun `choices are still there after a restart`() {
        ZenStore(context).apply {
            saveHomeApps(listOf("b", "a"))
            setBlocked("a", true)
            rename("a", " Alpha ")
            setPaused("a", true)
            saveTheme(ZenTheme(Palette.CHARCOAL, Pattern.GRID))
            recordOpen()
        }

        val store = ZenStore(context)

        assertEquals(listOf("b", "a"), store.homeApps)
        assertEquals(setOf("a"), store.blockedApps)
        assertEquals("Alpha", store.nameOf(AppItem("A", "a")))
        assertTrue(store.isPaused(AppItem("A", "a")))
        assertEquals(ZenTheme(Palette.CHARCOAL, Pattern.GRID), store.theme)
        assertEquals(1, store.stats.opens)
    }

    @Test
    fun `counts start again on a new day`() {
        prefs.edit().putString("stats_day", "2020-01-01").putInt("stats_opens", 9).apply()
        val store = ZenStore(context)
        assertEquals(0, store.stats.opens)
        store.recordOpen()
        assertEquals(1, store.stats.opens)
    }

    @Test
    fun `distracting apps pause unless the user turns it off`() {
        val store = ZenStore(context)
        val social = AppItem("Social", "social", distracting = true)
        assertTrue(store.isPaused(social))
        assertFalse(store.isPaused(AppItem("Maps", "maps")))
        store.setPaused("social", false)
        assertFalse(store.isPaused(social))
    }

    @Test
    fun `a blank name restores the original`() {
        val store = ZenStore(context)
        store.rename("a", "Alpha")
        store.rename("a", "  ")
        assertEquals("A", store.nameOf(AppItem("A", "a")))
    }

    @Test
    fun `calls, alarms, ongoing and protected notifications are never blocked`() {
        fun block(pkg: String = "chat", category: String? = null, clearable: Boolean = true) =
            shouldBlock(pkg, category, clearable, setOf("chat", "sms"), setOf("sms"))

        assertTrue(block())
        assertTrue(block(category = "msg"))
        assertFalse(block(pkg = "other"))
        assertFalse(block(pkg = "sms"))
        assertFalse(block(category = "call"))
        assertFalse(block(category = "missed_call"))
        assertFalse(block(category = "alarm"))
        assertFalse(block(clearable = false))
    }

    @Test
    fun `the blocked list is saved, drops repeats and forgets after a week`() {
        val day = 24 * 60 * 60 * 1000L
        val now = 100 * day
        fun entry(key: String, text: String, time: Long) = BlockedNotification(key, "chat", "T", text, time)
        BlockedLog(context).apply {
            add(entry("old", "x", now - 8 * day))
            add(entry("1", "hello", now - 2))
            add(entry("1", "second", now - 1))
            add(entry("1", "hello", now))
        }

        val log = BlockedLog(context)
        assertEquals(listOf("hello", "second"), log.entries.map { it.text })
        log.removeOld(now + 8 * day)
        assertTrue(log.entries.isEmpty())
    }

    @Test
    fun `search uses custom names and puts prefix matches first`() {
        val apps = listOf(AppItem("Google Maps", "maps"), AppItem("Mail", "mail"), AppItem("X", "x"))
        val names = mapOf("x" to "Margins")
        val found = searchApps(apps, "ma") { names[it.packageName] ?: it.label }
        assertEquals(listOf("mail", "x", "maps"), found.map { it.packageName })
    }

    @Test
    fun `moving an item shifts the ones in between`() {
        assertEquals(listOf("b", "c", "a", "d"), listOf("a", "b", "c", "d").moved("a", "c"))
        assertEquals(listOf("c", "a", "b", "d"), listOf("a", "b", "c", "d").moved("c", "a"))
    }

    @Test
    fun `secondary text is readable on every colour`() {
        fun contrast(a: Color, b: Color): Float {
            val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
            return (hi + 0.05f) / (lo + 0.05f)
        }
        Palette.entries.map { it.colors() }.forEach {
            assertTrue(contrast(it.muted, it.bg) >= 4.5f)
            assertTrue(contrast(it.muted, it.surface) >= 4.5f)
        }
    }
}
