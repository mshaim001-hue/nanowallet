package com.nanowallet.app.ai

import android.util.Log
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.OnDeviceExtension
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface NanoState {
    data object Checking : NanoState
    data object Unavailable : NanoState
    data object Downloadable : NanoState
    data class Downloading(val bytes: Long?) : NanoState
    data object Available : NanoState
    data class Failed(val message: String) : NanoState
}

/**
 * Checks / downloads the on-device Gemini Nano model (managed by AICore) at app start, as the
 * Firebase AI Logic hybrid guide recommends, so that PREFER_ON_DEVICE can actually run on-device.
 * On unsupported phones the state is [NanoState.Unavailable] and the SDK uses the cloud model.
 *
 * Uses the model's [OnDeviceExtension] (the non-deprecated API from `firebase-ai`).
 */
@OptIn(PublicPreviewAPI::class)
class OnDeviceModelManager(private val extension: OnDeviceExtension?) {
    private val _state = MutableStateFlow<NanoState>(NanoState.Checking)
    val state: StateFlow<NanoState> = _state.asStateFlow()

    suspend fun refreshAndDownloadIfNeeded() {
        val ext = extension
        if (ext == null) {
            _state.value = NanoState.Unavailable
            return
        }
        try {
            when (ext.checkStatus()) {
                OnDeviceModelStatus.AVAILABLE -> _state.value = NanoState.Available
                OnDeviceModelStatus.DOWNLOADING -> _state.value = NanoState.Downloading(null)
                OnDeviceModelStatus.DOWNLOADABLE -> download(ext)
                else -> _state.value = NanoState.Unavailable
            }
        } catch (t: Throwable) {
            Log.w(TAG, "On-device status check failed", t)
            _state.value = NanoState.Failed(t.message ?: t.javaClass.simpleName)
        }
    }

    private suspend fun download(ext: OnDeviceExtension) {
        _state.value = NanoState.Downloading(0)
        ext.download().collect { status ->
            _state.value = when (status) {
                is DownloadStatus.DownloadStarted -> NanoState.Downloading(0)
                is DownloadStatus.DownloadInProgress -> NanoState.Downloading(status.totalBytesDownloaded)
                is DownloadStatus.DownloadCompleted -> NanoState.Available
                is DownloadStatus.DownloadFailed -> NanoState.Failed("download failed")
                else -> _state.value
            }
        }
    }

    private companion object {
        const val TAG = "NanoWallet.Nano"
    }
}
