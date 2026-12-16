package com.cukupsampaigajian.enum

enum class ReminderChannel(val wireValue: String, val label: String) {
    APP("app", "Notifikasi App"),
    TELEGRAM("telegram", "Telegram"),
    BOTH("both", "Keduanya");

    companion object {
        fun fromWire(value: String?): ReminderChannel {
            return entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: APP
        }
    }
}
