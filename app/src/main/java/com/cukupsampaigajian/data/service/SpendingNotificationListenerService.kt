package com.cukupsampaigajian.data.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.cukupsampaigajian.CukupSampaiGajianApp
import com.cukupsampaigajian.enum.TransactionSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SpendingNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val app = application as? CukupSampaiGajianApp ?: return
        val container = app.container
        if (!container.localPreferences.captureEnabled.value) return

        val packageName = notification.packageName ?: return
        if (!container.notificationParser.isAllowedPackage(packageName)) return

        val extras = notification.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val parsed = container.notificationParser.parse(
            packageName = packageName,
            title = title,
            text = text
        ) ?: return

        serviceScope.launch {
            container.categoryRepository.ensureDefaults()
            container.transactionRepository.add(
                amount = parsed.amount,
                categoryId = parsed.categoryId,
                merchant = parsed.merchant,
                source = TransactionSource.NOTIFICATION,
                occurredOn = parsed.occurredOn
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
