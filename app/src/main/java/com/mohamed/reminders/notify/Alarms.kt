package com.mohamed.reminders.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mohamed.reminders.data.Item
import com.mohamed.reminders.data.SettingsStore
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

object Alarms {

    const val ACTION_ALARM = "com.mohamed.reminders.ALARM"
    const val EXTRA_KIND = "kind"
    const val EXTRA_ITEM_ID = "itemId"

    const val KIND_FIXED = "fixed"
    const val KIND_RANDOM = "random"
    const val KIND_SNOOZE = "snooze"

    private const val FIXED_BASE = 1_000
    private const val RANDOM_BASE = 500_000
    private const val SNOOZE_BASE = 700_000
    private const val RANDOM_SLOTS = 32

    fun fixedCode(itemId: Long): Int = FIXED_BASE + (itemId % 400_000L).toInt()

    private fun snoozeCode(itemId: Long): Int = SNOOZE_BASE + (itemId % 100_000L).toInt()

    private fun pending(context: Context, kind: String, itemId: Long, code: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_ITEM_ID, itemId)
        }
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return manager.canScheduleExactAlarms()
    }

    private fun setAlarm(context: Context, atMillis: Long, intent: PendingIntent) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val whenAt = if (atMillis <= now + 1_000L) now + 1_000L else atMillis
        try {
            if (canScheduleExact(context)) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenAt, intent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenAt, intent)
            }
        } catch (e: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenAt, intent)
        }
    }

    fun cancelFixed(context: Context, itemId: Long) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        manager.cancel(pending(context, KIND_FIXED, itemId, fixedCode(itemId)))
        manager.cancel(pending(context, KIND_SNOOZE, itemId, snoozeCode(itemId)))
    }

    fun scheduleFixed(context: Context, item: Item) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        manager.cancel(pending(context, KIND_FIXED, item.id, fixedCode(item.id)))
        if (item.archived) return
        val next = when (item.reminderType) {
            Item.REMINDER_INTERVAL ->
                System.currentTimeMillis() + item.intervalMinutes.coerceIn(1, 1440) * 60_000L
            Item.REMINDER_DAILY -> nextDaily(item.dailyHour, item.dailyMinute)
            else -> return
        }
        setAlarm(context, next, pending(context, KIND_FIXED, item.id, fixedCode(item.id)))
    }

    fun scheduleSnooze(context: Context, item: Item, atMillis: Long) {
        setAlarm(context, atMillis, pending(context, KIND_SNOOZE, item.id, snoozeCode(item.id)))
    }

    fun nextDaily(hour: Int, minute: Int): Long {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        var target = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now)) target = target.plusDays(1)
        return target.atZone(zone).toInstant().toEpochMilli()
    }

    fun cancelRandom(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        for (index in 0 until RANDOM_SLOTS) {
            manager.cancel(pending(context, KIND_RANDOM, 0L, RANDOM_BASE + index))
        }
    }

    fun planRandom(context: Context, settings: SettingsStore, hasItems: Boolean) {
        cancelRandom(context)
        val today = LocalDate.now().toString()
        if (settings.planDate != today) {
            settings.planDate = today
            settings.randomShown = 0
        }
        if (!hasItems) return
        val remaining = (settings.dailyCap - settings.randomShown).coerceAtLeast(0)
        if (remaining == 0) return
        val times = randomTimes(settings, remaining)
        times.forEachIndexed { index, at ->
            setAlarm(context, at, pending(context, KIND_RANDOM, 0L, RANDOM_BASE + index))
        }
    }

    fun ensureRandomPlan(context: Context, settings: SettingsStore, hasItems: Boolean) {
        val today = LocalDate.now().toString()
        if (settings.planDate != today || settings.randomShown >= settings.dailyCap) {
            planRandom(context, settings, hasItems)
        }
    }

    private fun randomTimes(settings: SettingsStore, count: Int): List<Long> {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        val dayStart = now.toLocalDate().atStartOfDay()
        val quietStartMinutes = settings.quietStartMinutes.coerceIn(0, 1439)
        val quietEndMinutes = settings.quietEndMinutes.coerceIn(0, 1439)

        val activeStart: LocalDateTime
        val activeEnd: LocalDateTime
        if (quietStartMinutes == quietEndMinutes) {
            activeStart = now.plusMinutes(1)
            activeEnd = now.plusDays(1)
        } else {
            val quietStart = dayStart.plusMinutes(quietStartMinutes.toLong())
            var quietEnd = dayStart.plusMinutes(quietEndMinutes.toLong())
            if (!quietEnd.isAfter(quietStart)) quietEnd = quietEnd.plusDays(1)
            activeStart = quietEnd
            activeEnd = quietStart.plusDays(1)
        }

        val from = if (now.isAfter(activeStart)) now.plusMinutes(6) else activeStart.plusMinutes(1)
        if (!from.isBefore(activeEnd)) return emptyList()
        val span = Duration.between(from, activeEnd).toMinutes()
        if (span <= 0) return emptyList()

        val picks = ArrayList<Long>(count)
        val seen = HashSet<Long>()
        var guard = 0
        while (picks.size < count && guard < 400) {
            guard++
            val at = from.plusMinutes(Random.nextLong(0, span)).atZone(zone).toInstant().toEpochMilli()
            if (seen.add(at)) picks.add(at)
        }
        picks.sort()
        return picks
    }
}
