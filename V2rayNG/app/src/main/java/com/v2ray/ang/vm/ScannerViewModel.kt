package com.v2ray.ang.vm

import android.app.Application
import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.ScannerUiState
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.QRCodeDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ScannerViewModel(application: Application) : BaseViewModel(application) {

    sealed interface ScannerViewModelEvent : ViewModelEvent {
        data class ScanResult(val text: String) : ScannerViewModelEvent
    }

    private val _scanState = MutableStateFlow(ScannerUiState.IDLE)
    val scanState: StateFlow<ScannerUiState> = _scanState.asStateFlow()

    fun startScan() {
        _scanState.value = ScannerUiState.ACTIVE
    }

    fun stopScan() {
        _scanState.value = ScannerUiState.IDLE
    }

    private var galleryJob: Job? = null

    fun decodeQrCodeFromUri(uri: Uri, contentResolver: ContentResolver) {
        galleryJob?.cancel()
        galleryJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
                val text = try { QRCodeDecoder.syncDecodeQRCode(bitmap) } finally { bitmap?.recycle() }
                if (text.isNullOrEmpty()) {
                    toast(R.string.toast_decoding_failed)
                    startScan()
                } else {
                    _viewModelEvent.send(ScannerViewModelEvent.ScanResult(text))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to decode QR code from file", e)
                toast(R.string.toast_decoding_failed)
                startScan()
            }
        }
    }
}
