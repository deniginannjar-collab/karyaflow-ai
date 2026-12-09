package com.karyaflow.ai.schedule

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.karyaflow.ai.data.local.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.TimeUnit

class DriveAutoCleanupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            DriveAutoCleanupHelper.runCleanupIfNeeded(
                context = applicationContext,
                forceCheck = true
            )
        }
        Result.success()
    }
}

object DriveAutoCleanupHelper {

    const val UNIQUE_WORK_NAME = "karyaflow_drive_auto_cleanup_48h"
    const val CLEANUP_INTERVAL_HOURS = 48L
    const val MAX_FILE_AGE_MS = 48L * 60L * 60L * 1000L
    private const val MIN_STARTUP_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    data class CleanupSummary(
        val skipped: Boolean,
        val deletedCount: Int,
        val checkedAtMillis: Long
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun schedulePeriodicCleanup(context: Context) {
        runCatching {
            val appContext = context.applicationContext
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DriveAutoCleanupWorker>(
                CLEANUP_INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .addTag(UNIQUE_WORK_NAME)
                .build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    suspend fun runCleanupIfNeeded(
        context: Context,
        forceCheck: Boolean = false
    ): CleanupSummary = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val prefs = PreferencesStore(appContext)
        if (!prefs.autoDeleteDriveEnabled) {
            return@withContext CleanupSummary(
                skipped = true,
                deletedCount = 0,
                checkedAtMillis = prefs.lastDriveCleanupTimestamp
            )
        }

        val treeUriStr = prefs.driveFolderUri?.trim().orEmpty()
        val accessToken = prefs.driveAccessToken.trim()

        // Jika pengguna belum login atau belum menghubungkan folder Google Drive, lewati dengan aman.
        if (treeUriStr.isBlank() && accessToken.isBlank()) {
            return@withContext CleanupSummary(
                skipped = true,
                deletedCount = 0,
                checkedAtMillis = prefs.lastDriveCleanupTimestamp
            )
        }

        val now = System.currentTimeMillis()
        if (!forceCheck &&
            prefs.lastDriveCleanupTimestamp > 0L &&
            (now - prefs.lastDriveCleanupTimestamp) < MIN_STARTUP_CHECK_INTERVAL_MS
        ) {
            return@withContext CleanupSummary(
                skipped = true,
                deletedCount = 0,
                checkedAtMillis = prefs.lastDriveCleanupTimestamp
            )
        }

        var deletedTotal = 0

        if (treeUriStr.isNotBlank()) {
            deletedTotal += cleanupConnectedDocumentTree(
                context = appContext,
                treeUriString = treeUriStr,
                nowMillis = now
            )
        }

        if (accessToken.isNotBlank()) {
            deletedTotal += cleanupViaDriveRestApi(
                accessToken = accessToken,
                nowMillis = now
            )
        }

        prefs.lastDriveCleanupTimestamp = now
        prefs.lastDriveCleanupDeletedCount = deletedTotal

        CleanupSummary(
            skipped = false,
            deletedCount = deletedTotal,
            checkedAtMillis = now
        )
    }

    private fun cleanupConnectedDocumentTree(
        context: Context,
        treeUriString: String,
        nowMillis: Long
    ): Int {
        var deleted = 0
        runCatching {
            val rootDir = DocumentFile.fromTreeUri(context, Uri.parse(treeUriString)) ?: return 0
            if (!rootDir.exists() || !rootDir.isDirectory) return 0

            val targetDirs = buildList {
                add(rootDir)
                rootDir.findFile("KARYAFLOW_AI")?.let { sub ->
                    if (sub.exists() && sub.isDirectory) add(sub)
                }
            }

            targetDirs.forEach { dir ->
                dir.listFiles().forEach { doc ->
                    if (doc.isFile && isProjectVideoFile(doc.name.orEmpty())) {
                        val modified = doc.lastModified()
                        if (modified > 0L && (nowMillis - modified) >= MAX_FILE_AGE_MS) {
                            if (runCatching { doc.delete() }.getOrDefault(false)) {
                                deleted++
                            }
                        }
                    }
                }
            }
        }
        return deleted
    }

    private fun cleanupViaDriveRestApi(
        accessToken: String,
        nowMillis: Long
    ): Int {
        var deleted = 0
        runCatching {
            val folderId = findKaryaFlowDriveFolderId(accessToken)
            val query = if (!folderId.isNullOrBlank()) {
                "'$folderId' in parents and trashed = false"
            } else {
                "trashed = false and (name contains 'karyaflow_' or name contains 'FINAL_')"
            }
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val listUrl =
                "https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name,createdTime,mimeType)&pageSize=100"
            val listReq = Request.Builder()
                .url(listUrl)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(listReq).execute().use { resp ->
                if (!resp.isSuccessful) return 0
                val bodyStr = resp.body?.string().orEmpty()
                if (bodyStr.isBlank()) return 0
                val filesArr = JSONObject(bodyStr).optJSONArray("files") ?: return 0
                for (i in 0 until filesArr.length()) {
                    val obj = filesArr.optJSONObject(i) ?: continue
                    val fileId = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val createdTimeStr = obj.optString("createdTime").trim()
                    if (fileId.isBlank() || createdTimeStr.isBlank() || !isProjectVideoFile(name)) {
                        continue
                    }
                    val createdMs = runCatching { Instant.parse(createdTimeStr).toEpochMilli() }
                        .getOrDefault(0L)
                    if (createdMs > 0L && (nowMillis - createdMs) >= MAX_FILE_AGE_MS) {
                        if (deleteDriveFileById(accessToken, fileId)) {
                            deleted++
                        }
                    }
                }
            }
        }
        return deleted
    }

    private fun findKaryaFlowDriveFolderId(accessToken: String): String? {
        return runCatching {
            val q = "mimeType = 'application/vnd.google-apps.folder' and name = 'KARYAFLOW_AI' and trashed = false"
            val encodedQ = URLEncoder.encode(q, "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?q=$encodedQ&fields=files(id,name)&pageSize=5"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val arr = JSONObject(body).optJSONArray("files") ?: return@runCatching null
                arr.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun deleteDriveFileById(accessToken: String, fileId: String): Boolean {
        return runCatching {
            val delReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(delReq).execute().use { resp ->
                resp.isSuccessful || resp.code == 204
            }
        }.getOrDefault(false)
    }

    private fun isProjectVideoFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.endsWith(".mp4") ||
            lower.endsWith(".mov") ||
            lower.endsWith(".mkv") ||
            lower.startsWith("karyaflow_") ||
            lower.startsWith("final_")
    }
}
