package com.pitchx.shared.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AndroidDatabaseDriverFactoryTest {

    @Test
    fun `createDriver initializes valid Android SQLite driver on context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val factory = AndroidDatabaseDriverFactory(context)
        val driver = factory.createDriver()
        assertNotNull(driver)
        // Verify schema creation succeeds on driver
        PitchXDatabase.Schema.create(driver)
        val db = PitchXDatabase(driver)
        assertNotNull(db.pitchXDatabaseQueries)
        driver.close()
    }
}
