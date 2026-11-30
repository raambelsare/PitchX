package com.pitchx.shared.data.local

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        return NativeSqliteDriver(
            schema = PitchXDatabase.Schema,
            name = DatabaseDriverFactory.DATABASE_NAME
        )
    }
}
