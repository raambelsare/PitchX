package com.pitchx.shared.data.ios

import com.pitchx.shared.core.di.coreModule
import com.pitchx.shared.data.di.dataModule
import com.pitchx.shared.data.di.iosDataModule
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatformTools

object KoinIosHelper {
    fun initKoin(supabaseUrl: String = "", supabaseAnonKey: String = "") {
        if (KoinPlatformTools.defaultContext().getOrNull() != null) return
        startKoin {
            modules(
                coreModule,
                dataModule,
                iosDataModule(supabaseUrl = supabaseUrl, supabaseAnonKey = supabaseAnonKey)
            )
        }
    }
}
