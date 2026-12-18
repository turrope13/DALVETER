package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.safety.SafetyReminderScheduler

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafetyChannelSettingsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val scheduler = SafetyReminderScheduler(app)

    @Test fun channelOnlyBlockOpensExactSafetyChannel() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
        createMutedChannel()
        assertFalse(scheduler.notificationsAllowed())
        val intent = scheduler.reminderNotificationSettingsIntent()
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(SafetyReminderScheduler.CHANNEL_ID, intent.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertEquals(app.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }

    @Test fun runtimeDenialGoesToAppSettingsEvenWithMutedChannel() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
        createMutedChannel()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, scheduler.reminderNotificationSettingsIntent().action)
    }

    @Test fun appWideBlockTakesPriorityOverMutedChannel() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(false)
        createMutedChannel()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, scheduler.reminderNotificationSettingsIntent().action)
    }

    private fun createMutedChannel() {
        manager.createNotificationChannel(NotificationChannel(
            SafetyReminderScheduler.CHANNEL_ID, "Синтетический канал SAFETY", NotificationManager.IMPORTANCE_NONE
        ))
    }
}
