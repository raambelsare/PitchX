package com.pitchx.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pitchx.shared.data.local.AndroidDatabaseDriverFactory
import com.pitchx.shared.data.local.PitchXDatabase
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidDatabaseDriverFactoryRobolectricTest {

    @Test
    fun testAndroidDatabaseDriverInitializationAndSchema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val factory = AndroidDatabaseDriverFactory(context)
        val driver = factory.createDriver()
        assertNotNull("Driver should not be null", driver)

        // AndroidSqliteDriver applies PitchXDatabase.Schema upon initialization
        val db = PitchXDatabase(driver)
        assertNotNull("Queries object should be initialized", db.pitchXDatabaseQueries)

        // Verify write and read operations on real Android SQLite engine
        db.pitchXDatabaseQueries.insertMatch(
            id = "test-match-123",
            title = "Android Driver Verification Match",
            match_format = "T20",
            overs = 20,
            created_at = 1700000000L,
            synced = 0
        )

        val match = db.pitchXDatabaseQueries.selectMatchById("test-match-123").executeAsOneOrNull()
        assertNotNull("Match record should be saved and retrieved via AndroidSqliteDriver", match)
        org.junit.Assert.assertEquals("Android Driver Verification Match", match?.title)

        driver.close()

        driver.close()
    }
}
