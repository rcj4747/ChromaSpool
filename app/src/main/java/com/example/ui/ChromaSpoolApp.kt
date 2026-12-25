package com.example.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.color.BitmapLoader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChromaSpoolApp(
    viewModel: ColorimeterViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedReferenceMode by viewModel.whiteReferenceMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showTipsSheet by rememberSaveable { mutableStateOf(false) }
    var pendingCaptureUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPhoto(context, uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCaptureUri
        if (success && capturedUri != null) {
            viewModel.loadPhoto(context, capturedUri)
        }
    }

    val launchCamera: () -> Unit = {
        try {
            val uri = BitmapLoader.createCameraCaptureUri(context)
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_camera_unavailable),
                    duration = SnackbarDuration.Short
                )
            }
        } catch (_: Exception) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.snackbar_camera_unavailable),
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val launchPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val copyToClipboard: (String, String) -> Unit = { value, snackbarText ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("ChromaSpool Color", value))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = snackbarText,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Intercept system back when measuring or showing error to return cleanly to landing screen
    BackHandler(enabled = uiState !is ColorimeterUiState.Empty) {
        viewModel.clearPhoto()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    if (uiState !is ColorimeterUiState.Empty) {
                        IconButton(
                            onClick = { viewModel.clearPhoto() },
                            modifier = Modifier.testTag("back_to_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_close_photo)
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    if (uiState is ColorimeterUiState.Measuring) {
                        IconButton(
                            onClick = { viewModel.resetReticles() },
                            modifier = Modifier.testTag("reset_reticles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = stringResource(R.string.cd_reset_reticles)
                            )
                        }
                        IconButton(
                            onClick = launchCamera,
                            modifier = Modifier.testTag("topbar_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = stringResource(R.string.cd_take_new_photo)
                            )
                        }
                        IconButton(
                            onClick = launchPhotoPicker,
                            modifier = Modifier.testTag("topbar_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = stringResource(R.string.cd_choose_new_photo)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showTipsSheet = true },
                        modifier = Modifier.testTag("calibration_tips_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = stringResource(R.string.cd_help_tips)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val current = uiState) {
                ColorimeterUiState.Empty -> {
                    LandingScreen(
                        selectedReferenceMode = selectedReferenceMode,
                        onWhiteReferenceModeChange = viewModel::onWhiteReferenceModeChange,
                        onTakePhoto = launchCamera,
                        onChoosePhoto = launchPhotoPicker
                    )
                }

                ColorimeterUiState.Loading -> {
                    LoadingStateView()
                }

                is ColorimeterUiState.Error -> {
                    ErrorStateView(
                        message = stringResource(current.messageRes),
                        onChooseAnother = launchPhotoPicker
                    )
                }

                is ColorimeterUiState.Measuring -> {
                    MeasuringWorkspace(
                        state = current,
                        onReticleDragStart = viewModel::onReticleDragStart,
                        onReticleMove = viewModel::onReticleMove,
                        onReticleDragEnd = viewModel::onReticleDragEnd,
                        onToggleBalancedPreview = viewModel::onToggleBalancedPreview,
                        onCycleColorFormat = viewModel::onCycleColorFormat,
                        onWhiteReferenceModeChange = viewModel::onWhiteReferenceModeChange,
                        onSampleRadiusChange = viewModel::onSampleRadiusChange,
                        onCopyActiveValue = { _, value ->
                            copyToClipboard(
                                value,
                                context.getString(R.string.snackbar_copied, value)
                            )
                        }
                    )
                }
            }
        }
    }

    if (showTipsSheet) {
        CalibrationTipsSheet(onDismiss = { showTipsSheet = false })
    }
}

@Composable
private fun MeasuringWorkspace(
    state: ColorimeterUiState.Measuring,
    onReticleDragStart: (com.example.color.ReticleTarget) -> Unit,
    onReticleMove: (com.example.color.ReticleTarget, com.example.color.NormalizedPoint) -> Unit,
    onReticleDragEnd: () -> Unit,
    onToggleBalancedPreview: (Boolean) -> Unit,
    onCycleColorFormat: () -> Unit,
    onWhiteReferenceModeChange: (com.example.color.WhiteReferenceMode) -> Unit,
    onSampleRadiusChange: (com.example.color.SampleRadius) -> Unit,
    onCopyActiveValue: (label: String, value: String) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        val isExpandedLayout = maxWidth >= 680.dp
        val availableHeight = maxHeight

        if (isExpandedLayout) {
            // Canonical side-by-side workspace for tablets, foldables, and landscape
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InteractivePhotoCanvas(
                    state = state,
                    onReticleDragStart = onReticleDragStart,
                    onReticleMove = onReticleMove,
                    onReticleDragEnd = onReticleDragEnd,
                    onToggleBalancedPreview = onToggleBalancedPreview,
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                )

                ColorReadoutInspector(
                    measurement = state.measurement,
                    selectedColorFormat = state.selectedColorFormat,
                    whiteReferenceMode = state.whiteReferenceMode,
                    sampleRadius = state.sampleRadius,
                    onCycleColorFormat = onCycleColorFormat,
                    onWhiteReferenceModeChange = onWhiteReferenceModeChange,
                    onSampleRadiusChange = onSampleRadiusChange,
                    onCopyActiveValue = onCopyActiveValue,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                )
            }
        } else {
            // Compact portrait layout: balanced photo canvas + zero-scroll readout dock below
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InteractivePhotoCanvas(
                    state = state,
                    onReticleDragStart = onReticleDragStart,
                    onReticleMove = onReticleMove,
                    onReticleDragEnd = onReticleDragEnd,
                    onToggleBalancedPreview = onToggleBalancedPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                ColorReadoutInspector(
                    measurement = state.measurement,
                    selectedColorFormat = state.selectedColorFormat,
                    whiteReferenceMode = state.whiteReferenceMode,
                    sampleRadius = state.sampleRadius,
                    onCycleColorFormat = onCycleColorFormat,
                    onWhiteReferenceModeChange = onWhiteReferenceModeChange,
                    onSampleRadiusChange = onSampleRadiusChange,
                    onCopyActiveValue = onCopyActiveValue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = availableHeight * 0.56f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LoadingStateView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("loading_photo_view"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.loading_photo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorStateView(
    message: String,
    onChooseAnother: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("error_photo_view"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onChooseAnother,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("error_retry_button")
            ) {
                Text(text = stringResource(R.string.action_try_again))
            }
        }
    }
}
