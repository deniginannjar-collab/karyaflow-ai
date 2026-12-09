package com.karyaflow.ai.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentProjectDao {
    @Query("SELECT * FROM content_projects ORDER BY updatedAt DESC LIMIT 1")
    fun observeLatestProject(): Flow<ContentProjectEntity?>

    @Query("SELECT * FROM content_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ContentProjectEntity>>

    @Query("SELECT * FROM content_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Long): ContentProjectEntity?

    @Query("SELECT * FROM content_projects ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestProjectOnce(): ContentProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ContentProjectEntity): Long

    @Update
    suspend fun updateProject(project: ContentProjectEntity)

    @Query("DELETE FROM content_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("DELETE FROM content_projects")
    suspend fun deleteAllProjects()
}

@Dao
interface AnalyticsInsightDao {
    @Query("SELECT * FROM analytics_insights ORDER BY createdAt DESC LIMIT 15")
    fun observeRecentInsights(): Flow<List<AnalyticsInsightEntity>>

    @Query("SELECT * FROM analytics_insights ORDER BY createdAt DESC LIMIT 5")
    suspend fun getTopRecentInsights(): List<AnalyticsInsightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInsight(insight: AnalyticsInsightEntity): Long
}
