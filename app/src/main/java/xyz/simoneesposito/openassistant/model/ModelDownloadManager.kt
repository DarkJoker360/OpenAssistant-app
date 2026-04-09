/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.model

import android.content.Context
import android.util.Log
import xyz.simoneesposito.openassistant.R
import androidx.lifecycle.Observer
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

data class DownloadState(
    val isDownloading: Boolean = false,
    val progress: Map<String, Float> = emptyMap(),
    val completed: Set<String> = emptySet(),
    val errors: Map<String, String> = emptyMap()
) {
    val allRequiredComplete: Boolean
        get() = REQUIRED_MODELS.all { it.id in completed }

    val overallPercent: Int
        get() {
            val models = REQUIRED_MODELS
            if (models.isEmpty()) return 100
            val total = models.sumOf { (progress[it.id] ?: if (it.id in completed) 1f else 0f).toDouble() }
            return ((total / models.size) * 100).toInt()
        }
}

class ModelDownloadManager(private val context: Context) {

    private val _state = MutableStateFlow(DownloadState())
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    private val modelsDir = File(context.filesDir, "models")

    init {
        modelsDir.mkdirs()
        val completed = mutableSetOf<String>()
        (REQUIRED_MODELS + OPTIONAL_MODELS).forEach { model ->
            if (isModelDownloaded(model.id)) {
                completed.add(model.id)
            }
        }
        _state.update { it.copy(completed = completed) }
    }

    fun downloadRequired() {
        _state.update { it.copy(isDownloading = true) }

        REQUIRED_MODELS.forEach { model ->
            if (!isModelDownloaded(model.id)) {
                enqueueDownload(model)
            } else {
                _state.update { state ->
                    state.copy(
                        completed = state.completed + model.id,
                        progress = state.progress + (model.id to 1f)
                    )
                }
            }
        }
    }

    fun downloadModel(model: ModelInfo) {
        enqueueDownload(model)
    }

    private fun enqueueDownload(model: ModelInfo) {
        val targetPath = File(modelsDir, model.fileName).absolutePath
        val data = workDataOf(
            "model_id" to model.id,
            "model_url" to model.url,
            "model_path" to targetPath
        )

        _state.update { state ->
            state.copy(
                progress = state.progress + (model.id to 0f),
                errors = state.errors - model.id,
                isDownloading = true
            )
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()

        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(data)
            .setConstraints(constraints)
            .addTag("model_download")
            .addTag("model_${model.id}")
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                "download_${model.id}",
                ExistingWorkPolicy.REPLACE,
                request
            )

        val liveData = WorkManager.getInstance(context).getWorkInfoByIdLiveData(request.id)
        var observer: Observer<WorkInfo?>? = null
        observer = Observer { workInfo ->
            workInfo?.let { info ->
                when {
                    info.state == WorkInfo.State.RUNNING -> {
                        val progress = info.progress.getInt("progress", 0) / 100f
                        _state.update { state ->
                            state.copy(
                                progress = state.progress + (model.id to progress)
                            )
                        }
                    }
                    info.state.isFinished -> {
                        when (info.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                _state.update { state ->
                                    state.copy(
                                        completed = state.completed + model.id,
                                        progress = state.progress + (model.id to 1f)
                                    )
                                }
                                checkAllComplete()
                            }
                            WorkInfo.State.FAILED -> {
                                _state.update { state ->
                                    state.copy(
                                        errors = state.errors + (model.id to context.getString(R.string.model_download_failed)),
                                        isDownloading = false
                                    )
                                }
                                Log.e("ModelDownload", "Failed to download ${model.id}")
                            }
                            else -> { /* CANCELLED */ }
                        }
                        observer?.let { obs -> liveData.removeObserver(obs) }
                    }
                }
            }
        }
        liveData.observeForever(observer)
    }

    private fun checkAllComplete() {
        if (_state.value.allRequiredComplete) {
            _state.update { it.copy(isDownloading = false) }
        }
    }

    fun isModelDownloaded(modelId: String): Boolean {
        val model = (REQUIRED_MODELS + OPTIONAL_MODELS).firstOrNull { it.id == modelId }
            ?: return false
        return File(modelsDir, model.fileName).exists()
    }

    fun getModelPath(modelId: String): String? {
        val model = (REQUIRED_MODELS + OPTIONAL_MODELS).firstOrNull { it.id == modelId }
            ?: return null
        val file = File(modelsDir, model.fileName)
        return if (file.exists()) file.absolutePath else null
    }

    fun getTotalRequiredSizeMB(): Int = REQUIRED_MODELS.sumOf { it.sizeMB }
}
