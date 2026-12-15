package com.mohamed.reminders.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("reminder_settings", Context.MODE_PRIVATE)

    private val languageState = MutableStateFlow(prefs.getString(KEY_LANGUAGE, "ar") ?: "ar")

    val language: StateFlow<String> = languageState

    fun setLanguage(code: String) {
        prefs.edit().putString(KEY_LANGUAGE, code).apply()
        languageState.value = code
    }

    fun languageCode(): String = languageState.value

    var dailyCap: Int
        get() = prefs.getInt(KEY_DAILY_CAP, 5).coerceIn(3, 12)
        set(value) = prefs.edit().putInt(KEY_DAILY_CAP, value.coerceIn(3, 12)).apply()

    var quietStartMinutes: Int
        get() = prefs.getInt(KEY_QUIET_START, 0)
        set(value) = prefs.edit().putInt(KEY_QUIET_START, value).apply()

    var quietEndMinutes: Int
        get() = prefs.getInt(KEY_QUIET_END, 7 * 60)
        set(value) = prefs.edit().putInt(KEY_QUIET_END, value).apply()

    var planDate: String
        get() = prefs.getString(KEY_PLAN_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PLAN_DATE, value).apply()

    var randomShown: Int
        get() = prefs.getInt(KEY_RANDOM_SHOWN, 0)
        set(value) = prefs.edit().putInt(KEY_RANDOM_SHOWN, value).apply()

    var lastRandomItemId: Long
        get() = prefs.getLong(KEY_LAST_RANDOM, -1L)
        set(value) = prefs.edit().putLong(KEY_LAST_RANDOM, value).apply()

    companion object {
        private const val KEY_LANGUAGE = "language"
        private const val KEY_DAILY_CAP = "daily_cap"
        private const val KEY_QUIET_START = "quiet_start"
        private const val KEY_QUIET_END = "quiet_end"
        private const val KEY_PLAN_DATE = "plan_date"
        private const val KEY_RANDOM_SHOWN = "random_shown"
        private const val KEY_LAST_RANDOM = "last_random_item"
    }
}
