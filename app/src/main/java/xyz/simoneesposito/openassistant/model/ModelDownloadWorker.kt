/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.model

import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ModelDownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val modelId = inputData.getString("model_id") ?: return Result.failure()
        val url = inputData.getString("model_url") ?: return Result.failure()
        val path = inputData.getString("model_path") ?: return Result.failure()

        setForeground(createForegroundInfo(modelId))

        return try {
            val outputFile = File(path)
            val tempFile = File("$path.tmp")

            outputFile.parentFile?.mkdirs()

            val connection = withContext(Dispatchers.IO) {
                URL(url).openConnection()
            } as HttpURLConnection
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "OpenAssistant/1.0")
            withContext(Dispatchers.IO) {
                connection.connect()
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.e("ModelDownload", "HTTP ${connection.responseCode} for $url")
                return if (runAttemptCount < 3) Result.retry() else Result.failure()
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        if (isStopped) {
                            tempFile.delete()
                            return Result.failure()
                        }
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        if (totalBytes > 0) {
                            val progress = (downloadedBytes * 100 / totalBytes).toInt()
                            setProgress(workDataOf("progress" to progress))
                        }
                    }
                }
            }

            if (tempFile.renameTo(outputFile)) {
                Log.i("ModelDownload", "Successfully downloaded $modelId (${outputFile.length()} bytes)")
                Result.success()
            } else {
                Log.e("ModelDownload", "Failed to rename temp file for $modelId")
                Result.failure()
            }
        } catch (e: Exception) {
            Log.e("ModelDownload", "Error downloading $modelId", e)
            File("$path.tmp").delete()
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private fun createForegroundInfo(modelId: String): ForegroundInfo {
        val modelName = (REQUIRED_MODELS + OPTIONAL_MODELS)
            .firstOrNull { it.id == modelId }?.name ?: modelId

        val notification = NotificationCompat.Builder(applicationContext, OpenAssistantApp.CHANNEL_DOWNLOADS)
            .setContentTitle(applicationContext.getString(R.string.notification_download_title, modelName))
            .setContentText(applicationContext.getString(R.string.notification_download_body))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, true)
            .build()

        return ForegroundInfo(
            modelId.hashCode(),
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val modelId = inputData.getString("model_id") ?: "model"
        return createForegroundInfo(modelId)
    }
}
