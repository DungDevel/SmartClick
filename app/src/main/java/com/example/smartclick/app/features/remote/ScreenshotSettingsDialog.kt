
package com.example.smartclick.app.features.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport
import com.example.smartclick.app.features.settings.SettingsPreferenceCard

@Composable
internal fun ScreenshotSettingsDialog(
    format: String,
    jpegQuality: String,
    afterCapture: String,
    feedbackEnabled: Boolean,
    support: ScreenCaptureSupport?,
    onFormatChange: (String) -> Unit,
    onJpegQualityChange: (String) -> Unit,
    onAfterCaptureChange: (String) -> Unit,
    onFeedbackChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors

    val supportLabel = stringResource(screenshotSupportLabelResource(support))
    val supportTitle = stringResource(R.string.screenshot_support)
    val feedbackDescription = stringResource(R.string.screenshot_feedback)

    val accentSoft = colors.acc.copy(alpha = 0.10f)
    val cardShape = RoundedCornerShape(16.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.surf,
        tonalElevation = 0.dp,
        titleContentColor = colors.tx1,
        textContentColor = colors.tx2,

        title = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.screenshot_settings_title),
                    color = colors.tx1,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = stringResource(R.string.screenshot_settings_description),
                    color = colors.tx2,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },

        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {

                // IMAGE FORMAT
                SettingsSectionHeader(
                    title = stringResource(R.string.screenshot_section_image),
                )

                SettingsPreferenceCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.screenshot_format),
                            color = colors.tx1,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SettingChip(
                                label = stringResource(R.string.screenshot_format_png),
                                selected = format == "PNG",
                                modifier = Modifier.weight(1f),
                                onClick = { onFormatChange("PNG") }
                            )

                            SettingChip(
                                label = stringResource(R.string.screenshot_format_jpeg),
                                selected = format == "JPEG",
                                modifier = Modifier.weight(1f),
                                onClick = { onFormatChange("JPEG") }
                            )
                        }

                        // JPEG QUALITY
                        if (format == "JPEG") {
                            HorizontalDivider(
                                color = colors.bord.copy(alpha = 0.6f)
                            )

                            Text(
                                text = stringResource(R.string.screenshot_quality),
                                color = colors.tx1,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "LOW" to R.string.screenshot_quality_low,
                                    "MEDIUM" to R.string.screenshot_quality_medium,
                                    "HIGH" to R.string.screenshot_quality_high
                                ).forEach { (value, labelRes) ->
                                    SettingChip(
                                        label = stringResource(labelRes),
                                        selected = jpegQuality == value,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onJpegQualityChange(value)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // AFTER CAPTURE
                SettingsSectionHeader(
                    title = stringResource(R.string.screenshot_after_capture),
                )

                SettingsPreferenceCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioSetting(
                            label = stringResource(R.string.screenshot_ask),
                            description = null,
                            selected = afterCapture == "ASK",
                            onClick = {
                                onAfterCaptureChange("ASK")
                            }
                        )

                        RadioSetting(
                            label = stringResource(R.string.screenshot_auto_save),
                            description = null,
                            selected = afterCapture == "AUTO_SAVE_PHONE",
                            onClick = {
                                onAfterCaptureChange("AUTO_SAVE_PHONE")
                            }
                        )
                    }
                }

                // FEEDBACK
                SettingsSectionHeader(
                    title = stringResource(R.string.screenshot_section_feedback),
                )

                SettingsPreferenceCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 58.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = colors.acc,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.screenshot_feedback),
                                color = colors.tx1,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Text(
                                text = stringResource(
                                    R.string.screenshot_feedback_description
                                ),
                                color = colors.tx2,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Switch(
                            checked = feedbackEnabled,
                            onCheckedChange = onFeedbackChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.acc,
                                uncheckedThumbColor = colors.tx2,
                                uncheckedTrackColor = colors.surfEl
                            ),
                            modifier = Modifier.semantics {
                                contentDescription = feedbackDescription
                            }
                        )
                    }
                }

                // TV SUPPORT STATUS
                val supportColor = when (support) {
                    ScreenCaptureSupport.SUPPORTED -> colors.green
                    ScreenCaptureSupport.NEEDS_SETUP -> colors.orange
                    ScreenCaptureSupport.UNSUPPORTED -> colors.red
                    null -> colors.tx3
                }

                val supportIcon = when (support) {
                    ScreenCaptureSupport.SUPPORTED -> Icons.Default.CheckCircle
                    ScreenCaptureSupport.NEEDS_SETUP -> Icons.Default.Settings
                    ScreenCaptureSupport.UNSUPPORTED -> Icons.Default.Warning
                    null -> Icons.Default.Info
                }

                SettingsPreferenceCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(supportColor.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = supportIcon,
                                contentDescription = null,
                                tint = supportColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = supportTitle,
                                color = colors.tx1,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Text(
                                text = supportLabel,
                                color = supportColor,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },

        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.acc,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(R.string.screenshot_settings_done),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        },

        dismissButton = {}
    )
}

// SECTION HEADER

@Composable
private fun SettingsSectionHeader(
    title: String
) {
    val colors = SmartClickThemeTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 17.dp)
                .clip(CircleShape)
                .background(colors.acc)
        )

        Spacer(Modifier.width(9.dp))

        Text(
            text = title,
            color = colors.tx1,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

// FORMAT CHIP
@Composable
private fun SettingChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors

    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .semantics {
                contentDescription = label
                role = Role.RadioButton
                this.selected = selected
            },
        label = {
            Text(
                text = label,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        },
        shape = RoundedCornerShape(12.dp),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.bord,
            selectedBorderColor = colors.acc,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfEl,
            labelColor = colors.tx2,
            selectedContainerColor = colors.acc.copy(alpha = 0.16f),
            selectedLabelColor = colors.acc
        )
    )
}

// RADIO OPTION
@Composable
private fun RadioSetting(
    label: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) colors.acc.copy(alpha = 0.09f)
                else Color.Transparent
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    colors.acc.copy(alpha = 0.55f)
                } else {
                    colors.bord.copy(alpha = 0.55f)
                },
                shape = shape
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.acc,
                unselectedColor = colors.tx3
            )
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = colors.tx1,
                fontWeight = if (selected) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Medium
                },
                style = MaterialTheme.typography.bodyMedium
            )

            description?.let {
                Text(
                    text = it,
                    color = colors.tx2,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
