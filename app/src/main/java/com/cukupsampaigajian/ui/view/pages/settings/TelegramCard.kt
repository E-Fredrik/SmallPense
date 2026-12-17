package com.cukupsampaigajian.ui.view.pages.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cukupsampaigajian.BuildConfig
import com.cukupsampaigajian.enum.ReminderChannel
import com.cukupsampaigajian.ui.uistates.MainUiState
import kotlinx.coroutines.delay

private const val LINK_TIMEOUT_MS = 8_000L

@Composable
fun TelegramCard(
    state: MainUiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onSelectChannel: (ReminderChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val status = state.telegramStatus
    val botConfigured = BuildConfig.TELEGRAM_BOT_USERNAME.isNotBlank()
    var staleLink by remember { mutableStateOf<String?>(null) }
    var waitingForLink by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(waitingForLink, status.deepLink) {
        val link = status.deepLink
        if (waitingForLink && link != null && link != staleLink) {
            waitingForLink = false
            message = try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                "Tekan Start di Telegram, lalu kembali ke aplikasi ini."
            } catch (ex: ActivityNotFoundException) {
                "Aplikasi Telegram belum terpasang di ponsel ini."
            }
        }
    }

    LaunchedEffect(waitingForLink) {
        if (waitingForLink) {
            delay(LINK_TIMEOUT_MS)
            if (waitingForLink) {
                waitingForLink = false
                message = "Gagal membuat kode. Periksa koneksi lalu coba lagi."
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bot Telegram",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (status.isLinked) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (status.isLinked) "Terhubung" else "Belum terhubung",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (status.isLinked) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = when {
                    !state.isSignedIn -> "Masuk akun dulu untuk menghubungkan Telegram."
                    !botConfigured -> "Nama bot Telegram belum diatur di build aplikasi."
                    status.isLinked -> "Terhubung${status.username?.let { " sebagai @$it" } ?: ""}. Catat pengeluaran lewat chat dan terima pengingat di Telegram."
                    else -> "Sekali tekan, Telegram terbuka. Tekan Start dan akunmu langsung terhubung."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    staleLink = status.deepLink
                    message = null
                    waitingForLink = true
                    onConnect()
                },
                enabled = state.isSignedIn && botConfigured && !waitingForLink,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = when {
                        waitingForLink -> "Menyiapkan…"
                        status.isLinked -> "Hubungkan ulang"
                        else -> "Hubungkan Telegram (1 klik)"
                    }
                )
            }
            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Saluran pengingat",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReminderChannel.entries.forEach { channel ->
                    FilterChip(
                        selected = status.reminderChannel == channel,
                        onClick = { onSelectChannel(channel) },
                        label = { Text(text = channel.label) }
                    )
                }
            }
            if (status.reminderChannel != ReminderChannel.APP && !status.isLinked) {
                Text(
                    text = "Hubungkan Telegram dulu agar pengingat terkirim.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
