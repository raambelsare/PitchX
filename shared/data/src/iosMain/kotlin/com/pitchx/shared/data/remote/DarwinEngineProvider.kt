package com.pitchx.shared.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin

class DarwinEngineProvider : HttpClientEngineProvider {
    override fun getEngine(): HttpClientEngine {
        return Darwin.create()
    }
}
