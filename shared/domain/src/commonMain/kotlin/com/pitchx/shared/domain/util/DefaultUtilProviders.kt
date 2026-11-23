package com.pitchx.shared.domain.util

import kotlin.random.Random

class DefaultTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = kotlin.time.TimeSource.Monotonic.markNow().elapsedNow().inWholeMilliseconds
}

class UuidIdGenerator : IdGenerator {
    override fun generate(): String {
        val chars = "0123456789abcdef"
        val sb = StringBuilder()
        repeat(32) {
            sb.append(chars[Random.nextInt(chars.length)])
        }
        return sb.toString()
    }
}
