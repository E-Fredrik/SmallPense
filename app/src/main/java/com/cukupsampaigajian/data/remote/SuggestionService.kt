package com.cukupsampaigajian.data.remote

import com.cukupsampaigajian.data.dto.CutItemRequestDto
import com.cukupsampaigajian.data.dto.SuggestRequestDto
import com.cukupsampaigajian.data.dto.SuggestResponseDto
import com.cukupsampaigajian.utils.CurrencyFormatter
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class CutSuggestionInput(
    val categoryId: String,
    val categoryName: String,
    val currentDailySpend: Long,
    val targetDailyLimit: Long
) {
    init {
        require(categoryName.isNotBlank()) { "categoryName must not be blank" }
        require(currentDailySpend >= 0L) { "currentDailySpend must be non-negative" }
        require(targetDailyLimit >= 0L) { "targetDailyLimit must be non-negative" }
    }
}

data class SpendingSuggestion(
    val id: String,
    val categoryName: String,
    val title: String,
    val tip: String,
    val isFallback: Boolean = false
)

interface SuggestionRemoteClient {
    suspend fun invokeSuggest(request: SuggestRequestDto): SuggestResponseDto?
}

class SupabaseSuggestionRemoteClient(
    private val supabase: SupabaseClient?
) : SuggestionRemoteClient {

    override suspend fun invokeSuggest(request: SuggestRequestDto): SuggestResponseDto? {
        val client = supabase ?: return null
        val response = client.functions.invoke("suggest", body = request)
        return response.body()
    }
}

interface SuggestionService {
    suspend fun suggest(
        cuts: List<CutSuggestionInput>,
        city: String = "Surabaya"
    ): List<SpendingSuggestion>
}

class DefaultSuggestionService(
    private val remote: SuggestionRemoteClient,
    private val timeoutMillis: Long = 10_000L,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : SuggestionService {

    override suspend fun suggest(
        cuts: List<CutSuggestionInput>,
        city: String
    ): List<SpendingSuggestion> {
        if (cuts.isEmpty()) return emptyList()
        val cleanCity = city.trim().ifEmpty { "Surabaya" }
        val request = SuggestRequestDto(
            cuts = cuts.map {
                CutItemRequestDto(
                    category = it.categoryName,
                    currentDaily = it.currentDailySpend,
                    targetDaily = it.targetDailyLimit
                )
            },
            city = cleanCity
        )

        val remoteSuggestions = try {
            val response = withTimeout(timeoutMillis) {
                remote.invokeSuggest(request)
            }
            val fallbackFlag = response?.source.equals("fallback", ignoreCase = true)
            response?.suggestions
                ?.filter { it.category.isNotBlank() && it.title.isNotBlank() && it.tip.isNotBlank() }
                ?.map {
                    SpendingSuggestion(
                        id = newId(),
                        categoryName = it.category.trim(),
                        title = it.title.trim(),
                        tip = it.tip.trim(),
                        isFallback = fallbackFlag
                    )
                }
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (!remoteSuggestions.isNullOrEmpty()) return remoteSuggestions
        return buildFallbackSuggestions(cuts)
    }

    private fun buildFallbackSuggestions(cuts: List<CutSuggestionInput>): List<SpendingSuggestion> {
        return cuts.map { cut ->
            val targetText = CurrencyFormatter.formatRupiah(cut.targetDailyLimit)
            val tip = when (cut.categoryId.lowercase()) {
                "makan" -> "Coba masak simpel atau pilih warteg dekat kampus supaya makan tetap di bawah $targetText per hari."
                "jajan" -> "Bawa botol minum dan seduh kopi sendiri di kost untuk menjaga jajan maksimal $targetText per hari."
                "transport" -> "Gabungkan perjalanan atau pilih transportasi umum agar biaya harian masuk batas $targetText."
                "hiburan" -> "Pilih hiburan gratis bersama teman sementara waktu agar pengeluaran tetap di bawah $targetText per hari."
                else -> "Tahan pembelian non-prioritas di kategori ${cut.categoryName} sampai batas harian $targetText."
            }
            SpendingSuggestion(
                id = newId(),
                categoryName = cut.categoryName,
                title = "Hemat di ${cut.categoryName}",
                tip = tip,
                isFallback = true
            )
        }
    }
}
