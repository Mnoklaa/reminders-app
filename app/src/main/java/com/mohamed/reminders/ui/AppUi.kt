package com.mohamed.reminders.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mohamed.reminders.ReminderApp
import com.mohamed.reminders.data.Item
import com.mohamed.reminders.notify.Alarms
import com.mohamed.reminders.notify.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Home : Screen
    data object Archive : Screen
    data object Settings : Screen
    data class Editor(val itemId: Long) : Screen
}

@Composable
fun RemindersApp(app: ReminderApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { app.db.itemDao() }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    val active by dao.activeItems().collectAsState(initial = emptyList())
    val archived by dao.archivedItems().collectAsState(initial = emptyList())
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    BackHandler(enabled = screen !is Screen.Home) {
        screen = Screen.Home
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        withContext(Dispatchers.IO) {
            val items = dao.activeItemsNow()
            items.forEach { Alarms.scheduleFixed(context.applicationContext, it) }
            Alarms.ensureRandomPlan(context.applicationContext, app.settings, items.isNotEmpty())
        }
    }

    when (val current = screen) {
        Screen.Home -> HomeScreen(
            active = active,
            archivedCount = archived.size,
            onAdd = { screen = Screen.Editor(0L) },
            onOpen = { id -> screen = Screen.Editor(id) },
            onDone = { item ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        dao.archive(item.id)
                        Alarms.cancelFixed(context.applicationContext, item.id)
                        Notifications.cancel(context.applicationContext, item.id)
                    }
                }
            },
            onArchive = { screen = Screen.Archive },
            onSettings = { screen = Screen.Settings }
        )

        Screen.Archive -> ArchiveScreen(
            archived = archived,
            onRestore = { item ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        dao.unarchive(item.id)
                        val restored = dao.byId(item.id)
                        if (restored != null) Alarms.scheduleFixed(context.applicationContext, restored)
                    }
                }
            },
            onBack = { screen = Screen.Home }
        )

        Screen.Settings -> SettingsScreen(app = app, onBack = { screen = Screen.Home })

        is Screen.Editor -> EditorScreen(
            app = app,
            itemId = current.itemId,
            onBack = { screen = Screen.Home }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    active: List<Item>,
    archivedCount: Int,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onDone: (Item) -> Unit,
    onArchive: () -> Unit,
    onSettings: () -> Unit
) {
    val withReminder = active.count { it.reminderType != Item.REMINDER_NONE }
    val summary = when {
        active.isEmpty() -> "لسه مفيش حاجات محفوظة"
        withReminder == 0 -> active.size.toString() + " عناصر"
        else -> active.size.toString() + " عناصر · " + withReminder + " بتذكير"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تذكيراتي", fontWeight = FontWeight.Bold) },
                actions = { TextButton(onClick = onSettings) { Text("الإعدادات") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Button(
                onClick = onAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text("+ ضيف تذكير جديد", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            if (active.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "دوس الزر اللي فوق وزوّد أول حاجة عايز تفتكرها.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(active, key = { it.id }) { item ->
                        ItemRow(item = item, onOpen = { onOpen(item.id) }, onDone = { onDone(item) })
                    }
                }
            }

            TextButton(
                onClick = onArchive,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("الأرشيف (" + archivedCount + ")")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveScreen(archived: List<Item>, onRestore: (Item) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الأرشيف") },
                navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            if (archived.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("مفيش حاجة في الأرشيف", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(archived, key = { it.id }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayTitle.ifBlank { "بدون عنوان" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "خلصت منه",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onRestore(item) }) { Text("رجّع") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: Item, onOpen: () -> Unit, onDone: () -> Unit) {
    val detail = if (item.kind == Item.KIND_LINK && item.url.isNotBlank()) {
        "لينك · " + reminderLabel(item)
    } else {
        reminderLabel(item)
    }

    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = item.displayTitle.ifBlank { "بدون عنوان" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onOpen) { Text("تعديل") }
            TextButton(onClick = onDone) { Text("خلصت") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(app: ReminderApp, itemId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { app.db.itemDao() }
    var loaded by remember { mutableStateOf(itemId <= 0L) }
    var kind by remember { mutableStateOf(Item.KIND_NOTE) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var reminderType by remember { mutableStateOf(Item.REMINDER_NONE) }
    var interval by remember { mutableIntStateOf(10) }
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(0) }

    LaunchedEffect(itemId) {
        if (itemId > 0L) {
            val existing = withContext(Dispatchers.IO) { dao.byId(itemId) }
            if (existing != null) {
                kind = existing.kind
                title = existing.title
                body = existing.body
                url = existing.url
                reminderType = existing.reminderType
                interval = existing.intervalMinutes
                hour = existing.dailyHour
                minute = existing.dailyMinute
            }
            loaded = true
        }
    }

    val save = {
        val newTitle = title.trim()
        val newBody = body.trim()
        val newUrl = url.trim()
        if (newTitle.isEmpty() && newBody.isEmpty() && newUrl.isEmpty()) {
            onBack()
        } else {
            scope.launch {
                withContext(Dispatchers.IO) {
                    val existing = if (itemId > 0L) dao.byId(itemId) else null
                    val item = (existing ?: Item()).copy(
                        kind = kind,
                        title = newTitle,
                        body = newBody,
                        url = newUrl,
                        reminderType = reminderType,
                        intervalMinutes = interval.coerceIn(1, 1440),
                        dailyHour = hour.coerceIn(0, 23),
                        dailyMinute = minute.coerceIn(0, 59)
                    )
                    val saved = if (existing == null) {
                        val newId = dao.insert(item)
                        item.copy(id = newId)
                    } else {
                        dao.update(item)
                        item
                    }
                    Alarms.scheduleFixed(context.applicationContext, saved)
                    Alarms.ensureRandomPlan(context.applicationContext, app.settings, true)
                }
                onBack()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (itemId > 0L) "تعديل" else "تذكير جديد") },
                navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
            )
        }
    ) { padding ->
        if (!loaded) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("...")
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == Item.KIND_NOTE,
                        onClick = { kind = Item.KIND_NOTE },
                        label = { Text("نوتة") }
                    )
                    FilterChip(
                        selected = kind == Item.KIND_LINK,
                        onClick = { kind = Item.KIND_LINK },
                        label = { Text("لينك") }
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind == Item.KIND_LINK) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("اللينك") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("النوتة") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Text("التذكير", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = reminderType == Item.REMINDER_NONE,
                        onClick = { reminderType = Item.REMINDER_NONE },
                        label = { Text("بدون") }
                    )
                    FilterChip(
                        selected = reminderType == Item.REMINDER_INTERVAL,
                        onClick = { reminderType = Item.REMINDER_INTERVAL },
                        label = { Text("كل مدة") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = reminderType == Item.REMINDER_DAILY,
                        onClick = { reminderType = Item.REMINDER_DAILY },
                        label = { Text("كل يوم") }
                    )
                    FilterChip(
                        selected = reminderType == Item.REMINDER_RANDOM,
                        onClick = { reminderType = Item.REMINDER_RANDOM },
                        label = { Text("عشوائي") }
                    )
                }

                when (reminderType) {
                    Item.REMINDER_INTERVAL -> {
                        NumberStepper("كل كام دقيقة؟", interval, 1, 1440, 5) { interval = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = interval == 10, onClick = { interval = 10 }, label = { Text("١٠ دقايق") })
                            FilterChip(selected = interval == 30, onClick = { interval = 30 }, label = { Text("٣٠ دقيقة") })
                            FilterChip(selected = interval == 60, onClick = { interval = 60 }, label = { Text("ساعة") })
                        }
                    }
                    Item.REMINDER_DAILY -> {
                        NumberStepper("الساعة", hour, 0, 23, 1) { hour = it }
                        NumberStepper("الدقيقة", minute, 0, 59, 5) { minute = it }
                    }
                    Item.REMINDER_RANDOM -> {
                        Text(
                            text = "التطبيق هيفتكره لك في وقت مش متوقع، في حدود الحد اليومي وأوقات السكوت اللي في الإعدادات.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    else -> {
                        Text("من غير تذكير.", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("احفظ", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(app: ReminderApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { app.db.itemDao() }
    var cap by remember { mutableIntStateOf(app.settings.dailyCap) }
    var quietStart by remember { mutableIntStateOf(app.settings.quietStartMinutes) }
    var quietEnd by remember { mutableIntStateOf(app.settings.quietEndMinutes) }
    var exactAllowed by remember { mutableStateOf(Alarms.canScheduleExact(context)) }
    var notificationsAllowed by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted
    }

    val replan = {
        scope.launch {
            withContext(Dispatchers.IO) {
                Alarms.planRandom(context.applicationContext, app.settings, dao.activeItemsNow().isNotEmpty())
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات") },
                navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("التنبيهات العشوائية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberStepper("أقصى عدد في اليوم", cap, 3, 12, 1) {
                cap = it
                app.settings.dailyCap = it
                replan()
            }
            Text("من ٣ لـ ١٢، والافتراضي ٥.", style = MaterialTheme.typography.bodySmall)

            HorizontalDivider()

            Text("أوقات السكوت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberStepper("تبدأ الساعة", quietStart / 60, 0, 23, 1) {
                quietStart = it * 60 + (quietStart % 60)
                app.settings.quietStartMinutes = quietStart
                replan()
            }
            NumberStepper("تخلص الساعة", quietEnd / 60, 0, 23, 1) {
                quietEnd = it * 60 + (quietEnd % 60)
                app.settings.quietEndMinutes = quietEnd
                replan()
            }
            Text(
                text = "دلوقتي: من " + formatMinutes(quietStart) + " لـ " + formatMinutes(quietEnd) +
                    ". التذكيرات اللي انت ظبطتها بنفسك بتعدّي في وقت السكوت، العشوائية بس اللي بتقف.",
                style = MaterialTheme.typography.bodySmall
            )

            HorizontalDivider()

            Text("الأذونات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (notificationsAllowed) {
                Text("الإشعارات مسموحة.", style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) {
                    Text("اسمح بالإشعارات")
                }
            }

            if (exactAllowed) {
                Text("التنبيهات الدقيقة مسموحة.", style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 31) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + context.packageName)
                        )
                        context.startActivity(intent)
                    }
                }) {
                    Text("اسمح بالتنبيهات الدقيقة")
                }
                Text("من غير الإذن ده التنبيهات بتوصل متأخرة شوية.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { exactAllowed = Alarms.canScheduleExact(context) }) {
                    Text("تحققت من الإذن، اضغط هنا")
                }
            }
        }
    }
}

@Composable
private fun NumberStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    onChange: (Int) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { onChange((value - step).coerceAtLeast(min)) }) { Text("−") }
        Text(
            text = two(value),
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedButton(onClick = { onChange((value + step).coerceAtMost(max)) }) { Text("+") }
    }
}

private fun reminderLabel(item: Item): String = when (item.reminderType) {
    Item.REMINDER_INTERVAL -> "كل " + item.intervalMinutes + " دقيقة"
    Item.REMINDER_DAILY -> "كل يوم " + two(item.dailyHour) + ":" + two(item.dailyMinute)
    Item.REMINDER_RANDOM -> "عشوائي من وقت للتاني"
    else -> "من غير تذكير"
}

private fun formatMinutes(minutes: Int): String {
    val normalized = ((minutes % 1440) + 1440) % 1440
    return two(normalized / 60) + ":" + two(normalized % 60)
}

private fun two(value: Int): String = if (value < 10) "0" + value else value.toString()
