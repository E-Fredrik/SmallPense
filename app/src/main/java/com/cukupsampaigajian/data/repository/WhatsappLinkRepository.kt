package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.WhatsappLinkDto
import com.cukupsampaigajian.ui.model.WhatsappLinkStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.random.Random

interface WhatsappLinkRepository {
    val status: StateFlow<WhatsappLinkStatus>
    suspend fun generateLinkCode(): String
    suspend fun refreshStatus()
}

class DefaultWhatsappLinkRepository(
    private val supabase: SupabaseClient?
) : WhatsappLinkRepository {

    private val _status = MutableStateFlow(
        WhatsappLinkStatus(
            isLinked = false,
            phoneNumber = null,
            pendingCode = null,
            codeExpiresAtIso = null
        )
    )
    override val status: StateFlow<WhatsappLinkStatus> = _status.asStateFlow()

    override suspend fun generateLinkCode(): String {
        val code = Random.nextInt(100000, 1000000).toString()
        val expiresAt = Instant.now().plus(10, ChronoUnit.MINUTES).toString()
        _status.value = _status.value.copy(
            pendingCode = code,
            codeExpiresAtIso = expiresAt
        )
        val client = supabase ?: return code
        val userId = client.auth.currentUserOrNull()?.id ?: return code
        runCatching {
            client.from("whatsapp_links").upsert(
                WhatsappLinkDto(
                    userId = userId,
                    phoneNumber = _status.value.phoneNumber,
                    linkCode = code,
                    codeExpiresAt = expiresAt,
                    linkedAt = null
                )
            )
        }
        return code
    }

    override suspend fun refreshStatus() {
        val client = supabase ?: return
        val userId = client.auth.currentUserOrNull()?.id ?: return
        runCatching {
            val row = client.from("whatsapp_links")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeSingleOrNull<WhatsappLinkDto>()
            if (row != null) {
                _status.value = WhatsappLinkStatus(
                    isLinked = !row.phoneNumber.isNullOrBlank() && !row.linkedAt.isNullOrBlank(),
                    phoneNumber = row.phoneNumber,
                    pendingCode = row.linkCode,
                    codeExpiresAtIso = row.codeExpiresAt
                )
            }
        }
    }
}
