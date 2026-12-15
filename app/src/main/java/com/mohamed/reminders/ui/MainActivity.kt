package com.mohamed.reminders.ui

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mohamed.reminders.ReminderApp
import com.mohamed.reminders.notify.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ReminderApp
        Notifications.ensureChannel(this)

        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable) {
            intent?.getStringExtra("lang")?.let { app.settings.setLanguage(it) }
            if (intent?.getBooleanExtra("seed", false) == true) {
                CoroutineScope(Dispatchers.IO).launch { Seed.run(app) }
            }
            if (intent?.getBooleanExtra("notify", false) == true) {
                CoroutineScope(Dispatchers.IO).launch {
                    kotlinx.coroutines.delay(1500)
                    val first = app.db.itemDao().activeItemsNow().firstOrNull { it.isRecurring }
                        ?: app.db.itemDao().activeItemsNow().firstOrNull()
                    if (first != null) {
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            com.mohamed.reminders.notify.Notifications.show(this@MainActivity, first, false)
                        }
                    }
                }
            }
            if (intent?.getBooleanExtra("overlay", false) == true) {
                CoroutineScope(Dispatchers.IO).launch {
                    kotlinx.coroutines.delay(1500)
                    val first = app.db.itemDao().activeItemsNow().firstOrNull()
                    if (first != null) {
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            com.mohamed.reminders.notify.OverlayService.start(this@MainActivity, first.id)
                        }
                    }
                }
            }
        }

        setContent {
            val code by app.settings.language.collectAsState()
            val lang = Lang.from(code)
            RemindersTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (lang == Lang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    LocalStrings provides Strings(lang)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        RemindersApp(app)
                    }
                }
            }
        }
    }
}
