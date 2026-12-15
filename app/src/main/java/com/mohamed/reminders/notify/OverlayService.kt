package com.mohamed.reminders.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mohamed.reminders.R
import com.mohamed.reminders.ReminderApp
import com.mohamed.reminders.ui.Lang
import com.mohamed.reminders.ui.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val itemId = intent?.getLongExtra(EXTRA_ITEM_ID, -1L) ?: -1L
        startForegroundSafely()
        if (itemId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }
        val app = application as ReminderApp
        scope.launch {
            val item = app.db.itemDao().byId(itemId)
            withContext(Dispatchers.Main) {
                if (item == null || item.archived) {
                    stopSelf()
                } else {
                    val s = Strings(Lang.from(app.settings.languageCode()))
                    OverlayCard.show(
                        context = this@OverlayService,
                        item = item,
                        s = s,
                        onAction = { action ->
                            scope.launch {
                                when (action) {
                                    OverlayCard.ACTION_DONE, OverlayCard.ACTION_STOP -> {
                                        app.db.itemDao().archive(itemId)
                                        Alarms.cancelFixed(app, itemId)
                                        Notifications.cancel(app, itemId)
                                    }
                                    OverlayCard.ACTION_SNOOZE_3H -> {
                                        Alarms.scheduleSnooze(app, item, System.currentTimeMillis() + 3 * 60 * 60 * 1000L)
                                    }
                                    OverlayCard.ACTION_SNOOZE_MORNING -> {
                                        Alarms.scheduleSnooze(app, item, Alarms.nextDaily(8, 0))
                                    }
                                }
                                withContext(Dispatchers.Main) {
                                    OverlayCard.hide()
                                    stopSelf()
                                }
                            }
                        },
                        onClosed = {
                            OverlayCard.hide()
                            stopSelf()
                        },
                        autoHideMillis = if (item.isRecurring) 6_000L else 45_000L
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafely() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(CHANNEL_ID, "service", NotificationManager.IMPORTANCE_MIN)
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(FGS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(FGS_ID, notification)
            }
        } catch (e: Exception) {
            // if the system refuses the foreground service, the card still tries to show
        }
    }

    override fun onDestroy() {
        OverlayCard.hide()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "reminder_service"
        const val FGS_ID = 42
        const val EXTRA_ITEM_ID = "itemId"

        fun start(context: Context, itemId: Long) {
            val intent = Intent(context, OverlayService::class.java).putExtra(EXTRA_ITEM_ID, itemId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
