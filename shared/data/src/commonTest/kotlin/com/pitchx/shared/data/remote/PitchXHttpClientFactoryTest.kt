package com.pitchx.shared.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class PitchXHttpClientFactoryTest {

    @Test
    fun testHttpClientCreationAndMockEngineExecution() = runTest {
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/health" -> {
                    respond(
                        content = """{"status":"ok"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
                else -> respond(
                    content = """{"error":"not_found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        }

        val engineProvider = object : HttpClientEngineProvider {
            override fun getEngine(): HttpClientEngine = mockEngine
        }

        val client = PitchXHttpClientFactory.createClient(engineProvider)
        assertNotNull(client)

        val response = client.get("https://api.pitchx.com/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("""{"status":"ok"}""", response.bodyAsText())

        client.close()
    }
}
