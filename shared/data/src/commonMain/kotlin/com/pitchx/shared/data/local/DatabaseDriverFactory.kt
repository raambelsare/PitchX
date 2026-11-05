package com.pitchx.shared.data.local

import app.cash.sqldelight.db.SqlDriver

interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver

    companion object {
        const val DATABASE_NAME = "pitchx.db"
    }
}

object PitchXDatabaseFactory {
    fun createDatabase(driverFactory: DatabaseDriverFactory): PitchXDatabase {
        val driver = driverFactory.createDriver()
        return PitchXDatabase(driver)
    }
}

