/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.model

import xyz.simoneesposito.openassistant.R

data class ModelInfo(
    val id: String,
    val name: String,
    val descriptionRes: Int,
    val sizeMB: Int,
    val url: String,
    val fileName: String,
    val required: Boolean = true
)

val REQUIRED_MODELS = listOf(
    ModelInfo(
        id = "vosk_model",
        name = "Vosk Speech Model",
        descriptionRes = R.string.model_desc_vosk,
        sizeMB = 128,
        url = "https://alphacephei.com/vosk/models/vosk-model-en-us-0.22-lgraph.zip",
        fileName = "vosk_model.zip",
        required = true
    ),
    ModelInfo(
        id = "gemma3_1b",
        name = "Gemma 3 1B IT",
        descriptionRes = R.string.model_desc_gemma3_1b,
        sizeMB = 586,
        url = "https://huggingface.co/lotapa/gemma3-1b-it-int4.litertlm/resolve/main/gemma3-1b-it-int4.litertlm",
        fileName = "gemma3_1b.litertlm",
        required = true
    ),
    ModelInfo(
        id = "fastvlm_05b",
        name = "FastVLM 0.5B Vision",
        descriptionRes = R.string.model_desc_fastvlm_05b,
        sizeMB = 1103,
        url = "https://huggingface.co/litert-community/FastVLM-0.5B/resolve/main/FastVLM-0.5B.litertlm",
        fileName = "fastvlm_05b.litertlm",
        required = true
    )
)

val OPTIONAL_MODELS = emptyList<ModelInfo>()
