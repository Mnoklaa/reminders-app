package com.mohamed.reminders.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mohamed.reminders.R
import com.mohamed.reminders.data.Item
import com.mohamed.reminders.ui.MainActivity

object Notifications {

    const val CHANNEL_ID = "reminders"
    const val ACTION_DONE = "com.mohamed.reminders.DONE"
    const val ACTION_SNOOZE_3H = "com.mohamed.reminders.SNOOZE_3H"
    const val ACTION_SNOOZE_MORNING = "com.mohamed.reminders.SNOOZE_MORNING"
    const val EXTRA_ITEM_ID = "itemId"

    fun notificationId(itemId: Long): Int = 1_000 + (itemId % 100_000L).toInt()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, "التذكيرات", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "تنبيهات العناصر والتذكيرات"
        channel.enableVibration(true)
        manager.createNotificationChannel(channel)
    }

    fun show(context: Context, item: Item, title: String) {
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId(item.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = when {
            item.kind == Item.KIND_LINK && item.url.isNotBlank() -> item.url
            item.body.isNotBlank() -> item.body
            else -> "افتح التطبيق تشوف العنصر"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentIntent)
            .addAction(0, "بعد ٣ ساعات", actionIntent(context, item.id, ACTION_SNOOZE_3H, 1))
            .addAction(0, "بكرة الصبح", actionIntent(context, item.id, ACTION_SNOOZE_MORNING, 2))
            .addAction(0, "خلصت", actionIntent(context, item.id, ACTION_DONE, 3))

        try {
            NotificationManagerCompat.from(context).notify(notificationId(item.id), builder.build())
        } catch (e: SecurityException) {
            // notification permission not granted
        }
    }

    private fun actionIntent(context: Context, itemId: Long, action: String, slot: Int): PendingIntent {
        val intent = Intent(context, ActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ITEM_ID, itemId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId(itemId) * 10 + slot,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancel(context: Context, itemId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(itemId))
    }
}
