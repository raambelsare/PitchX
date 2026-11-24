package com.pitchx.android

import android.app.Application
import com.pitchx.android.di.androidAppModule
import com.pitchx.shared.core.di.coreModule
import com.pitchx.shared.data.di.androidDataModule
import com.pitchx.shared.data.di.dataModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class PitchXApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger(Level.INFO)
            androidContext(this@PitchXApplication)
            modules(
                coreModule,
                dataModule,
                androidDataModule(this@PitchXApplication),
                androidAppModule
            )
        }
    }
}
