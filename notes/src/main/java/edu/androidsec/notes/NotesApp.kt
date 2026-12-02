package edu.androidsec.notes

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import edu.androidsec.notes.di.AppContainer
import edu.androidsec.notes.reminder.ReminderScheduler

class NotesApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        createReminderChannel()
        container.pendingDeletionManager.restorePendingDeletions()
    }

    private fun createReminderChannel() {
        val channel = NotificationChannel(
            ReminderScheduler.CHANNEL_ID,
            getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_reminders_description)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
val Context.appContainer: AppContainer
    get() = (applicationContext as NotesApp).container
