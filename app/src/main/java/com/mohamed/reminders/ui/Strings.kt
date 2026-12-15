package com.mohamed.reminders.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Lang(val code: String) {
    AR("ar"),
    EN("en");

    companion object {
        fun from(code: String?): Lang = if (code == EN.code) EN else AR
    }
}

class Strings(val lang: Lang) {

    private val ar = mapOf(
        "app_name" to "تذكيراتي",
        "tab_all" to "الكل",
        "tab_reminders" to "بتذكير",
        "all_empty" to "مفيش عناصر لسه. زود من تبويب «بتذكير».",
        "tab_archive" to "الأرشيف",
        "empty_title" to "ابدأ بأول تذكير",
        "empty_body" to "أي حاجة عايز تفتكرها، نوتة أو لينك، وفكّرني بيها في الوقت اللي تحبه.",
        "add_first" to "+ زود أول تذكير",
        "add_new" to "+ تذكير جديد",
        "suggestions" to "جرّب واحدة من دول",
        "sug_salawat" to "صلِّ على النبي ﷺ · كل ١٠ دقايق",
        "sug_quran" to "ورد القرآن · كل يوم ٧ الصبح",
        "sug_english" to "سمع إنجليزي ١٠ دقايق · كل يوم ٨ بالليل",
        "sug_study" to "مذاكرة · من وقت للتاني",
        "items_count" to "عناصر",
        "with_reminder" to "بتذكير",
        "done_of" to "خلصت",
        "of" to "من",
        "done" to "خلصت",
        "edit" to "تعديل",
        "restore" to "رجّع",
        "back" to "رجوع",
        "settings" to "الإعدادات",
        "save" to "احفظ",
        "new_reminder" to "تذكير جديد",
        "edit_reminder" to "تعديل تذكير",
        "f_title" to "العنوان",
        "f_note" to "النوتة",
        "f_url" to "اللينك",
        "kind_note" to "نوتة",
        "kind_link" to "لينك",
        "reminder" to "التذكير",
        "r_none" to "بدون",
        "r_interval" to "كل مدة",
        "r_daily" to "كل يوم",
        "r_random" to "عشوائي",
        "interval_q" to "كل كام دقيقة؟",
        "hint_10" to "١٠ دقايق",
        "hint_30" to "٣٠ دقيقة",
        "hint_60" to "ساعة",
        "hour" to "الساعة",
        "minute" to "الدقيقة",
        "random_hint" to "التطبيق هيفتكره لك في وقت مش متوقع، في حدود الحد اليومي وأوقات السكوت.",
        "no_reminder" to "من غير تذكير.",
        "every_n_min" to "كل",
        "minute_unit" to "دقيقة",
        "daily_at" to "كل يوم",
        "random_label" to "عشوائي من وقت للتاني",
        "link_prefix" to "لينك · ",
        "archive_empty" to "مفيش حاجة في الأرشيف",
        "archived_note" to "خلصت منه",
        "daily_cap" to "أقصى عدد في اليوم",
        "daily_cap_hint" to "من ٣ لـ ١٢، والافتراضي ٥.",
        "quiet" to "أوقات السكوت",
        "quiet_start" to "تبدأ الساعة",
        "quiet_end" to "تخلص الساعة",
        "quiet_from" to "من",
        "quiet_to" to "لـ",
        "quiet_hint" to "التذكيرات اللي انت ظبطتها بتعدّي في وقت السكوت، العشوائية بس اللي بتقف.",
        "permissions" to "الأذونات",
        "notif_ok" to "الإشعارات مسموحة.",
        "allow_notif" to "اسمح بالإشعارات",
        "exact_ok" to "التنبيهات الدقيقة مسموحة.",
        "allow_exact" to "اسمح بالتنبيهات الدقيقة",
        "exact_hint" to "من غير الإذن ده التنبيهات بتوصل متأخرة شوية.",
        "recheck" to "تحققت من الإذن، اضغط هنا",
        "language" to "اللغة",
        "arabic" to "عربي",
        "english" to "English",
        "untitled" to "بدون عنوان",
        "notif_fixed" to "تذكير",
        "notif_random" to "افتكرت حاجة؟",
        "action_snooze_3h" to "بعد ٣ ساعات",
        "action_snooze_morning" to "بكرة الصبح",
        "action_done" to "خلصت",
        "channel_name" to "التذكيرات",
        "channel_desc" to "تنبيهات العناصر والتذكيرات",
        "notif_empty_body" to "افتح التطبيق تشوف العنصر",
        "random_section" to "التنبيهات العشوائية"
    )

    private val en = mapOf(
        "app_name" to "Reminders",
        "tab_all" to "All",
        "tab_reminders" to "With reminders",
        "all_empty" to "Nothing here yet. Add one from the With reminders tab.",
        "tab_archive" to "Archive",
        "empty_title" to "Start with your first reminder",
        "empty_body" to "Anything you want to remember, a note or a link, with a reminder at the time you choose.",
        "add_first" to "+ Add your first reminder",
        "add_new" to "+ New reminder",
        "suggestions" to "Try one of these",
        "sug_salawat" to "Salawat · every 10 minutes",
        "sug_quran" to "Quran wird · daily 7 AM",
        "sug_english" to "English listening 10 min · daily 8 PM",
        "sug_study" to "Study · at random times",
        "items_count" to "items",
        "with_reminder" to "with reminders",
        "done_of" to "Done",
        "of" to "of",
        "done" to "Done",
        "edit" to "Edit",
        "restore" to "Restore",
        "back" to "Back",
        "settings" to "Settings",
        "save" to "Save",
        "new_reminder" to "New reminder",
        "edit_reminder" to "Edit reminder",
        "f_title" to "Title",
        "f_note" to "Note",
        "f_url" to "Link",
        "kind_note" to "Note",
        "kind_link" to "Link",
        "reminder" to "Reminder",
        "r_none" to "Off",
        "r_interval" to "Interval",
        "r_daily" to "Daily",
        "r_random" to "Random",
        "interval_q" to "Every how many minutes?",
        "hint_10" to "10 min",
        "hint_30" to "30 min",
        "hint_60" to "1 hour",
        "hour" to "Hour",
        "minute" to "Minute",
        "random_hint" to "The app brings this back at unexpected times, within your daily limit and quiet hours.",
        "no_reminder" to "No reminder.",
        "every_n_min" to "Every",
        "minute_unit" to "min",
        "daily_at" to "Daily",
        "random_label" to "At random times",
        "link_prefix" to "Link · ",
        "archive_empty" to "Nothing in the archive yet",
        "archived_note" to "Archived",
        "daily_cap" to "Daily limit",
        "daily_cap_hint" to "3 to 12, default 5.",
        "quiet" to "Quiet hours",
        "quiet_start" to "Starts",
        "quiet_end" to "Ends",
        "quiet_from" to "from",
        "quiet_to" to "to",
        "quiet_hint" to "Your own reminders still fire during quiet hours; only random ones pause.",
        "permissions" to "Permissions",
        "notif_ok" to "Notifications allowed.",
        "allow_notif" to "Allow notifications",
        "exact_ok" to "Exact alarms allowed.",
        "allow_exact" to "Allow exact alarms",
        "exact_hint" to "Without it reminders can arrive a bit late.",
        "recheck" to "I changed it, check again",
        "language" to "Language",
        "arabic" to "عربي",
        "english" to "English",
        "untitled" to "Untitled",
        "notif_fixed" to "Reminder",
        "notif_random" to "Remember this?",
        "action_snooze_3h" to "In 3 hours",
        "action_snooze_morning" to "Tomorrow morning",
        "action_done" to "Done",
        "channel_name" to "Reminders",
        "channel_desc" to "Item and reminder alerts",
        "notif_empty_body" to "Open the app to see the item",
        "random_section" to "Random alerts"
    )

    operator fun get(key: String): String = (if (lang == Lang.AR) ar[key] else en[key]) ?: key

    fun date(): String {
        val locale = if (lang == Lang.AR) Locale("ar", "EG") else Locale.ENGLISH
        val formatter = DateTimeFormatter.ofPattern(if (lang == Lang.AR) "EEEE d MMMM" else "EEEE d MMMM", locale)
        return LocalDate.now().format(formatter)
    }

    fun clock(hour: Int, minute: Int): String {
        val h = if (hour < 10) "0" + hour else hour.toString()
        val m = if (minute < 10) "0" + minute else minute.toString()
        return h + ":" + m
    }
}

val LocalStrings = staticCompositionLocalOf { Strings(Lang.AR) }
