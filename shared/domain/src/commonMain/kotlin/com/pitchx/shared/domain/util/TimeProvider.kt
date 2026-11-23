package com.pitchx.shared.domain.util

interface IdGenerator {
    fun generate(): String
}

interface TimeProvider {
    fun nowEpochMs(): Long
}
