package com.mohamed.reminders.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mohamed.reminders.ReminderApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? ReminderApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val items = app.db.itemDao().activeItemsNow()
                items.forEach { Alarms.scheduleFixed(app, it) }
                Alarms.planRandom(app, app.settings, items.isNotEmpty())
            } finally {
                pendingResult.finish()
            }
        }
    }
}
