package com.footballiq.kids.data.repo

import com.footballiq.kids.data.local.AppStateDao
import com.footballiq.kids.data.local.AppStateEntity
import com.footballiq.kids.data.local.ProfileDao
import com.footballiq.kids.data.local.ProfileEntity
import com.footballiq.kids.data.local.SkillProgressDao
import com.footballiq.kids.data.local.SkillProgressEntity
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.PlayerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProfileRepository(
    private val profileDao: ProfileDao,
    private val skillProgressDao: SkillProgressDao,
    private val appStateDao: AppStateDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeProfile(): Flow<PlayerProfile?> = profileDao.observe().map { e ->
        e?.toDomain()
    }

    suspend fun getProfile(): PlayerProfile? = profileDao.get()?.toDomain()

    suspend fun hasProfile(): Boolean = profileDao.get() != null

    /** One-time startup check for choosing the start destination (fast local query). */
    fun hasProfileBlocking(): Boolean = kotlinx.coroutines.runBlocking { hasProfile() }

    /** Creates or updates the profile; on first create it also seeds learning state. */
    suspend fun save(profile: PlayerProfile, contentVersion: String, skillIds: List<String>) {
        val now = System.currentTimeMillis()
        val existed = profileDao.get()
        profileDao.upsert(
            ProfileEntity(
                id = 1,
                ageGroup = profile.ageGroup,
                ageYears = profile.ageYears,
                experience = profile.experience.id,
                goal = profile.goal,
                primaryEnvironment = profile.primaryEnvironment.id,
                equipment = json.encodeToString(profile.equipment.map { it.id }),
                createdAt = existed?.createdAt ?: now,
                updatedAt = now,
            )
        )
        if (existed == null) {
            // Seed all skills as UNASSESSED and start at week 1.
            skillIds.forEach { skillId ->
                skillProgressDao.upsert(SkillProgressEntity(skillId = skillId, updatedAt = now))
            }
            appStateDao.upsert(AppStateEntity(id = 1, currentWeek = 1, sessionsCompleted = 0, contentVersion = contentVersion))
        }
    }

    suspend fun deleteEverything() {
        profileDao.delete()
        skillProgressDao.deleteAll()
        appStateDao.delete()
    }

    suspend fun appState(): AppStateEntity? = appStateDao.get()

    suspend fun ensureAppState(contentVersion: String): AppStateEntity =
        appStateDao.get() ?: AppStateEntity(id = 1, currentWeek = 1, sessionsCompleted = 0, contentVersion = contentVersion)
            .also { appStateDao.upsert(it) }

    private fun ProfileEntity.toDomain() = PlayerProfile(
        ageGroup = ageGroup,
        ageYears = ageYears,
        experience = Experience.from(experience),
        goal = goal,
        primaryEnvironment = Environment.from(primaryEnvironment),
        equipment = runCatching {
            json.decodeFromString<List<String>>(equipment).mapNotNull { Equipment.from(it) }.toSet()
        }.getOrDefault(setOf(Equipment.BALL)),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
