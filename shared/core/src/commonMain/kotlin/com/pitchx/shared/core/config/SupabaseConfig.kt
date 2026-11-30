package com.pitchx.shared.core.config

data class SupabaseConfig(
    val url: String = "",
    val anonKey: String = ""
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && anonKey.isNotBlank()
}
