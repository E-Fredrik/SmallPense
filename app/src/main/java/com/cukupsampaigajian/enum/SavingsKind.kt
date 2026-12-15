package com.cukupsampaigajian.enum

enum class SavingsKind(val wireValue: String, val label: String) {
    TARGET("target", "Target Tabungan"),
    EMERGENCY("emergency", "Dana Darurat");

    companion object {
        fun fromWire(value: String): SavingsKind {
            return entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: TARGET
        }
    }
}
