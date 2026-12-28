package com.cukupsampaigajian.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CutItemRequestDto(
    val category: String,
    @SerialName("current_daily") val currentDaily: Long,
    @SerialName("target_daily") val targetDaily: Long
)

@Serializable
data class SuggestRequestDto(
    val cuts: List<CutItemRequestDto>,
    val city: String = "Surabaya"
)

@Serializable
data class SuggestionItemDto(
    val category: String,
    val title: String,
    val tip: String
)

@Serializable
data class SuggestResponseDto(
    val suggestions: List<SuggestionItemDto>,
    val source: String = "llm"
)
