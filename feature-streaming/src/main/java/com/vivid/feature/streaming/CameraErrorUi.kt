package com.vivid.feature.streaming

import androidx.annotation.StringRes

/**
 * UI-safe camera failure description exposed by [StreamingEngine.cameraErrorUi].
 */
data class CameraErrorUi(
    @StringRes val messageRes: Int,
    val detail: String = "",
)
