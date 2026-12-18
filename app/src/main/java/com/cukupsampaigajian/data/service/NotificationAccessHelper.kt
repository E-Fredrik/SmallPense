package com.cukupsampaigajian.data.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object NotificationAccessHelper {
    private const val LISTENER_CLASS =
        "com.cukupsampaigajian.data.service.SpendingNotificationListenerService"

    fun isListenerEnabled(enabledListeners: String?, component: String): Boolean {
        if (enabledListeners.isNullOrEmpty()) return false
        return enabledListeners.split(":").any { it.equals(component, ignoreCase = true) }
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        )
        val component = ComponentName(context.packageName, LISTENER_CLASS).flattenToString()
        return isListenerEnabled(enabledListeners, component)
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
