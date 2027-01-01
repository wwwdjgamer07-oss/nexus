package org.nexus.app.mesh

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.nexus.app.R
import org.nexus.app.calls.CallService
import org.nexus.app.core.Chat
import org.nexus.app.core.NexusCoreRepository

private const val CHANNEL = "requests"
private const val NOTIFICATION = 5

fun requestTitle(names: List<String>) = when (names.size) {
    1 -> "${names[0]} is requesting"
    2 -> "${names[0]} and 1 other are requesting"
    else -> "${names[0]} and ${names.size - 1} others are requesting"
}

/** One notification for all, so that strangers cannot fill the screen. Runs until cancelled. */
suspend fun Context.announceRequests(core: NexusCoreRepository, onScreen: Flow<Boolean>) {
    val notifications = getSystemService(NotificationManager::class.java)
    notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Message requests", NotificationManager.IMPORTANCE_DEFAULT))
    val requests = core.chats.map { chats -> chats.filter(Chat::request).associate { it.id to it.name } }.distinctUntilChanged()
    var seen = emptySet<String>()
    combine(requests, onScreen, ::Pair).collect { (requests, visible) ->
        if (visible) seen = requests.keys
        val fresh = requests - seen
        if (fresh.isEmpty()) return@collect notifications.cancel(NOTIFICATION)
        notifications.notify(
            NOTIFICATION,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_chat)
                .setContentTitle(requestTitle(fresh.values.reversed()))
                .setContentText("Open Nexus to accept or decline.")
                .setContentIntent(CallService.openApp(this))
                .setAutoCancel(true)
                .build(),
        )
    }
}
