package com.mohamed.reminders

import android.app.Application
import com.mohamed.reminders.data.AppDatabase
import com.mohamed.reminders.data.SettingsStore
import com.mohamed.reminders.notify.Notifications

class ReminderApp : Application() {

    val db: AppDatabase by lazy { AppDatabase.get(this) }

    val settings: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Notifications.ensureChannel(this)
    }

    companion object {
        lateinit var instance: ReminderApp
            private set
    }
}
