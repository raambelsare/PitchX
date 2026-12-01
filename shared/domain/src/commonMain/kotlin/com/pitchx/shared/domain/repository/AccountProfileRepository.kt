package com.pitchx.shared.domain.repository

import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.model.social.CareerStatRecord
import com.pitchx.shared.domain.model.social.CricHeroesImportPreview
import com.pitchx.shared.domain.model.social.PlayerCertificate
import com.pitchx.shared.domain.model.social.UserProfile
import kotlinx.coroutines.flow.Flow

interface AccountProfileRepository {
    fun observeMyProfile(): Flow<UserProfile>
    fun observeCareerStatRecords(): Flow<List<CareerStatRecord>>
    fun observeCertificates(): Flow<List<PlayerCertificate>>
    suspend fun loadInitialData()
    suspend fun saveProfile(profile: UserProfile): PitchXResult<UserProfile>
    suspend fun upsertCareerStatRecord(record: CareerStatRecord): PitchXResult<Unit>
    suspend fun importCricHeroesData(
        rawInput: String?,
        manualFallback: CareerStatRecord? = null
    ): PitchXResult<CricHeroesImportPreview>
    suspend fun confirmCricHeroesImport(preview: CricHeroesImportPreview): PitchXResult<Unit>
    suspend fun addCertificate(certificate: PlayerCertificate): PitchXResult<Unit>
    suspend fun exportUserDataJson(): PitchXResult<String>
}
