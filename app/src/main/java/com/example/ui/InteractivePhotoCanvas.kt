package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.color.ColorScienceEngine
import com.example.color.NormalizedPoint
import com.example.color.ReticleTarget
import com.example.color.SampleRadius
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun InteractivePhotoCanvas(
    state: ColorimeterUiState.Measuring,
    onReticleDragStart: (ReticleTarget) -> Unit,
    onReticleMove: (ReticleTarget, NormalizedPoint) -> Unit,
    onReticleDragEnd: () -> Unit,
    onToggleBalancedPreview: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val currentWhitePoint by rememberUpdatedState(state.whitePoint)
    val currentFilamentPoint by rememberUpdatedState(state.filamentPoint)
    val currentOnDragStart by rememberUpdatedState(onReticleDragStart)
    val currentOnMove by rememberUpdatedState(onReticleMove)
    val currentOnDragEnd by rememberUpdatedState(onReticleDragEnd)

    val displayBitmap: ImageBitmap = if (state.showBalancedPreview && state.balancedPreviewBitmap != null) {
        state.balancedPreviewBitmap
    } else {
        state.workingImageBitmap
    }

    Surface(
        modifier = modifier.clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_measurement_canvas")
        ) {
            val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val imageRect = computeFitRect(
                imageWidth = state.imageWidth.toFloat(),
                imageHeight = state.imageHeight.toFloat(),
                containerWidth = containerW,
                containerHeight = containerH
            )
            val currentImageRect by rememberUpdatedState(imageRect)
            val hitRadiusPx = with(density) { 56.dp.toPx() }

            val whitePx = Offset(
                x = imageRect.left + state.whitePoint.x * imageRect.width,
                y = imageRect.top + state.whitePoint.y * imageRect.height
            )
            val filamentPx = Offset(
                x = imageRect.left + state.filamentPoint.x * imageRect.width,
                y = imageRect.top + state.filamentPoint.y * imageRect.height
            )

            val effectiveImgRadiusPx = ColorScienceEngine.effectivePixelRadius(
                imageWidth = state.imageWidth,
                imageHeight = state.imageHeight,
                sampleRadius = state.sampleRadius
            ).toFloat()
            val targetDisplayedSampleRadiusPx =
                (effectiveImgRadiusPx / state.imageWidth.toFloat().coerceAtLeast(1f) * imageRect.width)
                    .coerceIn(with(density) { 2.dp.toPx() }, with(density) { 21.dp.toPx() })
            val displayedSampleRadiusPx by animateFloatAsState(
                targetValue = targetDisplayedSampleRadiusPx,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "sample_radius_anim"
            )

            // Photo rendering + precision reticle touch handler
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val rect = currentImageRect
                            val wPos = Offset(
                                rect.left + currentWhitePoint.x * rect.width,
                                rect.top + currentWhitePoint.y * rect.height
                            )
                            val fPos = Offset(
                                rect.left + currentFilamentPoint.x * rect.width,
                                rect.top + currentFilamentPoint.y * rect.height
                            )
                            val distW = hypot(down.position.x - wPos.x, down.position.y - wPos.y)
                            val distF = hypot(down.position.x - fPos.x, down.position.y - fPos.y)

                            val selectedTarget = when {
                                distW <= hitRadiusPx && distF <= hitRadiusPx -> {
                                    if (distW <= distF) ReticleTarget.WHITE_CARD else ReticleTarget.FILAMENT
                                }
                                distW <= hitRadiusPx -> ReticleTarget.WHITE_CARD
                                distF <= hitRadiusPx -> ReticleTarget.FILAMENT
                                else -> ReticleTarget.NONE
                            }

                            if (selectedTarget != ReticleTarget.NONE) {
                                down.consume()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnDragStart(selectedTarget)

                                val initialAnchor = if (selectedTarget == ReticleTarget.WHITE_CARD) wPos else fPos
                                var activePos = initialAnchor

                                drag(down.id) { change ->
                                    val delta = change.position - change.previousPosition
                                    change.consume()
                                    activePos = Offset(
                                        x = (activePos.x + delta.x).coerceIn(rect.left, rect.right),
                                        y = (activePos.y + delta.y).coerceIn(rect.top, rect.bottom)
                                    )
                                    val normX = ((activePos.x - rect.left) / rect.width).coerceIn(0.01f, 0.99f)
                                    val normY = ((activePos.y - rect.top) / rect.height).coerceIn(0.01f, 0.99f)
                                    currentOnMove(selectedTarget, NormalizedPoint(normX, normY))
                                }

                                currentOnDragEnd()
                            }
                        }
                    }
            ) {
                drawImage(
                    image = displayBitmap,
                    dstOffset = IntOffset(imageRect.left.roundToInt(), imageRect.top.roundToInt()),
                    dstSize = IntSize(
                        imageRect.width.roundToInt().coerceAtLeast(1),
                        imageRect.height.roundToInt().coerceAtLeast(1)
                    )
                )

                drawReticleOverlay(
                    center = whitePx,
                    sampleRadiusPx = displayedSampleRadiusPx,
                    haloFillColor = state.measurement.whiteReferenceRaw.toComposeColor(),
                    isActive = state.activeDragTarget == ReticleTarget.WHITE_CARD
                )

                drawReticleOverlay(
                    center = filamentPx,
                    sampleRadiusPx = displayedSampleRadiusPx,
                    haloFillColor = state.measurement.filamentCorrected.toComposeColor(),
                    isActive = state.activeDragTarget == ReticleTarget.FILAMENT
                )
            }

            // Crisp W and F badge tags attached to each reticle
            ReticleLabelBadge(
                label = stringResource(R.string.reticle_white_label),
                centerPx = whitePx,
                containerColor = Color(0xFF1A1D21),
                contentColor = Color.White,
                isActive = state.activeDragTarget == ReticleTarget.WHITE_CARD,
                modifier = Modifier.testTag("reticle_white_badge")
            )

            ReticleLabelBadge(
                label = stringResource(R.string.reticle_filament_label),
                centerPx = filamentPx,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                isActive = state.activeDragTarget == ReticleTarget.FILAMENT,
                modifier = Modifier.testTag("reticle_filament_badge")
            )

            // Floating Original / Balanced Preview segmented toggle (top-left)
            PreviewModePill(
                showBalanced = state.showBalancedPreview,
                isComputing = state.isComputingPreview,
                onSelect = onToggleBalancedPreview,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )

            // Subtle first-use instruction pill (hides once user drags a reticle)
            AnimatedVisibility(
                visible = !state.hasInteractedWithReticles && state.activeDragTarget == ReticleTarget.NONE,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC141517),
                    contentColor = Color.White
                ) {
                    Text(
                        text = stringResource(R.string.canvas_hint),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            // 4x Magnified Optical Loupe overlay while dragging either reticle
            val loupeVisible = state.activeDragTarget != ReticleTarget.NONE
            val activeNormPoint = if (state.activeDragTarget == ReticleTarget.WHITE_CARD) {
                state.whitePoint
            } else {
                state.filamentPoint
            }
            val activePx = if (state.activeDragTarget == ReticleTarget.WHITE_CARD) {
                whitePx
            } else {
                filamentPx
            }

            AnimatedVisibility(
                visible = loupeVisible,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                    scaleIn(initialScale = 0.82f, animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                OpticalZoomLoupe(
                    sourceBitmap = displayBitmap,
                    imageWidth = state.imageWidth,
                    imageHeight = state.imageHeight,
                    normalizedPoint = activeNormPoint,
                    reticleCanvasPos = activePx,
                    containerWidth = containerW,
                    containerHeight = containerH,
                    sampleRadius = state.sampleRadius,
                    target = state.activeDragTarget,
                    ringAccentColor = if (state.activeDragTarget == ReticleTarget.WHITE_CARD) {
                        Color.White
                    } else {
                        state.measurement.filamentCorrected.toComposeColor()
                    }
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawReticleOverlay(
    center: Offset,
    sampleRadiusPx: Float,
    haloFillColor: Color,
    isActive: Boolean
) {
    val outerRadius = if (isActive) 28.dp.toPx() else 23.dp.toPx()
    val strokeDark = Color(0xD9101215)
    val strokeLight = Color(0xF5FFFFFF)

    // Soft translucent fill inside active sampling area
    drawCircle(
        color = haloFillColor.copy(alpha = 0.18f),
        radius = sampleRadiusPx,
        center = center
    )

    // Outer shadow/contrast halo
    drawCircle(
        color = strokeDark,
        radius = outerRadius + 2.dp.toPx(),
        center = center,
        style = Stroke(width = 3.dp.toPx())
    )

    // Live color ring
    drawCircle(
        color = haloFillColor,
        radius = outerRadius,
        center = center,
        style = Stroke(width = 4.dp.toPx())
    )

    // Crisp inner white bezel
    drawCircle(
        color = strokeLight,
        radius = outerRadius - 2.dp.toPx(),
        center = center,
        style = Stroke(width = 1.6.dp.toPx())
    )

    // Inner sampling disc boundary
    drawCircle(
        color = strokeDark,
        radius = sampleRadiusPx + 0.75.dp.toPx(),
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
    drawCircle(
        color = strokeLight,
        radius = sampleRadiusPx,
        center = center,
        style = Stroke(width = 1.1.dp.toPx())
    )

    // Precision crosshair ticks outside sampling disc
    val tickInner = (sampleRadiusPx + 3.dp.toPx()).coerceAtMost(outerRadius - 5.dp.toPx())
    val tickOuter = outerRadius - 2.dp.toPx()
    if (tickOuter > tickInner) {
        val dirs = listOf(
            Offset(1f, 0f),
            Offset(-1f, 0f),
            Offset(0f, 1f),
            Offset(0f, -1f)
        )
        dirs.forEach { d ->
            val start = Offset(center.x + d.x * tickInner, center.y + d.y * tickInner)
            val end = Offset(center.x + d.x * tickOuter, center.y + d.y * tickOuter)
            drawLine(
                color = strokeDark,
                start = start,
                end = end,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = strokeLight,
                start = start,
                end = end,
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    // Center pinpoint dot
    drawCircle(color = strokeDark, radius = 2.2.dp.toPx(), center = center)
    drawCircle(color = strokeLight, radius = 1.1.dp.toPx(), center = center)
}

@Composable
private fun ReticleLabelBadge(
    label: String,
    centerPx: Offset,
    containerColor: Color,
    contentColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val badgeOffsetDp by animateDpAsState(
        targetValue = if (isActive) 27.dp else 22.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "badge_offset"
    )
    val density = LocalDensity.current
    val shiftPx = with(density) { badgeOffsetDp.toPx() }
    val halfBadgePx = with(density) { 12.dp.toPx() }

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = (centerPx.x + shiftPx * 0.72f - halfBadgePx).roundToInt(),
                    y = (centerPx.y - shiftPx * 0.72f - halfBadgePx).roundToInt()
                )
            }
            .size(24.dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = contentColor
        )
    }
}

@Composable
private fun OpticalZoomLoupe(
    sourceBitmap: ImageBitmap,
    imageWidth: Int,
    imageHeight: Int,
    normalizedPoint: NormalizedPoint,
    reticleCanvasPos: Offset,
    containerWidth: Float,
    containerHeight: Float,
    sampleRadius: SampleRadius,
    target: ReticleTarget,
    ringAccentColor: Color
) {
    val density = LocalDensity.current
    val loupeDiameter = 128.dp
    val loupeDiameterPx = with(density) { loupeDiameter.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val verticalGapPx = with(density) { 74.dp.toPx() }

    // Smart placement: float directly above fingertip; only shift sideways when near the very top edge
    val preferAboveY = reticleCanvasPos.y - verticalGapPx - loupeDiameterPx / 2f
    val loupeCenterX: Float
    val loupeCenterY: Float

    if (preferAboveY - loupeDiameterPx / 2f >= marginPx) {
        loupeCenterX = reticleCanvasPos.x.coerceIn(
            marginPx + loupeDiameterPx / 2f,
            (containerWidth - marginPx - loupeDiameterPx / 2f).coerceAtLeast(marginPx + loupeDiameterPx / 2f)
        )
        loupeCenterY = preferAboveY
    } else {
        val sideShift = with(density) { 104.dp.toPx() }
        val placeRight = reticleCanvasPos.x < containerWidth * 0.5f
        loupeCenterX = (if (placeRight) reticleCanvasPos.x + sideShift else reticleCanvasPos.x - sideShift)
            .coerceIn(
                marginPx + loupeDiameterPx / 2f,
                (containerWidth - marginPx - loupeDiameterPx / 2f).coerceAtLeast(marginPx + loupeDiameterPx / 2f)
            )
        loupeCenterY = (reticleCanvasPos.y + with(density) { 48.dp.toPx() }).coerceIn(
            marginPx + loupeDiameterPx / 2f,
            (containerHeight - marginPx - loupeDiameterPx / 2f).coerceAtLeast(marginPx + loupeDiameterPx / 2f)
        )
    }

    val topLeftX = (loupeCenterX - loupeDiameterPx / 2f).roundToInt()
    val topLeftY = (loupeCenterY - loupeDiameterPx / 2f).roundToInt()

    val caption = if (target == ReticleTarget.WHITE_CARD) {
        stringResource(R.string.loupe_white_title)
    } else {
        stringResource(R.string.loupe_filament_title)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(topLeftX, topLeftY) }
            .size(loupeDiameter)
            .testTag("optical_zoom_loupe"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF141517))
        ) {
            val circlePath = Path().apply {
                addOval(Rect(Offset.Zero, Size(size.width, size.height)))
            }

            // Always crop using the actual dimensions of sourceBitmap (handles both full working
            // bitmap in Original mode and downscaled preview bitmap in Balanced mode)
            val bmpW = sourceBitmap.width.coerceAtLeast(1)
            val bmpH = sourceBitmap.height.coerceAtLeast(1)
            val minDim = min(bmpW, bmpH).toFloat()
            val cropSpan = (minDim * 0.14f).roundToInt().coerceIn(24, min(bmpW, bmpH))
            val halfSpan = cropSpan / 2

            val bmpCenterX = (normalizedPoint.x * (bmpW - 1)).roundToInt().coerceIn(0, bmpW - 1)
            val bmpCenterY = (normalizedPoint.y * (bmpH - 1)).roundToInt().coerceIn(0, bmpH - 1)

            val srcLeft = (bmpCenterX - halfSpan).coerceIn(0, (bmpW - cropSpan).coerceAtLeast(0))
            val srcTop = (bmpCenterY - halfSpan).coerceIn(0, (bmpH - cropSpan).coerceAtLeast(0))
            val srcW = cropSpan.coerceAtMost(bmpW - srcLeft).coerceAtLeast(1)
            val srcH = cropSpan.coerceAtMost(bmpH - srcTop).coerceAtLeast(1)

            // Keep crosshair aligned to the exact sampled pixel even near image borders
            val relX = ((bmpCenterX - srcLeft).toFloat() / srcW.toFloat()).coerceIn(0f, 1f)
            val relY = ((bmpCenterY - srcTop).toFloat() / srcH.toFloat()).coerceIn(0f, 1f)
            val crosshairCenter = Offset(relX * size.width, relY * size.height)

            clipPath(circlePath) {
                drawImage(
                    image = sourceBitmap,
                    srcOffset = IntOffset(srcLeft, srcTop),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                )

                // Exact 1:1 proportional sampling disc inside 4x magnified view
                val workingRadiusPx = ColorScienceEngine.effectivePixelRadius(
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    sampleRadius = sampleRadius
                ).toFloat()
                val radiusInSourceBmpPx = workingRadiusPx * (bmpW.toFloat() / imageWidth.toFloat().coerceAtLeast(1f))
                val loupeDiscRadius = (radiusInSourceBmpPx / srcW.toFloat() * size.width)
                    .coerceIn(3.dp.toPx(), size.width * 0.44f)

                drawCircle(
                    color = Color(0xCC101215),
                    radius = loupeDiscRadius + 1.dp.toPx(),
                    center = crosshairCenter,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = loupeDiscRadius,
                    center = crosshairCenter,
                    style = Stroke(width = 1.25.dp.toPx())
                )

                // Fine center crosshair
                val arm = 8.dp.toPx()
                drawLine(
                    color = Color(0xCC101215),
                    start = Offset(crosshairCenter.x - arm, crosshairCenter.y),
                    end = Offset(crosshairCenter.x + arm, crosshairCenter.y),
                    strokeWidth = 2.2.dp.toPx()
                )
                drawLine(
                    color = Color(0xCC101215),
                    start = Offset(crosshairCenter.x, crosshairCenter.y - arm),
                    end = Offset(crosshairCenter.x, crosshairCenter.y + arm),
                    strokeWidth = 2.2.dp.toPx()
                )
                drawLine(
                    color = Color.White,
                    start = Offset(crosshairCenter.x - arm, crosshairCenter.y),
                    end = Offset(crosshairCenter.x + arm, crosshairCenter.y),
                    strokeWidth = 1.1.dp.toPx()
                )
                drawLine(
                    color = Color.White,
                    start = Offset(crosshairCenter.x, crosshairCenter.y - arm),
                    end = Offset(crosshairCenter.x, crosshairCenter.y + arm),
                    strokeWidth = 1.1.dp.toPx()
                )
            }

            // Outer metallic optical bezel
            drawCircle(
                color = ringAccentColor,
                radius = size.minDimension / 2f - 2.dp.toPx(),
                style = Stroke(width = 4.dp.toPx())
            )
            drawCircle(
                color = Color(0xE6141517),
                radius = size.minDimension / 2f - 0.5.dp.toPx(),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Compact floating label pill tucked at bottom of loupe
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xE6141517),
            contentColor = Color.White,
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PreviewModePill(
    showBalanced: Boolean,
    isComputing: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.preview_toggle_cd)
    Surface(
        modifier = modifier
            .semantics { contentDescription = cd }
            .testTag("preview_mode_toggle"),
        shape = RoundedCornerShape(999.dp),
        color = Color(0xD916181C),
        border = BorderStroke(1.dp, Color(0x33FFFFFF))
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PreviewOptionChip(
                text = stringResource(R.string.preview_original),
                selected = !showBalanced,
                isLoading = false,
                onClick = { onSelect(false) },
                tag = "preview_original_button"
            )
            PreviewOptionChip(
                text = stringResource(R.string.preview_balanced),
                selected = showBalanced,
                isLoading = isComputing && showBalanced,
                onClick = { onSelect(true) },
                tag = "preview_balanced_button"
            )
        }
    }
}

@Composable
private fun PreviewOptionChip(
    text: String,
    selected: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFFD6DAE0)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.6.dp,
                color = fg
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg
        )
    }
}

internal fun computeFitRect(
    imageWidth: Float,
    imageHeight: Float,
    containerWidth: Float,
    containerHeight: Float
): Rect {
    if (imageWidth <= 0f || imageHeight <= 0f || containerWidth <= 0f || containerHeight <= 0f) {
        return Rect(0f, 0f, containerWidth, containerHeight)
    }
    val imageAspect = imageWidth / imageHeight
    val containerAspect = containerWidth / containerHeight

    val drawnW: Float
    val drawnH: Float
    if (imageAspect > containerAspect) {
        drawnW = containerWidth
        drawnH = containerWidth / imageAspect
    } else {
        drawnH = containerHeight
        drawnW = containerHeight * imageAspect
    }
    val left = (containerWidth - drawnW) / 2f
    val top = (containerHeight - drawnH) / 2f
    return Rect(left, top, left + drawnW, top + drawnH)
}
