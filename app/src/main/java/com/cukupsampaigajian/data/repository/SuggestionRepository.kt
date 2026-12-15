package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.CutItemRequestDto
import com.cukupsampaigajian.data.dto.SuggestRequestDto
import com.cukupsampaigajian.data.dto.SuggestResponseDto
import com.cukupsampaigajian.ui.model.CutItem
import com.cukupsampaigajian.ui.model.Suggestion
import com.cukupsampaigajian.utils.CurrencyFormatter
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import java.util.UUID

interface SuggestionRepository {
    suspend fun suggest(cuts: List<CutItem>): List<Suggestion>
}

class DefaultSuggestionRepository(
    private val supabase: SupabaseClient?
) : SuggestionRepository {

    override suspend fun suggest(cuts: List<CutItem>): List<Suggestion> {
        if (cuts.isEmpty()) return emptyList()
        val client = supabase
        if (client != null) {
            val remote = runCatching {
                val request = SuggestRequestDto(
                    cuts = cuts.map {
                        CutItemRequestDto(
                            category = it.categoryName,
                            currentDaily = it.currentDailySpend,
                            targetDaily = it.suggestedDailyLimit
                        )
                    }
                )
                val response = client.functions.invoke("suggest", body = request)
                val parsed = response.body<SuggestResponseDto>()
                parsed.suggestions.map {
                    Suggestion(
                        id = UUID.randomUUID().toString(),
                        categoryName = it.category,
                        title = it.title,
                        tip = it.tip
                    )
                }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return remote
        }
        return cuts.map { cut ->
            val targetText = CurrencyFormatter.formatRupiah(cut.suggestedDailyLimit)
            val tip = when (cut.categoryId) {
                "makan" -> "Coba masak simpel atau pilih warteg dekat kampus supaya makan tetap di bawah $targetText per hari."
                "jajan" -> "Bawa botol minum dan seduh kopi sendiri di kost untuk menjaga jajan maksimal $targetText per hari."
                "transport" -> "Gabungkan perjalanan atau pilih transportasi umum agar biaya harian masuk batas $targetText."
                "hiburan" -> "Pilih hiburan gratis bersama teman sementara waktu agar pengeluaran tetap di bawah $targetText per hari."
                else -> "Tahan pembelian non-prioritas di kategori ${cut.categoryName} sampai batas harian $targetText."
            }
            Suggestion(
                id = UUID.randomUUID().toString(),
                categoryName = cut.categoryName,
                title = "Hemat di ${cut.categoryName}",
                tip = tip
            )
        }
    }
}
