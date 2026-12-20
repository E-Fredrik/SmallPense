package com.cukupsampaigajian.data.service

data class IncomingNotification(
    val packageName: String,
    val title: String,
    val text: String,
    val postedAtMillis: Long
)

fun interface NotificationHandler {
    suspend fun handle(notification: IncomingNotification)
}

object NotificationPipeline {
    @Volatile
    var handler: NotificationHandler? = null

    suspend fun dispatch(notification: IncomingNotification) {
        handler?.handle(notification)
    }
}
