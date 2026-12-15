package com.mohamed.reminders.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "items")
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: String = KIND_NOTE,
    val title: String = "",
    val body: String = "",
    val url: String = "",
    val reminderType: String = REMINDER_NONE,
    @ColumnInfo(defaultValue = "task") val type: String = TYPE_TASK,
    val intervalMinutes: Int = 10,
    val dailyHour: Int = 7,
    val dailyMinute: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastShownAt: Long = 0L
) {
    val isRecurring: Boolean
        get() = type == TYPE_RECURRING

    val displayTitle: String
        get() = when {
            title.isNotBlank() -> title
            kind == KIND_LINK -> url
            else -> body.take(40)
        }

    companion object {
        const val KIND_NOTE = "note"
        const val KIND_LINK = "link"

        const val TYPE_RECURRING = "recurring"
        const val TYPE_TASK = "task"

        fun typeFor(reminderType: String): String =
            if (reminderType == REMINDER_INTERVAL || reminderType == REMINDER_DAILY) TYPE_RECURRING else TYPE_TASK

        const val REMINDER_NONE = "none"
        const val REMINDER_INTERVAL = "interval"
        const val REMINDER_DAILY = "daily"
        const val REMINDER_RANDOM = "random"
    }
}
