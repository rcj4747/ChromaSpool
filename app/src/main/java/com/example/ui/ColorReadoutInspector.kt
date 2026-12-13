package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.color.CalibrationStatus
import com.example.color.ColorFormat
import com.example.color.ColorMeasurement
import com.example.color.SampleRadius
import com.example.color.WhiteBalanceShift
import com.example.color.WhiteReferenceMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDiagnosticColors

@Composable
fun ColorReadoutInspector(
    measurement: ColorMeasurement,
    selectedColorFormat: ColorFormat,
    whiteReferenceMode: WhiteReferenceMode,
    sampleRadius: SampleRadius,
    onCycleColorFormat: () -> Unit,
    onWhiteReferenceModeChange: (WhiteReferenceMode) -> Unit,
    onSampleRadiusChange: (SampleRadius) -> Unit,
    onCopyActiveValue: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Compact Split Swatch + Single-Row Color Value (with Copy + Format Switch button)
        CompactSwatchAndSingleRowReadout(
            measurement = measurement,
            selectedFormat = selectedColorFormat,
            onCopy = {
                onCopyActiveValue(
                    selectedColorFormat.label,
                    measurement.clipboardValue(selectedColorFormat)
                )
            },
            onCycleFormat = onCycleColorFormat
        )

        // 2. Single-Row Calibration Diagnostics Strip (Locked / Clipped / Shift)
        CalibrationDiagnosticsRow(measurement = measurement)

        // 3. White Reference Preset Selector (Photo Card 92% / Pure White 100% / Printer Paper)
        WhiteReferenceSelectorCard(
            selectedMode = whiteReferenceMode,
            onSelectMode = onWhiteReferenceModeChange
        )

        // 4. Compact Sample Area Radius Row (Small / Medium / Large)
        SampleRadiusSelectorCard(
            selectedRadius = sampleRadius,
            onSelectRadius = onSampleRadiusChange
        )
    }
}

@Composable
private fun CompactSwatchAndSingleRowReadout(
    measurement: ColorMeasurement,
    selectedFormat: ColorFormat,
    onCopy: () -> Unit,
    onCycleFormat: () -> Unit
) {
    val correctedColor = measurement.filamentCorrected.toComposeColor()
    val rawColor = measurement.filamentRaw.toComposeColor()
    val correctedInk = contrastInkFor(correctedColor)
    val rawInk = contrastInkFor(rawColor)

    val formattedValue = measurement.displayValue(selectedFormat)
    val copyCd = stringResource(R.string.cd_copy_value, selectedFormat.label)
    val switchCd = stringResource(R.string.cd_switch_color_format)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sleek Split Swatch Strip: White-Balanced (74%) vs Raw (26%)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.74f)
                        .fillMaxHeight()
                        .background(correctedColor)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("corrected_color_swatch"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = stringResource(R.string.swatch_corrected_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = correctedInk.copy(alpha = 0.9f)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(0.26f)
                        .fillMaxHeight()
                        .background(rawColor)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("raw_color_swatch"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = stringResource(R.string.swatch_raw_label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = rawInk.copy(alpha = 0.88f)
                    )
                }
            }

            // Single Collapsed Color Readout Row: [Value] ... [Copy Icon] [Format Switch Pill]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCopy)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = selectedFormat.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = formattedValue,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (selectedFormat == ColorFormat.HEX) 20.sp else 16.sp,
                        letterSpacing = 0.3.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("active_color_value_text")
                    )
                }

                // Compact Copy Button right next to value
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("copy_active_color_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = copyCd,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Compact Format Switch Button (cycles HEX -> RGB -> HSL -> CMYK)
                Surface(
                    onClick = onCycleFormat,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = switchCd }
                        .testTag("switch_color_format_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedFormat.next().label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationDiagnosticsRow(measurement: ColorMeasurement) {
    val diagnostics = LocalDiagnosticColors.current
    val isOptimal = measurement.calibrationStatus == CalibrationStatus.OPTIMAL
    var showDetailModal by rememberSaveable { mutableStateOf(false) }

    val statusText = when (measurement.calibrationStatus) {
        CalibrationStatus.OPTIMAL -> stringResource(R.string.diag_optimal)
        CalibrationStatus.CLIPPED_HIGHLIGHTS -> stringResource(R.string.diag_clipped)
        CalibrationStatus.UNDEREXPOSED -> stringResource(R.string.diag_underexposed)
        CalibrationStatus.HIGH_VARIANCE -> stringResource(R.string.diag_high_variance)
    }

    val statusDetail = when (measurement.calibrationStatus) {
        CalibrationStatus.OPTIMAL -> stringResource(R.string.diag_optimal_detail)
        CalibrationStatus.CLIPPED_HIGHLIGHTS -> stringResource(R.string.diag_clipped_detail)
        CalibrationStatus.UNDEREXPOSED -> stringResource(R.string.diag_underexposed_detail)
        CalibrationStatus.HIGH_VARIANCE -> stringResource(R.string.diag_high_variance_detail)
    }

    val shiftText = when (measurement.shift) {
        WhiteBalanceShift.NEUTRAL -> stringResource(R.string.wb_shift_neutral)
        WhiteBalanceShift.WARM_CORRECTED -> stringResource(R.string.wb_shift_warm)
        WhiteBalanceShift.COOL_CORRECTED -> stringResource(R.string.wb_shift_cool)
        WhiteBalanceShift.GREEN_CORRECTED -> stringResource(R.string.wb_shift_green)
        WhiteBalanceShift.MAGENTA_CORRECTED -> stringResource(R.string.wb_shift_magenta)
    }

    val containerColor = if (isOptimal) diagnostics.optimalContainer else diagnostics.warningContainer
    val accentColor = if (isOptimal) diagnostics.optimal else diagnostics.warning
    val infoCd = stringResource(R.string.cd_calibration_info)

    Surface(
        onClick = { showDetailModal = true },
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .semantics { contentDescription = infoCd }
            .testTag("calibration_diagnostic_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isOptimal) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(measurement.whiteReferenceRaw.toComposeColor())
                    .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape)
            )
            Text(
                text = shiftText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(16.dp)
                    .testTag("calibration_info_icon")
            )
        }
    }

    if (showDetailModal) {
        AlertDialog(
            onDismissRequest = { showDetailModal = false },
            icon = {
                Icon(
                    imageVector = if (isOptimal) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = accentColor
                )
            },
            title = {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = statusDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(measurement.whiteReferenceRaw.toComposeColor())
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.ref_rgb_readout,
                                        measurement.whiteReferenceRaw.r,
                                        measurement.whiteReferenceRaw.g,
                                        measurement.whiteReferenceRaw.b
                                    ),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = shiftText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showDetailModal = false },
                    modifier = Modifier.testTag("calibration_modal_dismiss_button")
                ) {
                    Text(text = stringResource(R.string.action_got_it))
                }
            }
        )
    }
}

@Composable
internal fun WhiteReferenceSelectorCard(
    selectedMode: WhiteReferenceMode,
    onSelectMode: (WhiteReferenceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.white_ref_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReferenceModeOptionTile(
                    title = stringResource(R.string.white_ref_white_card),
                    subtitle = stringResource(R.string.white_ref_white_card_detail),
                    selected = selectedMode == WhiteReferenceMode.WHITE_CARD,
                    onClick = { onSelectMode(WhiteReferenceMode.WHITE_CARD) },
                    tag = "ref_mode_white_card",
                    modifier = Modifier.weight(1f)
                )
                ReferenceModeOptionTile(
                    title = stringResource(R.string.white_ref_gray_card),
                    subtitle = stringResource(R.string.white_ref_gray_card_detail),
                    selected = selectedMode == WhiteReferenceMode.GRAY_CARD,
                    onClick = { onSelectMode(WhiteReferenceMode.GRAY_CARD) },
                    tag = "ref_mode_gray_card",
                    modifier = Modifier.weight(1f)
                )
                ReferenceModeOptionTile(
                    title = stringResource(R.string.white_ref_printer_paper),
                    subtitle = stringResource(R.string.white_ref_printer_paper_detail),
                    selected = selectedMode == WhiteReferenceMode.PRINTER_PAPER,
                    onClick = { onSelectMode(WhiteReferenceMode.PRINTER_PAPER) },
                    tag = "ref_mode_printer_paper",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ReferenceModeOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SampleRadiusSelectorCard(
    selectedRadius: SampleRadius,
    onSelectRadius: (SampleRadius) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.sample_radius_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RadiusChip(
                    label = stringResource(R.string.radius_small),
                    selected = selectedRadius == SampleRadius.SMALL,
                    onClick = { onSelectRadius(SampleRadius.SMALL) },
                    tag = "radius_small_chip"
                )
                RadiusChip(
                    label = stringResource(R.string.radius_medium),
                    selected = selectedRadius == SampleRadius.MEDIUM,
                    onClick = { onSelectRadius(SampleRadius.MEDIUM) },
                    tag = "radius_medium_chip"
                )
                RadiusChip(
                    label = stringResource(R.string.radius_large),
                    selected = selectedRadius == SampleRadius.LARGE,
                    onClick = { onSelectRadius(SampleRadius.LARGE) },
                    tag = "radius_large_chip"
                )
            }
        }
    }
}

@Composable
private fun RadiusChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg
        )
    }
}

private fun contrastInkFor(background: Color): Color {
    return if (background.luminance() > 0.42f) {
        Color(0xFF121315)
    } else {
        Color(0xFFF7F8FA)
    }
}
