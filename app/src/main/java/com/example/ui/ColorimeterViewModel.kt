package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.color.BitmapLoader
import com.example.color.ColorFormat
import com.example.color.ColorMeasurement
import com.example.color.ColorScienceEngine
import com.example.color.NormalizedPoint
import com.example.color.ReticleTarget
import com.example.color.SampleRadius
import com.example.color.WhiteReferenceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ColorimeterUiState {
    data object Empty : ColorimeterUiState
    data object Loading : ColorimeterUiState
    data class Error(val messageRes: Int) : ColorimeterUiState
    data class Measuring(
        val workingImageBitmap: ImageBitmap,
        val imageWidth: Int,
        val imageHeight: Int,
        val balancedPreviewBitmap: ImageBitmap?,
        val showBalancedPreview: Boolean,
        val isComputingPreview: Boolean,
        val whitePoint: NormalizedPoint,
        val filamentPoint: NormalizedPoint,
        val sampleRadius: SampleRadius,
        val whiteReferenceMode: WhiteReferenceMode,
        val selectedColorFormat: ColorFormat,
        val activeDragTarget: ReticleTarget,
        val hasInteractedWithReticles: Boolean,
        val measurement: ColorMeasurement
    ) : ColorimeterUiState
}

class ColorimeterViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<ColorimeterUiState>(ColorimeterUiState.Empty)
    val uiState: StateFlow<ColorimeterUiState> = _uiState.asStateFlow()

    private val _whiteReferenceMode = MutableStateFlow(WhiteReferenceMode.WHITE_CARD)
    val whiteReferenceMode: StateFlow<WhiteReferenceMode> = _whiteReferenceMode.asStateFlow()

    private var workingBitmap: Bitmap? = null
    private var previewSourceBitmap: Bitmap? = null
    private var previewJob: Job? = null
    private var loadJob: Job? = null

    fun loadPhoto(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        loadJob?.cancel()
        previewJob?.cancel()

        val previousState = _uiState.value as? ColorimeterUiState.Measuring
        val preservedRadius = previousState?.sampleRadius ?: SampleRadius.MEDIUM
        val preservedFormat = previousState?.selectedColorFormat ?: ColorFormat.HEX
        val preservedMode = _whiteReferenceMode.value

        _uiState.value = ColorimeterUiState.Loading

        loadJob = viewModelScope.launch {
            val buffers = BitmapLoader.loadPhotoBuffers(appContext, uri)
            if (buffers == null) {
                _uiState.value = ColorimeterUiState.Error(R.string.error_load_photo)
                return@launch
            }

            workingBitmap = buffers.workingBitmap
            previewSourceBitmap = buffers.previewSourceBitmap

            val initialWhite = DEFAULT_WHITE_POINT
            val initialFilament = DEFAULT_FILAMENT_POINT

            val initialMeasurement = withContext(Dispatchers.Default) {
                ColorScienceEngine.measure(
                    bitmap = buffers.workingBitmap,
                    whitePoint = initialWhite,
                    filamentPoint = initialFilament,
                    sampleRadius = preservedRadius,
                    referenceMode = preservedMode
                )
            }

            _uiState.value = ColorimeterUiState.Measuring(
                workingImageBitmap = buffers.workingBitmap.asImageBitmap(),
                imageWidth = buffers.workingBitmap.width,
                imageHeight = buffers.workingBitmap.height,
                balancedPreviewBitmap = null,
                showBalancedPreview = false,
                isComputingPreview = false,
                whitePoint = initialWhite,
                filamentPoint = initialFilament,
                sampleRadius = preservedRadius,
                whiteReferenceMode = preservedMode,
                selectedColorFormat = preservedFormat,
                activeDragTarget = ReticleTarget.NONE,
                hasInteractedWithReticles = false,
                measurement = initialMeasurement
            )
        }
    }

    fun onReticleDragStart(target: ReticleTarget) {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        _uiState.value = current.copy(
            activeDragTarget = target,
            hasInteractedWithReticles = true
        )
    }

    fun onReticleMove(target: ReticleTarget, newPoint: NormalizedPoint) {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val bmp = workingBitmap ?: return
        val clamped = newPoint.clamped()

        val updatedWhite = if (target == ReticleTarget.WHITE_CARD) clamped else current.whitePoint
        val updatedFilament = if (target == ReticleTarget.FILAMENT) clamped else current.filamentPoint

        val updatedMeasurement = ColorScienceEngine.measure(
            bitmap = bmp,
            whitePoint = updatedWhite,
            filamentPoint = updatedFilament,
            sampleRadius = current.sampleRadius,
            referenceMode = current.whiteReferenceMode
        )

        _uiState.value = current.copy(
            whitePoint = updatedWhite,
            filamentPoint = updatedFilament,
            activeDragTarget = target,
            hasInteractedWithReticles = true,
            measurement = updatedMeasurement,
            balancedPreviewBitmap = if (target == ReticleTarget.WHITE_CARD) {
                null
            } else {
                current.balancedPreviewBitmap
            }
        )
    }

    fun onReticleDragEnd() {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val wasDraggingWhite = current.activeDragTarget == ReticleTarget.WHITE_CARD
        _uiState.value = current.copy(activeDragTarget = ReticleTarget.NONE)
        if (wasDraggingWhite && current.showBalancedPreview) {
            regenerateBalancedPreview()
        }
    }

    fun onSampleRadiusChange(radius: SampleRadius) {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val bmp = workingBitmap ?: return
        if (current.sampleRadius == radius) return

        val updatedMeasurement = ColorScienceEngine.measure(
            bitmap = bmp,
            whitePoint = current.whitePoint,
            filamentPoint = current.filamentPoint,
            sampleRadius = radius,
            referenceMode = current.whiteReferenceMode
        )

        _uiState.value = current.copy(
            sampleRadius = radius,
            measurement = updatedMeasurement,
            balancedPreviewBitmap = null
        )

        if (current.showBalancedPreview) {
            regenerateBalancedPreview()
        }
    }

    fun onWhiteReferenceModeChange(mode: WhiteReferenceMode) {
        _whiteReferenceMode.value = mode
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val bmp = workingBitmap ?: return
        if (current.whiteReferenceMode == mode) return

        val updatedMeasurement = ColorScienceEngine.measure(
            bitmap = bmp,
            whitePoint = current.whitePoint,
            filamentPoint = current.filamentPoint,
            sampleRadius = current.sampleRadius,
            referenceMode = mode
        )

        _uiState.value = current.copy(
            whiteReferenceMode = mode,
            measurement = updatedMeasurement,
            balancedPreviewBitmap = null
        )

        if (current.showBalancedPreview) {
            regenerateBalancedPreview()
        }
    }

    fun onCycleColorFormat() {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        _uiState.value = current.copy(selectedColorFormat = current.selectedColorFormat.next())
    }

    fun onToggleBalancedPreview(showBalanced: Boolean) {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        if (current.showBalancedPreview == showBalanced) return

        _uiState.value = current.copy(showBalancedPreview = showBalanced)

        if (showBalanced && current.balancedPreviewBitmap == null) {
            regenerateBalancedPreview()
        }
    }

    fun resetReticles() {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val bmp = workingBitmap ?: return

        val updatedMeasurement = ColorScienceEngine.measure(
            bitmap = bmp,
            whitePoint = DEFAULT_WHITE_POINT,
            filamentPoint = DEFAULT_FILAMENT_POINT,
            sampleRadius = current.sampleRadius,
            referenceMode = current.whiteReferenceMode
        )

        _uiState.value = current.copy(
            whitePoint = DEFAULT_WHITE_POINT,
            filamentPoint = DEFAULT_FILAMENT_POINT,
            measurement = updatedMeasurement,
            balancedPreviewBitmap = null
        )

        if (current.showBalancedPreview) {
            regenerateBalancedPreview()
        }
    }

    fun clearPhoto() {
        loadJob?.cancel()
        previewJob?.cancel()
        workingBitmap = null
        previewSourceBitmap = null
        _uiState.value = ColorimeterUiState.Empty
    }

    private fun regenerateBalancedPreview() {
        val current = _uiState.value as? ColorimeterUiState.Measuring ?: return
        val working = workingBitmap ?: return
        val previewSrc = previewSourceBitmap ?: return

        previewJob?.cancel()
        _uiState.value = current.copy(isComputingPreview = true)

        val whitePt = current.whitePoint
        val radius = current.sampleRadius
        val refMode = current.whiteReferenceMode

        previewJob = viewModelScope.launch {
            val balanced = withContext(Dispatchers.Default) {
                ColorScienceEngine.createWhiteBalancedPreview(
                    previewSource = previewSrc,
                    whiteReferenceBitmap = working,
                    whitePoint = whitePt,
                    sampleRadius = radius,
                    referenceMode = refMode
                ).asImageBitmap()
            }

            val latest = _uiState.value as? ColorimeterUiState.Measuring ?: return@launch
            _uiState.value = latest.copy(
                balancedPreviewBitmap = balanced,
                isComputingPreview = false
            )
        }
    }

    companion object {
        val DEFAULT_WHITE_POINT = NormalizedPoint(0.24f, 0.78f)
        val DEFAULT_FILAMENT_POINT = NormalizedPoint(0.55f, 0.46f)
    }
}
