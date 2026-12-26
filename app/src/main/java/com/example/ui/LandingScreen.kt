package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.color.WhiteReferenceMode

@Composable
fun LandingScreen(
    selectedReferenceMode: WhiteReferenceMode,
    onWhiteReferenceModeChange: (WhiteReferenceMode) -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoColumn = maxWidth >= 680.dp || (maxWidth >= 580.dp && maxWidth > maxHeight)
        val availableHeight = maxHeight
        val isCompactHeight = availableHeight < 480.dp

        if (isTwoColumn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1080.dp)
                        .testTag("landing_two_column_layout"),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left column: Hero graphic + title & description
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 8.dp)
                    ) {
                        val heroImageHeight = if (isCompactHeight) {
                            (availableHeight * 0.56f).coerceIn(130.dp, 210.dp)
                        } else {
                            null
                        }
                        HeroStudioCard(
                            imageHeight = heroImageHeight,
                            compact = isCompactHeight,
                            cropSides = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Right column: Reference card chooser, Take/Choose photo buttons, and 3-step guide
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WhiteReferenceSelectorCard(
                            selectedMode = selectedReferenceMode,
                            onSelectMode = onWhiteReferenceModeChange,
                            modifier = Modifier.fillMaxWidth()
                        )

                        PrimaryPhotoActionRow(
                            onTakePhoto = onTakePhoto,
                            onChoosePhoto = onChoosePhoto,
                            compactHeight = isCompactHeight,
                            modifier = Modifier.fillMaxWidth()
                        )

                        WorkflowStepsCard(
                            compact = isCompactHeight,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            val scrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 580.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HeroStudioCard(
                        imageHeight = null,
                        compact = false,
                        cropSides = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    WhiteReferenceSelectorCard(
                        selectedMode = selectedReferenceMode,
                        onSelectMode = onWhiteReferenceModeChange,
                        modifier = Modifier.fillMaxWidth()
                    )

                    PrimaryPhotoActionRow(
                        onTakePhoto = onTakePhoto,
                        onChoosePhoto = onChoosePhoto,
                        compactHeight = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    WorkflowStepsCard(
                        compact = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun HeroStudioCard(
    imageHeight: Dp?,
    compact: Boolean,
    cropSides: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("landing_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column {
            val imageBoxModifier = if (imageHeight != null) {
                Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.5f)
            }

            Box(
                modifier = imageBoxModifier
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797190588905),
                    contentDescription = stringResource(R.string.landing_hero_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (cropSides) {
                                // Trim empty concrete margins on left/right of the 16:9 photo and
                                // center vertically on the spool + white card (source y ≈ 0.58).
                                Modifier.graphicsLayer {
                                    val zoom = 1.34f
                                    scaleX = zoom
                                    scaleY = zoom
                                    val renderedHeight = maxOf(size.height, size.width * (9f / 16f))
                                    val maxVerticalShift = ((renderedHeight * zoom) - size.height) / 2f
                                    if (maxVerticalShift > 0f) {
                                        translationY = (-0.08f * renderedHeight * zoom)
                                            .coerceIn(-maxVerticalShift, maxVerticalShift)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                )
                // Subtle bottom scrim for badge contrast
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x88121315))
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC141517),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(if (compact) 10.dp else 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.landing_tagline),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(
                    horizontal = if (compact) 16.dp else 18.dp,
                    vertical = if (compact) 12.dp else 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.landing_headline),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.landing_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PrimaryPhotoActionRow(
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    compactHeight: Boolean,
    modifier: Modifier = Modifier
) {
    val minButtonHeight = if (compactHeight) 50.dp else 56.dp
    val buttonPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onTakePhoto,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = minButtonHeight)
                .testTag("take_photo_button"),
            shape = RoundedCornerShape(16.dp),
            contentPadding = buttonPadding
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_take_photo),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onChoosePhoto,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = minButtonHeight)
                .testTag("choose_photo_button"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
            contentPadding = buttonPadding
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_choose_photo),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WorkflowStepsCard(
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
        ) {
            WorkflowStepRow(
                icon = Icons.Outlined.WbSunny,
                title = stringResource(R.string.step_one_title),
                description = stringResource(R.string.step_one_desc)
            )
            WorkflowStepRow(
                icon = Icons.Outlined.CenterFocusStrong,
                title = stringResource(R.string.step_two_title),
                description = stringResource(R.string.step_two_desc)
            )
            WorkflowStepRow(
                icon = Icons.Outlined.ContentCopy,
                title = stringResource(R.string.step_three_title),
                description = stringResource(R.string.step_three_desc)
            )
        }
    }
}

@Composable
private fun WorkflowStepRow(
    icon: ImageVector,
    title: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
