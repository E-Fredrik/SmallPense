package com.cukupsampaigajian.ui.view.pages.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cukupsampaigajian.data.service.NotificationAccessHelper
import com.cukupsampaigajian.ui.uistates.MainUiState

@Composable
fun SettingsPage(
    state: MainUiState,
    onToggleCapture: (Boolean) -> Unit,
    onGenerateWhatsappCode: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val hasAccess = NotificationAccessHelper.isNotificationAccessGranted(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(onClick = onBack) {
                Text(text = "Tutup")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Akses Notifikasi Bank & E-Wallet",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Teks notifikasi diproses langsung di ponsel dan tidak pernah dikirim ke server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.captureEnabled) "Pencatatan otomatis aktif" else "Pencatatan otomatis mati",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = state.captureEnabled,
                        onCheckedChange = onToggleCapture
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { NotificationAccessHelper.openNotificationAccessSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (hasAccess) "Akses Notifikasi Aktif (Ubah)" else "Buka Pengaturan Akses Notifikasi"
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Hubungkan WhatsApp Bot",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (state.whatsappStatus.isLinked) {
                        "Terhubung ke ${state.whatsappStatus.phoneNumber}"
                    } else {
                        "Buat kode 6 digit lalu kirim LINK <kode> ke nomor bot WhatsApp."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.whatsappStatus.pendingCode?.let { code ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Kode aktif: LINK $code (berlaku 10 menit)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onGenerateWhatsappCode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Buat Kode Hubungkan WhatsApp")
                }
            }
        }
    }
}
