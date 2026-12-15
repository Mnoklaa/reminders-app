package com.mohamed.reminders.ui

import com.mohamed.reminders.ReminderApp
import com.mohamed.reminders.data.Item
import com.mohamed.reminders.notify.Alarms

object Seed {

    suspend fun run(app: ReminderApp) {
        val dao = app.db.itemDao()
        if (dao.activeItemsNow().isNotEmpty()) return
        val items = listOf(
            Item(title = "صلِّ على النبي ﷺ", kind = Item.KIND_NOTE, reminderType = Item.REMINDER_INTERVAL, intervalMinutes = 10),
            Item(title = "ورد القرآن", kind = Item.KIND_NOTE, reminderType = Item.REMINDER_DAILY, dailyHour = 7, dailyMinute = 0),
            Item(title = "سمع إنجليزي ١٠ دقايق", kind = Item.KIND_NOTE, reminderType = Item.REMINDER_DAILY, dailyHour = 20, dailyMinute = 0),
            Item(title = "مذاكرة", kind = Item.KIND_NOTE, reminderType = Item.REMINDER_RANDOM)
        )
        items.forEach { item ->
            val id = dao.insert(item)
            Alarms.scheduleFixed(app, item.copy(id = id))
        }
        Alarms.ensureRandomPlan(app, app.settings, true)
    }
}
