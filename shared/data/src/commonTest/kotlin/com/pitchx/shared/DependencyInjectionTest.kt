package com.pitchx.shared

import com.pitchx.shared.core.di.coreModule
import com.pitchx.shared.data.di.dataModule
import com.pitchx.shared.data.local.DatabaseDriverFactory
import com.pitchx.shared.data.remote.HttpClientEngineProvider
import com.pitchx.shared.domain.repository.MatchRepository
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull

class DependencyInjectionTest : KoinTest {

    @BeforeTest
    fun setup() {
        stopKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `verify shared DI graph resolves MatchRepository with test mock drivers`() {
        val testPlatformModule = module {
            single<DatabaseDriverFactory> {
                object : DatabaseDriverFactory {
                    override fun createDriver() = app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver(
                        app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver.IN_MEMORY
                    ).also {
                        com.pitchx.shared.data.local.PitchXDatabase.Schema.create(it)
                    }
                }
            }
            single<HttpClientEngineProvider> {
                object : HttpClientEngineProvider {
                    override fun getEngine() = io.ktor.client.engine.okhttp.OkHttp.create()
                }
            }
        }

        startKoin {
            modules(coreModule, dataModule, testPlatformModule)
        }

        val repository: MatchRepository = get()
        assertNotNull(repository)
    }
}

