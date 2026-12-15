package com.mohamed.reminders.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mohamed.reminders.ReminderApp
import android.provider.Settings
import com.mohamed.reminders.data.Item
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(Alarms.EXTRA_KIND) ?: return
        val itemId = intent.getLongExtra(Alarms.EXTRA_ITEM_ID, 0L)
        val app = context.applicationContext as? ReminderApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (kind) {
                    Alarms.KIND_FIXED -> onFixed(app, itemId)
                    Alarms.KIND_RANDOM -> onRandom(app)
                    Alarms.KIND_SNOOZE -> onSnooze(app, itemId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showReminder(app: ReminderApp, item: Item, random: Boolean) {
        val useOverlay = item.isRecurring && Settings.canDrawOverlays(app)
        if (useOverlay) {
            OverlayService.start(app, item.id)
        } else {
            Notifications.show(app, item, random)
        }
    }

    private suspend fun onFixed(app: ReminderApp, itemId: Long) {
        val item = app.db.itemDao().byId(itemId) ?: return
        if (item.archived) {
            Alarms.cancelFixed(app, itemId)
            return
        }
        if (item.reminderType != Item.REMINDER_INTERVAL && item.reminderType != Item.REMINDER_DAILY) return
        showReminder(app, item, false)
        app.db.itemDao().update(item.copy(lastShownAt = System.currentTimeMillis()))
        Alarms.scheduleFixed(app, item)
    }

    private suspend fun onSnooze(app: ReminderApp, itemId: Long) {
        val item = app.db.itemDao().byId(itemId) ?: return
        if (item.archived) return
        showReminder(app, item, false)
    }

    private suspend fun onRandom(app: ReminderApp) {
        val settings = app.settings
        val today = LocalDate.now().toString()
        if (settings.planDate != today) {
            settings.planDate = today
            settings.randomShown = 0
        }
        if (settings.randomShown >= settings.dailyCap) return
        val items = app.db.itemDao().activeItemsNow()
        if (items.isEmpty()) return
        val pool = if (items.size > 1) items.filter { it.id != settings.lastRandomItemId } else items
        val candidates = if (pool.isEmpty()) items else pool
        val item = candidates[Random.nextInt(candidates.size)]
        showReminder(app, item, true)
        settings.randomShown = settings.randomShown + 1
        settings.lastRandomItemId = item.id
        app.db.itemDao().update(item.copy(lastShownAt = System.currentTimeMillis()))
    }
}
