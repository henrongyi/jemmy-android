package com.alloy.chat.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val error: ErrorDetail? = null) {
    @Serializable
    data class ErrorDetail(val message: String? = null, val type: String? = null, val code: String? = null)
}
