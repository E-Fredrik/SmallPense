package com.cukupsampaigajian.enum

enum class TransactionSource(val wireValue: String, val label: String) {
    MANUAL("manual", "Manual"),
    NOTIFICATION("notification", "Notifikasi"),
    TELEGRAM("telegram", "Telegram");

    companion object {
        fun fromWire(value: String): TransactionSource {
            return entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: MANUAL
        }
    }
}
