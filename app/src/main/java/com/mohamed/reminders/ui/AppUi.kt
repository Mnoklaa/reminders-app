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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    data object Settings : Screen
    data class Editor(val itemId: Long) : Screen
}

@Composable
fun RemindersApp(app: ReminderApp) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { app.db.itemDao() }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var tab by remember { mutableIntStateOf(0) }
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

    val addPreset: (String, String, Int, Int, Int) -> Unit = { title, type, interval, hour, minute ->
        scope.launch {
            withContext(Dispatchers.IO) {
                val item = Item(
                    title = title,
                    kind = Item.KIND_NOTE,
                    reminderType = type,
                    type = Item.typeFor(type),
                    intervalMinutes = interval,
                    dailyHour = hour,
                    dailyMinute = minute
                )
                val id = dao.insert(item)
                Alarms.scheduleFixed(context.applicationContext, item.copy(id = id))
                Alarms.ensureRandomPlan(context.applicationContext, app.settings, true)
            }
        }
    }

    when (val current = screen) {
        Screen.Home -> HomeScreen(
            active = active,
            archived = archived,
            tab = tab,
            onTab = { tab = it },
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
            onRestore = { item ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        dao.unarchive(item.id)
                        val restored = dao.byId(item.id)
                        if (restored != null) Alarms.scheduleFixed(context.applicationContext, restored)
                    }
                }
            },
            onPreset = addPreset,
            onSettings = { screen = Screen.Settings },
            onToggleLanguage = {
                app.settings.setLanguage(if (s.lang == Lang.AR) Lang.EN.code else Lang.AR.code)
            }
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
    archived: List<Item>,
    tab: Int,
    onTab: (Int) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onDone: (Item) -> Unit,
    onRestore: (Item) -> Unit,
    onPreset: (String, String, Int, Int, Int) -> Unit,
    onSettings: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val s = LocalStrings.current
    val withReminder = active.filter { it.reminderType != Item.REMINDER_NONE }
    val list = when (tab) {
        1 -> withReminder
        2 -> archived
        else -> active
    }
    val total = active.size + archived.size

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = s["app_name"],
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = s.date(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onToggleLanguage) {
                        Text(
                            text = if (s.lang == Lang.AR) "EN" else "ع",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onSettings) { Text(s["settings"]) }
                }
            )
        },
        floatingActionButton = {
            if (tab == 1) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text("+", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            SegmentedTabs(
                selected = tab,
                labels = listOf(s["tab_all"], s["tab_reminders"], s["tab_archive"]),
                onSelect = onTab
            )

            Spacer(Modifier.height(14.dp))

            when {
                tab == 2 -> ArchiveList(archived = archived, onRestore = onRestore)

                tab == 1 && list.isEmpty() -> EmptyState(onAdd = onAdd, onPreset = onPreset)

                tab == 0 && list.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s["all_empty"],
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    Text(
                        text = list.size.toString() + " " + s["items_count"] + " · " +
                            withReminder.size + " " + s["with_reminder"] + " · " +
                            s["done_of"] + " " + archived.size + " " + s["of"] + " " + total,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { item ->
                            ItemRow(item = item, onOpen = { onOpen(item.id) }, onDone = { onDone(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabs(selected: Int, labels: List<String>, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    onAdd: () -> Unit,
    onPreset: (String, String, Int, Int, Int) -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text("🔔", fontSize = 36.sp)
        }

        Text(
            text = s["empty_title"],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = s["empty_body"],
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = onAdd,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(s["add_first"], style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = s["suggestions"],
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        val suggestions = listOf(
            s["sug_salawat"] to Triple(Item.REMINDER_INTERVAL, 10, 0),
            s["sug_quran"] to Triple(Item.REMINDER_DAILY, 7, 0),
            s["sug_english"] to Triple(Item.REMINDER_DAILY, 20, 0),
            s["sug_study"] to Triple(Item.REMINDER_RANDOM, 0, 0)
        )

        suggestions.forEach { entry ->
            OutlinedButton(
                onClick = {
                    val title = entry.first.substringBefore("·").trim()
                    val config = entry.second
                    onPreset(title, config.first, config.second, config.third, 0)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(entry.first, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ArchiveList(archived: List<Item>, onRestore: (Item) -> Unit) {
    val s = LocalStrings.current
    if (archived.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(s["archive_empty"], color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(archived, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.displayTitle.ifBlank { s["untitled"] },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = s["archived_note"],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onRestore(item) }) { Text(s["restore"]) }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: Item, onOpen: () -> Unit, onDone: () -> Unit) {
    val s = LocalStrings.current
    val label = reminderLabel(item, s)
    val detail = if (item.kind == Item.KIND_LINK && item.url.isNotBlank()) s["link_prefix"] + label else label

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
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
                    text = item.displayTitle.ifBlank { s["untitled"] },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail + " · " + (if (item.isRecurring) s["type_recurring"] else s["type_task"]),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onDone) {
                Text(if (item.isRecurring) s["stop"] else s["done"])
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(app: ReminderApp, itemId: Long, onBack: () -> Unit) {
    val s = LocalStrings.current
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
                        type = Item.typeFor(reminderType),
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(if (itemId > 0L) s["edit_reminder"] else s["new_reminder"]) },
                navigationIcon = { TextButton(onClick = onBack) { Text(s["back"]) } }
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
                        label = { Text(s["kind_note"]) }
                    )
                    FilterChip(
                        selected = kind == Item.KIND_LINK,
                        onClick = { kind = Item.KIND_LINK },
                        label = { Text(s["kind_link"]) }
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s["f_title"]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind == Item.KIND_LINK) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(s["f_url"]) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(s["f_note"]) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Text(s["reminder"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = reminderType == Item.REMINDER_NONE,
                        onClick = { reminderType = Item.REMINDER_NONE },
                        label = { Text(s["r_none"]) }
                    )
                    FilterChip(
                        selected = reminderType == Item.REMINDER_INTERVAL,
                        onClick = { reminderType = Item.REMINDER_INTERVAL },
                        label = { Text(s["r_interval"]) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = reminderType == Item.REMINDER_DAILY,
                        onClick = { reminderType = Item.REMINDER_DAILY },
                        label = { Text(s["r_daily"]) }
                    )
                    FilterChip(
                        selected = reminderType == Item.REMINDER_RANDOM,
                        onClick = { reminderType = Item.REMINDER_RANDOM },
                        label = { Text(s["r_random"]) }
                    )
                }

                when (reminderType) {
                    Item.REMINDER_INTERVAL -> {
                        NumberStepper(s["interval_q"], interval, 1, 1440, 5) { interval = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = interval == 10, onClick = { interval = 10 }, label = { Text(s["hint_10"]) })
                            FilterChip(selected = interval == 30, onClick = { interval = 30 }, label = { Text(s["hint_30"]) })
                            FilterChip(selected = interval == 60, onClick = { interval = 60 }, label = { Text(s["hint_60"]) })
                        }
                    }
                    Item.REMINDER_DAILY -> {
                        NumberStepper(s["hour"], hour, 0, 23, 1) { hour = it }
                        NumberStepper(s["minute"], minute, 0, 59, 5) { minute = it }
                    }
                    Item.REMINDER_RANDOM -> {
                        Text(s["random_hint"], style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        Text(s["no_reminder"], style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(s["save"], style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(app: ReminderApp, onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { app.db.itemDao() }
    var cap by remember { mutableIntStateOf(app.settings.dailyCap) }
    var quietStart by remember { mutableIntStateOf(app.settings.quietStartMinutes) }
    var quietEnd by remember { mutableIntStateOf(app.settings.quietEndMinutes) }
    var exactAllowed by remember { mutableStateOf(Alarms.canScheduleExact(context)) }
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(s["settings"]) },
                navigationIcon = { TextButton(onClick = onBack) { Text(s["back"]) } }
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
            Text(s["language"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = s.lang == Lang.AR,
                    onClick = { app.settings.setLanguage(Lang.AR.code) },
                    label = { Text(s["arabic"]) }
                )
                FilterChip(
                    selected = s.lang == Lang.EN,
                    onClick = { app.settings.setLanguage(Lang.EN.code) },
                    label = { Text(s["english"]) }
                )
            }

            HorizontalDivider()

            Text(s["overlay_section"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (overlayAllowed) {
                Text(s["overlay_on"], style = MaterialTheme.typography.bodySmall)
            } else {
                Text(s["overlay_off"], style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 23) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + context.packageName)
                        )
                        context.startActivity(intent)
                    }
                }) {
                    Text(s["allow_overlay"])
                }
                TextButton(onClick = { overlayAllowed = Settings.canDrawOverlays(context) }) {
                    Text(s["check_again"])
                }
            }

            HorizontalDivider()

            Text(s["random_section"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberStepper(s["daily_cap"], cap, 3, 12, 1) {
                cap = it
                app.settings.dailyCap = it
                replan()
            }
            Text(s["daily_cap_hint"], style = MaterialTheme.typography.bodySmall)

            HorizontalDivider()

            Text(s["quiet"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberStepper(s["quiet_start"], quietStart / 60, 0, 23, 1) {
                quietStart = it * 60 + (quietStart % 60)
                app.settings.quietStartMinutes = quietStart
                replan()
            }
            NumberStepper(s["quiet_end"], quietEnd / 60, 0, 23, 1) {
                quietEnd = it * 60 + (quietEnd % 60)
                app.settings.quietEndMinutes = quietEnd
                replan()
            }
            Text(
                text = s["quiet_from"] + " " + formatMinutes(quietStart) + " " + s["quiet_to"] + " " + formatMinutes(quietEnd) +
                    ". " + s["quiet_hint"],
                style = MaterialTheme.typography.bodySmall
            )

            HorizontalDivider()

            Text(s["permissions"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (notificationsAllowed) {
                Text(s["notif_ok"], style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) {
                    Text(s["allow_notif"])
                }
            }

            if (exactAllowed) {
                Text(s["exact_ok"], style = MaterialTheme.typography.bodySmall)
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
                    Text(s["allow_exact"])
                }
                Text(s["exact_hint"], style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { exactAllowed = Alarms.canScheduleExact(context) }) {
                    Text(s["recheck"])
                }
            }

            Spacer(Modifier.height(24.dp))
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

private fun reminderLabel(item: Item, s: Strings): String = when (item.reminderType) {
    Item.REMINDER_INTERVAL -> s["every_n_min"] + " " + item.intervalMinutes + " " + s["minute_unit"]
    Item.REMINDER_DAILY -> s["daily_at"] + " " + s.clock(item.dailyHour, item.dailyMinute)
    Item.REMINDER_RANDOM -> s["random_label"]
    else -> s["no_reminder"]
}

private fun formatMinutes(minutes: Int): String {
    val normalized = ((minutes % 1440) + 1440) % 1440
    return two(normalized / 60) + ":" + two(normalized % 60)
}

private fun two(value: Int): String = if (value < 10) "0" + value else value.toString()
