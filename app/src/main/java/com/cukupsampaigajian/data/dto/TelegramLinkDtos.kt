package com.cukupsampaigajian.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TelegramActionRequestDto(
    val action: String
)

@Serializable
data class TelegramLinkCodeResponseDto(
    val code: String,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("deep_link") val deepLink: String? = null
)
