package com.cukupsampaigajian.data.remote

import com.cukupsampaigajian.data.dto.TelegramActionRequestDto
import com.cukupsampaigajian.data.dto.TelegramLinkCodeResponseDto
import com.cukupsampaigajian.data.dto.TelegramLinkDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import java.time.Instant

enum class TelegramReminderChannel(val wireValue: String) {
    APP("app"),
    TELEGRAM("telegram"),
    BOTH("both");

    companion object {
        fun fromWire(value: String?): TelegramReminderChannel =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: APP
    }
}

data class TelegramLinkState(
    val isLinked: Boolean = false,
    val username: String? = null,
    val pendingCode: String? = null,
    val codeExpiresAtIso: String? = null,
    val deepLink: String? = null,
    val reminderChannel: TelegramReminderChannel = TelegramReminderChannel.APP,
    val lastError: String? = null
)

interface TelegramLinkRemoteClient {
    suspend fun currentUserId(): String?
    suspend fun createLinkCode(): TelegramLinkCodeResponseDto
    suspend fun unlink()
    suspend fun fetchLink(userId: String): TelegramLinkDto?
    suspend fun updateReminderChannel(userId: String, channel: String)
}

class SupabaseTelegramLinkRemoteClient(
    private val supabase: SupabaseClient?
) : TelegramLinkRemoteClient {

    override suspend fun currentUserId(): String? =
        supabase?.auth?.currentUserOrNull()?.id

    override suspend fun createLinkCode(): TelegramLinkCodeResponseDto {
        val client = supabase ?: error("Supabase belum dikonfigurasi.")
        val response = client.functions.invoke(
            "telegram",
            body = TelegramActionRequestDto(action = "create_link_code")
        )
        return response.body()
    }

    override suspend fun unlink() {
        val client = supabase ?: error("Supabase belum dikonfigurasi.")
        client.functions.invoke(
            "telegram",
            body = TelegramActionRequestDto(action = "unlink")
        )
    }

    override suspend fun fetchLink(userId: String): TelegramLinkDto? {
        val client = supabase ?: return null
        return client.from("telegram_links")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeSingleOrNull()
    }

    override suspend fun updateReminderChannel(userId: String, channel: String) {
        val client = supabase ?: error("Supabase belum dikonfigurasi.")
        client.from("telegram_links").update(
            {
                set("reminder_channel", channel)
            }
        ) {
            filter {
                eq("user_id", userId)
            }
        }
    }
}

interface TelegramLinkService {
    val state: StateFlow<TelegramLinkState>
    suspend fun createOneClickLink(): Result<TelegramLinkState>
    suspend fun refreshStatus(): Result<TelegramLinkState>
    suspend fun setReminderChannel(channel: TelegramReminderChannel): Result<Unit>
    suspend fun unlink(): Result<Unit>
    fun clear()
}

class DefaultTelegramLinkService(
    private val remote: TelegramLinkRemoteClient,
    private val fallbackBotUsername: String = "",
    private val timeoutMillis: Long = 10_000L,
    private val nowInstant: () -> Instant = Instant::now
) : TelegramLinkService {

    private val _state = MutableStateFlow(TelegramLinkState())
    override val state: StateFlow<TelegramLinkState> = _state.asStateFlow()

    override suspend fun createOneClickLink(): Result<TelegramLinkState> {
        remote.currentUserId()
            ?: return Result.failure(IllegalStateException("Masuk akun terlebih dahulu untuk menghubungkan Telegram."))

        return try {
            val generated = withTimeout(timeoutMillis) {
                remote.createLinkCode()
            }
            val deepLink = generated.deepLink?.takeIf { it.isNotBlank() }
                ?: buildDeepLink(fallbackBotUsername, generated.code)
            val updated = _state.value.copy(
                pendingCode = generated.code,
                codeExpiresAtIso = generated.expiresAt,
                deepLink = deepLink,
                lastError = null
            )
            _state.value = updated
            Result.success(updated)
        } catch (e: TimeoutCancellationException) {
            val message = e.message ?: "Permintaan habis waktu."
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message ?: e.javaClass.simpleName
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        }
    }

    override suspend fun refreshStatus(): Result<TelegramLinkState> {
        val userId = remote.currentUserId()
        if (userId == null) {
            clear()
            return Result.success(_state.value)
        }

        return try {
            val row = withTimeout(timeoutMillis) {
                remote.fetchLink(userId)
            }
            val next = if (row == null) {
                TelegramLinkState()
            } else {
                val validCode = row.linkCode?.takeIf { isUnexpired(row.codeExpiresAt) }
                TelegramLinkState(
                    isLinked = row.chatId != null && !row.linkedAt.isNullOrBlank(),
                    username = row.username,
                    pendingCode = validCode,
                    codeExpiresAtIso = row.codeExpiresAt.takeIf { validCode != null },
                    deepLink = validCode?.let { buildDeepLink(fallbackBotUsername, it) },
                    reminderChannel = TelegramReminderChannel.fromWire(row.reminderChannel),
                    lastError = null
                )
            }
            _state.value = next
            Result.success(next)
        } catch (e: TimeoutCancellationException) {
            val message = e.message ?: "Permintaan habis waktu."
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message ?: e.javaClass.simpleName
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        }
    }

    override suspend fun setReminderChannel(channel: TelegramReminderChannel): Result<Unit> {
        val userId = remote.currentUserId()
            ?: return Result.failure(IllegalStateException("Masuk akun terlebih dahulu."))

        return try {
            withTimeout(timeoutMillis) {
                remote.updateReminderChannel(userId, channel.wireValue)
            }
            _state.value = _state.value.copy(reminderChannel = channel, lastError = null)
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            val message = e.message ?: "Permintaan habis waktu."
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message ?: e.javaClass.simpleName
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        }
    }

    override suspend fun unlink(): Result<Unit> {
        remote.currentUserId()
            ?: return Result.failure(IllegalStateException("Masuk akun terlebih dahulu."))

        return try {
            withTimeout(timeoutMillis) {
                remote.unlink()
            }
            _state.value = _state.value.copy(
                isLinked = false,
                username = null,
                pendingCode = null,
                codeExpiresAtIso = null,
                deepLink = null,
                lastError = null
            )
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            val message = e.message ?: "Permintaan habis waktu."
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message ?: e.javaClass.simpleName
            _state.value = _state.value.copy(lastError = message)
            Result.failure(e)
        }
    }

    override fun clear() {
        _state.value = TelegramLinkState()
    }

    private fun isUnexpired(iso: String?): Boolean {
        if (iso.isNullOrBlank()) return false
        return try {
            Instant.parse(iso).isAfter(nowInstant())
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun buildDeepLink(botUsername: String, code: String): String? {
            val clean = botUsername.removePrefix("@").trim()
            if (clean.isEmpty() || code.isBlank()) return null
            return "https://t.me/$clean?start=$code"
        }
    }
}
