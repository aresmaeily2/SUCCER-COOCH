package com.footballiq.kids.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun delete()
}

@Dao
interface SkillProgressDao {
    @Query("SELECT * FROM skill_progress")
    fun observeAll(): Flow<List<SkillProgressEntity>>

    @Query("SELECT * FROM skill_progress")
    suspend fun getAll(): List<SkillProgressEntity>

    @Query("SELECT * FROM skill_progress WHERE skillId = :skillId")
    suspend fun get(skillId: String): SkillProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: SkillProgressEntity)

    @Query("DELETE FROM skill_progress")
    suspend fun deleteAll()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): SessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getById(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE status = 'COMPLETED' ORDER BY completedAt DESC LIMIT :limit")
    fun observeRecentCompleted(limit: Int = 20): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE status = 'COMPLETED' ORDER BY completedAt DESC LIMIT :limit")
    suspend fun recentCompleted(limit: Int = 50): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE status = 'COMPLETED' AND skillId = :skillId ORDER BY completedAt DESC LIMIT :limit")
    suspend fun recentCompletedForSkill(skillId: String, limit: Int = 10): List<SessionEntity>

    @Query("SELECT COUNT(*) FROM sessions WHERE status = 'COMPLETED' AND week = :week")
    suspend fun completedCountInWeek(week: Int): Int

    @Query("SELECT COUNT(*) FROM sessions WHERE status = 'COMPLETED'")
    suspend fun completedCount(): Int

    @Query("SELECT COUNT(*) FROM sessions WHERE status = 'COMPLETED'")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT SUM(durationMin) FROM sessions WHERE status = 'COMPLETED'")
    fun observeTotalMinutes(): Flow<Int?>

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Delete
    suspend fun delete(session: SessionEntity)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()
}

@Dao
interface AssessmentDao {
    @Query("SELECT * FROM assessments ORDER BY assessedAt DESC")
    fun observeAll(): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments WHERE skillId = :skillId ORDER BY assessedAt DESC LIMIT 1")
    suspend fun latestForSkill(skillId: String): AssessmentEntity?

    @Insert
    suspend fun insert(assessment: AssessmentEntity): Long

    @Query("UPDATE assessments SET parentReviewed = 1 WHERE id = :id")
    suspend fun markParentReviewed(id: Long)

    @Query("UPDATE assessments SET score = :score, confidence = :confidence, note = :note, parentReviewed = 1 WHERE id = :id")
    suspend fun parentAdjust(id: Long, score: Int, confidence: String, note: String?)

    @Query("DELETE FROM assessments")
    suspend fun deleteAll()
}

@Dao
interface AppStateDao {
    @Query("SELECT * FROM app_state WHERE id = 1")
    fun observe(): Flow<AppStateEntity?>

    @Query("SELECT * FROM app_state WHERE id = 1")
    suspend fun get(): AppStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: AppStateEntity)

    @Query("DELETE FROM app_state")
    suspend fun delete()
}
