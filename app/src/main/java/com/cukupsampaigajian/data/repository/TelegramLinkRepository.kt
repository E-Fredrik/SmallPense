package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.TelegramLinkDto
import com.cukupsampaigajian.enum.ReminderChannel
import com.cukupsampaigajian.ui.model.TelegramLinkStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit

interface TelegramLinkRepository {
    val status: StateFlow<TelegramLinkStatus>
    suspend fun generateLinkCode(): String
    suspend fun refreshStatus()
    suspend fun setReminderChannel(channel: ReminderChannel)
    fun clear()
}

class DefaultTelegramLinkRepository(
    private val supabase: SupabaseClient?,
    private val botUsername: String
) : TelegramLinkRepository {
    private val random = SecureRandom()
    private var chatId: Long? = null
    private var linkedAt: String? = null

    private val _status = MutableStateFlow(
        TelegramLinkStatus(
            isLinked = false,
            username = null,
            pendingCode = null,
            codeExpiresAtIso = null,
            deepLink = null,
            reminderChannel = ReminderChannel.APP
        )
    )
    override val status: StateFlow<TelegramLinkStatus> = _status.asStateFlow()

    override suspend fun generateLinkCode(): String {
        refreshStatus()
        val code = (100_000 + random.nextInt(900_000)).toString()
        val expiresAt = Instant.now().plus(10, ChronoUnit.MINUTES).toString()
        _status.value = _status.value.copy(pendingCode = code, codeExpiresAtIso = expiresAt, deepLink = null)
        if (save()) {
            _status.value = _status.value.copy(deepLink = deepLink(code))
        }
        return code
    }

    override suspend fun refreshStatus() {
        val client = supabase ?: return
        val userId = client.auth.currentUserOrNull()?.id ?: return
        runCatching {
            val row = client.from("telegram_links")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeSingleOrNull<TelegramLinkDto>()
            if (row != null) apply(row) else clear()
        }
    }

    override suspend fun setReminderChannel(channel: ReminderChannel) {
        _status.value = _status.value.copy(reminderChannel = channel)
        save()
    }

    override fun clear() {
        chatId = null
        linkedAt = null
        _status.value = TelegramLinkStatus(
            isLinked = false,
            username = null,
            pendingCode = null,
            codeExpiresAtIso = null,
            deepLink = null,
            reminderChannel = ReminderChannel.APP
        )
    }

    private fun apply(row: TelegramLinkDto) {
        chatId = row.chatId
        linkedAt = row.linkedAt
        val codeStillValid = row.linkCode != null && runCatching {
            row.codeExpiresAt?.let { Instant.parse(it).isAfter(Instant.now()) } == true
        }.getOrDefault(false)
        val pendingCode = row.linkCode.takeIf { codeStillValid }
        _status.value = TelegramLinkStatus(
            isLinked = row.chatId != null && !row.linkedAt.isNullOrBlank(),
            username = row.username,
            pendingCode = pendingCode,
            codeExpiresAtIso = row.codeExpiresAt.takeIf { codeStillValid },
            deepLink = pendingCode?.let { deepLink(it) },
            reminderChannel = ReminderChannel.fromWire(row.reminderChannel)
        )
    }

    private suspend fun save(): Boolean {
        val client = supabase ?: return false
        val userId = client.auth.currentUserOrNull()?.id ?: return false
        val current = _status.value
        return runCatching {
            client.from("telegram_links").upsert(
                TelegramLinkDto(
                    userId = userId,
                    chatId = chatId,
                    username = current.username,
                    linkCode = current.pendingCode,
                    codeExpiresAt = current.codeExpiresAtIso,
                    linkedAt = linkedAt,
                    reminderChannel = current.reminderChannel.wireValue
                )
            )
        }.isSuccess
    }

    private fun deepLink(code: String): String? {
        val bot = botUsername.trim().trimStart('@')
        return if (bot.isEmpty()) null else "https://t.me/$bot?start=$code"
    }
}
