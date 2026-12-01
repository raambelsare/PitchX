package com.pitchx.shared.data.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class EmailPasswordRequest(
    val email: String,
    val password: String
)

@Serializable
internal data class EmailOtpSendRequest(
    val email: String,
    @SerialName("create_user") val createUser: Boolean = true
)

@Serializable
internal data class EmailOtpVerifyRequest(
    val email: String,
    val token: String,
    val type: String = "email"
)

@Serializable
internal data class IdTokenAuthRequest(
    val provider: String,
    @SerialName("id_token") val idToken: String,
    val nonce: String? = null
)

@Serializable
internal data class SupabaseAuthResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    val user: SupabaseUserDto? = null
)

@Serializable
internal data class SupabaseUserDto(
    val id: String,
    val email: String? = null,
    val phone: String? = null,
    @SerialName("user_metadata") val userMetadata: JsonObject? = null
)

@Serializable
internal data class SupabaseErrorDto(
    val msg: String? = null,
    val message: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val error: String? = null
) {
    fun bestMessage(fallback: String): String =
        errorDescription ?: msg ?: message ?: error ?: fallback
}
