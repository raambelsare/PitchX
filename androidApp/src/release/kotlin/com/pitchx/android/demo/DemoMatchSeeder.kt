package com.pitchx.android.demo

import com.pitchx.shared.domain.repository.MatchScoringRepository

object DemoMatchSeeder {
    suspend fun seedDemoMatchIfMissing(repository: MatchScoringRepository) {
        // No-op in release builds
    }
}
