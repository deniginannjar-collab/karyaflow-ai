package com.karyaflow.ai.data.local

import android.content.Context
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.buildEpisodeSceneClipFileName
import com.karyaflow.ai.domain.model.resolveEpisodeSlotIndex
import java.io.File
import java.util.Locale

object ProjectStoragePaths {

    private const val PREFS_NAME = "karyaflow_prefs"
    private const val KEY_ACTIVE_PROJECT_ID = "active_drama_project_id"
    private const val KEY_EPISODE_NUMBER = "drama_episode_number"
    private const val KEY_CONTENT_GOAL = "content_goal"
    private const val KEY_LEGACY_MIGRATED = "legacy_projects_migrated_v1"
    private const val DEFAULT_PROJECT_ID = "proj_default"

    fun sanitizeId(rawId: String, fallback: String = DEFAULT_PROJECT_ID): String {
        val cleaned = rawId.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_', '-')
            .take(48)
        return cleaned.ifBlank { fallback }
    }

    fun allocateNewProjectId(): String = "proj_${System.currentTimeMillis()}"

    fun getProjectsRootDir(context: Context): File =
        File(context.applicationContext.filesDir, "projects").apply { mkdirs() }

    fun getActiveProjectId(context: Context): String {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_ACTIVE_PROJECT_ID, null)?.trim().orEmpty()
        val resolved = if (stored.isNotBlank()) {
            sanitizeId(stored)
        } else {
            val generated = DEFAULT_PROJECT_ID
            prefs.edit().putString(KEY_ACTIVE_PROJECT_ID, generated).apply()
            generated
        }
        migrateLegacyRootIfNeeded(appContext, resolved)
        return resolved
    }

    fun setActiveProjectId(context: Context, projectId: String): String {
        val appContext = context.applicationContext
        val clean = sanitizeId(projectId)
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_PROJECT_ID, clean)
            .apply()
        getProjectDir(appContext, clean)
        return clean
    }

    fun getActiveEpisodeNumber(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_EPISODE_NUMBER, 1).coerceAtLeast(1)
    }

    fun isDramaSeriesActive(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONTENT_GOAL, ContentGoal.EDUCATION_VIRAL.name)
        return ContentGoal.fromName(raw) == ContentGoal.DRAMA_SERIES
    }

    fun getProjectDir(
        context: Context,
        projectId: String = getActiveProjectId(context)
    ): File = File(getProjectsRootDir(context), sanitizeId(projectId)).apply { mkdirs() }

    fun getEpisodeDir(
        context: Context,
        projectId: String = getActiveProjectId(context),
        episodeNumber: Int = getActiveEpisodeNumber(context)
    ): File = File(getProjectDir(context, projectId), "ep_${episodeNumber.coerceAtLeast(1)}")
        .apply { mkdirs() }

    fun getSceneClipFile(
        context: Context,
        slotOneBased: Int,
        projectId: String = getActiveProjectId(context),
        episodeNumber: Int = getActiveEpisodeNumber(context),
        isDramaSeries: Boolean = isDramaSeriesActive(context)
    ): File {
        val safeEp = episodeNumber.coerceAtLeast(1)
        val safeSlot = resolveEpisodeSlotIndex(slotOneBased, isDramaSeries)
        val fileName = if (isDramaSeries) {
            buildEpisodeSceneClipFileName(safeEp, safeSlot, isDramaSeries = true)
        } else {
            "scene_${safeSlot}.mp4"
        }
        return File(getEpisodeDir(context, projectId, safeEp), fileName)
    }

    fun getScene1RefFrameFile(
        context: Context,
        projectId: String = getActiveProjectId(context),
        episodeNumber: Int = getActiveEpisodeNumber(context)
    ): File = File(getEpisodeDir(context, projectId, episodeNumber), "scene1_ref_frame.jpg")

    fun getMasterAssetFile(
        context: Context,
        assetId: String,
        projectId: String = getActiveProjectId(context)
    ): File {
        val safeAsset = sanitizeId(assetId, fallback = "master_asset")
        return File(getProjectDir(context, projectId), "$safeAsset.png")
    }

    fun getBlueprintFile(
        context: Context,
        projectId: String = getActiveProjectId(context)
    ): File = File(getProjectDir(context, projectId), "master_blueprint_90.json")

    fun getProjectMetaFile(
        context: Context,
        projectId: String = getActiveProjectId(context)
    ): File = File(getProjectDir(context, projectId), "project_meta.json")

    fun hydrateBlueprintAssetPaths(
        context: Context,
        blueprint: MasterStoryBlueprint,
        projectId: String = getActiveProjectId(context)
    ): MasterStoryBlueprint {
        if (blueprint.masterVisualAssets.isEmpty()) return blueprint
        val projectDir = getProjectDir(context, projectId)
        val updatedAssets = blueprint.masterVisualAssets.map { asset ->
            val expectedPng = getMasterAssetFile(context, asset.id, projectId)
            val existingPath = asset.localImagePath.trim()
            val validExisting = existingPath.isNotBlank() &&
                File(existingPath).let { f -> f.exists() && f.length() > 1_024L && f.parentFile?.absolutePath == projectDir.absolutePath }
            val resolvedPath = when {
                validExisting -> existingPath
                expectedPng.exists() && expectedPng.length() > 1_024L -> expectedPng.absolutePath
                else -> ""
            }
            if (resolvedPath == asset.localImagePath) asset else asset.copy(localImagePath = resolvedPath)
        }
        return if (updatedAssets == blueprint.masterVisualAssets) {
            blueprint
        } else {
            blueprint.copy(masterVisualAssets = updatedAssets)
        }
    }

    private fun migrateLegacyRootIfNeeded(appContext: Context, targetProjectId: String) {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_LEGACY_MIGRATED, false)) return
        prefs.edit().putBoolean(KEY_LEGACY_MIGRATED, true).apply()

        runCatching {
            val rootDir = appContext.filesDir
            val projectDir = File(File(rootDir, "projects"), sanitizeId(targetProjectId)).apply { mkdirs() }
            val epNumber = prefs.getInt(KEY_EPISODE_NUMBER, 1).coerceAtLeast(1)
            val epDir = File(projectDir, "ep_$epNumber").apply { mkdirs() }

            val legacyBlueprint = File(rootDir, "master_story_blueprint.json")
            val newBlueprint = File(projectDir, "master_blueprint_90.json")
            if (legacyBlueprint.exists() && legacyBlueprint.length() > 0L && !newBlueprint.exists()) {
                legacyBlueprint.copyTo(newBlueprint, overwrite = false)
                legacyBlueprint.delete()
            }

            rootDir.listFiles()?.forEach { file ->
                if (!file.isFile || file.length() <= 0L) return@forEach
                val lower = file.name.lowercase(Locale.US)
                when {
                    (lower.startsWith("master_char_") || lower.startsWith("master_loc_")) &&
                        (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp")) -> {
                        val dest = File(projectDir, file.name)
                        if (!dest.exists()) {
                            file.copyTo(dest, overwrite = false)
                        }
                        file.delete()
                    }
                    lower == "scene1_ref_frame.jpg" -> {
                        val dest = File(epDir, "scene1_ref_frame.jpg")
                        if (!dest.exists()) {
                            file.copyTo(dest, overwrite = false)
                        }
                        file.delete()
                    }
                    lower.matches(Regex("^(?:karyaflow_)?scene_\\d+(?:_flow)?\\.mp4$")) -> {
                        val num = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        if (num != null && num in 1..12) {
                            val isDrama = ContentGoal.fromName(
                                prefs.getString(KEY_CONTENT_GOAL, ContentGoal.EDUCATION_VIRAL.name)
                            ) == ContentGoal.DRAMA_SERIES
                            val destName = if (isDrama) {
                                buildEpisodeSceneClipFileName(epNumber, num, isDramaSeries = true)
                            } else {
                                "scene_${num}.mp4"
                            }
                            val dest = File(epDir, destName)
                            if (!dest.exists()) {
                                file.copyTo(dest, overwrite = false)
                            }
                            file.delete()
                        }
                    }
                    lower.startsWith("final_") && lower.endsWith(".mp4") -> {
                        val dest = File(epDir, file.name)
                        if (!dest.exists()) {
                            file.copyTo(dest, overwrite = false)
                        }
                        file.delete()
                    }
                }
            }
        }
    }
}
