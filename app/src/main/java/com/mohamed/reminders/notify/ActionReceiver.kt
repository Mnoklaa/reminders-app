package com.mohamed.reminders.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mohamed.reminders.ReminderApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val itemId = intent.getLongExtra(Notifications.EXTRA_ITEM_ID, 0L)
        val app = context.applicationContext as? ReminderApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = app.db.itemDao()
                val item = dao.byId(itemId)
                when (action) {
                    Notifications.ACTION_CLOSE -> {
                        // just dismiss the notification
                    }
                    Notifications.ACTION_DONE, Notifications.ACTION_STOP -> {
                        dao.archive(itemId)
                        Alarms.cancelFixed(app, itemId)
                    }
                    Notifications.ACTION_SNOOZE_3H -> {
                        if (item != null) {
                            Alarms.scheduleSnooze(app, item, System.currentTimeMillis() + 3 * 60 * 60 * 1000L)
                        }
                    }
                    Notifications.ACTION_SNOOZE_MORNING -> {
                        if (item != null) {
                            Alarms.scheduleSnooze(app, item, Alarms.nextDaily(8, 0))
                        }
                    }
                }
            } finally {
                Notifications.cancel(app, itemId)
                pendingResult.finish()
            }
        }
    }
}
