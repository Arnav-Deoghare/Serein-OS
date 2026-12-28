package com.zen.launcher

import android.app.Notification
import android.app.Application
import android.os.Process
import android.service.notification.StatusBarNotification
import com.zen.launcher.services.NotificationFilterService
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NotificationFilterServiceTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val service = Robolectric.setupService(NotificationFilterService::class.java)

    private fun post(packageName: String, text: String, change: Notification.Builder.() -> Unit = {}) {
        val notification = Notification.Builder(app, "c")
            .setContentTitle("Title")
            .setContentText(text)
            .apply(change)
            .build()
        @Suppress("DEPRECATION")
        service.onNotificationPosted(
            StatusBarNotification(
                packageName, packageName, 1, null, 0, 0, 0, notification,
                Process.myUserHandle(), System.currentTimeMillis()
            )
        )
    }

    @Test
    fun `only chosen apps are dismissed and what they said is kept`() {
        app.zen.store.setBlocked("chat", true)

        post("bank", "Your code is 1234")
        post("chat", "Hello")
        post("chat", "Incoming call") { setCategory(Notification.CATEGORY_CALL) }
        post("chat", "Playing") { setOngoing(true) }

        assertEquals(listOf("Hello"), app.zen.blockedLog.entries.map { it.text })
        assertEquals(1, app.zen.store.stats.blocked)
    }

    @Test
    fun `a group summary is not listed twice, but is kept when it is all there is`() {
        app.zen.store.setBlocked("chat", true)
        post("chat", "2 new messages") { setGroup("g").setGroupSummary(true) }
        assertEquals(1, app.zen.blockedLog.entries.size)

        app.zen.blockedLog.clear()
        post("chat", "Hello") { setGroup("g") }
        post("chat", "1 new message") { setGroup("g").setGroupSummary(true) }
        assertEquals(listOf("Hello"), app.zen.blockedLog.entries.map { it.text })
    }
}
