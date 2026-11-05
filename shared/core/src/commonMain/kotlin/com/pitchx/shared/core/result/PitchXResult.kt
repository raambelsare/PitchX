package com.pitchx.shared.core.result

sealed interface PitchXResult<out T> {
    data class Success<T>(val data: T) : PitchXResult<T>
    data class Failure(val error: PitchXError) : PitchXResult<Nothing>

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Failure -> null
    }
}

sealed interface PitchXError {
    data class Network(
        val message: String,
        val statusCode: Int? = null,
        val cause: Throwable? = null
    ) : PitchXError

    data class Database(
        val message: String,
        val cause: Throwable? = null
    ) : PitchXError

    data class Domain(
        val message: String
    ) : PitchXError

    data class Auth(
        val message: String,
        val cause: Throwable? = null
    ) : PitchXError

    data class Unknown(
        val message: String,
        val cause: Throwable? = null
    ) : PitchXError
}

