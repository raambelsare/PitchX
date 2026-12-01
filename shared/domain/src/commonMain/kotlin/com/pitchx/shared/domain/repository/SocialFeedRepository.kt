package com.pitchx.shared.domain.repository

import com.pitchx.shared.core.result.PitchXResult
import com.pitchx.shared.domain.model.social.FeedMatchItem
import com.pitchx.shared.domain.model.social.PublicPlayerProfileBundle
import com.pitchx.shared.domain.model.social.UserProfile
import kotlinx.coroutines.flow.Flow

interface SocialFeedRepository {
    fun observeFeed(): Flow<List<FeedMatchItem>>
    fun observeFollowingIds(): Flow<Set<String>>
    suspend fun refreshFeed(): PitchXResult<List<FeedMatchItem>>
    suspend fun searchUsers(query: String): PitchXResult<List<UserProfile>>
    suspend fun toggleFollow(targetUserId: String): PitchXResult<Boolean>
    suspend fun loadPublicProfile(userId: String): PitchXResult<PublicPlayerProfileBundle>
}
