package com.karyaflow.ai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "content_projects")
data class ContentProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cycleDateLabel: String,
    val niche: String,
    val currentStep: Int = 1,
    val ideasJson: String = "[]",
    val selectedIdeaId: String? = null,
    val scriptJson: String? = null,
    val scenesJson: String = "[]",
    val voiceOverText: String = "",
    val srtContent: String = "",
    val downloadedClipsJson: String = "[]",
    val finalVideoUri: String? = null,
    val finalVideoFileName: String? = null,
    val captionsJson: String = "[]",
    val isScriptApproved: Boolean = false,
    val isVideoApproved: Boolean = false,
    val isPublished: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "analytics_insights")
data class AnalyticsInsightEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val projectId: Long,
    val niche: String,
    val ideaTitle: String,
    val views: Long,
    val likes: Long,
    val notes: String,
    val createdAt: Long = System.currentTimeMillis()
)
