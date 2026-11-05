package com.pitchx.shared.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

class OkHttpEngineProvider : HttpClientEngineProvider {
    override fun getEngine(): HttpClientEngine {
        return OkHttp.create {
            config {
                retryOnConnectionFailure(true)
            }
        }
    }
}

