package com.example.smartclick.app.features.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButtonDefaults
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

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = colors.surf,
        titleContentColor = colors.tx1,
        textContentColor = colors.tx2,
        title = {
            Text(
                text = stringResource(R.string.screenshot_settings_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.screenshot_settings_description),
                    color = colors.tx2,
                    style = MaterialTheme.typography.bodyMedium
                )
                SectionTitle(R.string.screenshot_section_image)
                SettingsPreferenceCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = stringResource(R.string.screenshot_format),
                        color = colors.tx1,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    if (format == "JPEG") {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.screenshot_quality),
                            color = colors.tx1,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "LOW" to R.string.screenshot_quality_low,
                                "MEDIUM" to R.string.screenshot_quality_medium,
                                "HIGH" to R.string.screenshot_quality_high
                            ).forEach { (value, labelRes) ->
                                SettingChip(
                                    label = stringResource(labelRes),
                                    selected = jpegQuality == value,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onJpegQualityChange(value) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.screenshot_after_capture),
                        color = colors.tx1,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    RadioSetting(
                        label = stringResource(R.string.screenshot_ask),
                        selected = afterCapture == "ASK",
                        onClick = { onAfterCaptureChange("ASK") }
                    )
                    RadioSetting(
                        label = stringResource(R.string.screenshot_auto_save),
                        selected = afterCapture == "AUTO_SAVE_PHONE",
                        onClick = { onAfterCaptureChange("AUTO_SAVE_PHONE") }
                    )
                }

                SectionTitle(R.string.screenshot_section_feedback)
                SettingsPreferenceCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = colors.tx2,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.screenshot_feedback),
                                color = colors.tx1,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.screenshot_feedback_description),
                                color = colors.tx2,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = feedbackEnabled,
                            onCheckedChange = onFeedbackChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.acc
                            ),
                            modifier = Modifier.semantics {
                                contentDescription = feedbackDescription
                            }
                        )
                    }
                }

                SettingsPreferenceCard(modifier = Modifier.padding(bottom = 4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (support) {
                                ScreenCaptureSupport.SUPPORTED -> Icons.Default.CheckCircle
                                ScreenCaptureSupport.NEEDS_SETUP -> Icons.Default.Settings
                                ScreenCaptureSupport.UNSUPPORTED -> Icons.Default.Warning
                                null -> Icons.Default.Info
                            },
                            contentDescription = null,
                            tint = when (support) {
                                ScreenCaptureSupport.SUPPORTED -> colors.green
                                ScreenCaptureSupport.NEEDS_SETUP -> colors.orange
                                ScreenCaptureSupport.UNSUPPORTED -> colors.red
                                null -> colors.tx3
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = supportTitle,
                                color = colors.tx1,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = supportLabel,
                                color = when (support) {
                                    ScreenCaptureSupport.SUPPORTED -> colors.green
                                    ScreenCaptureSupport.NEEDS_SETUP -> colors.orange
                                    ScreenCaptureSupport.UNSUPPORTED -> colors.red
                                    null -> colors.tx3
                                },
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
                modifier = Modifier.defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
            ) {
                Text(stringResource(R.string.screenshot_settings_done))
            }
        }
    )
}

@Composable
private fun SectionTitle(labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
        color = SmartClickThemeTokens.colors.tx2,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.labelLarge
    )
}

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
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                contentDescription = label
                role = Role.RadioButton
                this.selected = selected
            },
        label = {
            Text(
                text = label,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        shape = RoundedCornerShape(14.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfEl,
            labelColor = colors.tx1,
            selectedContainerColor = colors.acc,
            selectedLabelColor = Color.White
        )
    )
}

@Composable
private fun RadioSetting(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SmartClickThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = colors.acc)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = colors.tx1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
