package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppPreferences
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatStorageSize

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    localStorageBytes: Long,
    onDarkThemeChange: (Boolean) -> Unit,
    onDefaultMangaModeChange: (ReadingMode) -> Unit,
    onDefaultManhwaModeChange: (ReadingMode) -> Unit,
    onDefaultManhuaModeChange: (ReadingMode) -> Unit,
    onReaderBgChange: (ReaderBackground) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onTapNavigationChange: (Boolean) -> Unit,
    onDataSaverChange: (Boolean) -> Unit,
    onIncludeSuggestiveChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Personalize your reading experience & defaults",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Appearance
        item {
            SettingsCard {
                SectionHeader(title = "Appearance")
                Spacer(modifier = Modifier.height(8.dp))
                SwitchRow(
                    title = "Midnight Ink Theme",
                    subtitle = if (preferences.darkTheme) "Dark OLED-friendly UI active" else "Warm Washi Paper light UI active",
                    checked = preferences.darkTheme,
                    onCheckedChange = onDarkThemeChange,
                    testTag = "settings_dark_theme_switch"
                )
            }
        }

        // Default Reader Modes
        item {
            SettingsCard {
                SectionHeader(
                    title = "Default Reading Modes",
                    subtitle = "Automatically chosen by series origin"
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModeSelectorRow(
                    label = "Manga (JP)",
                    selected = preferences.defaultMangaMode,
                    onSelect = onDefaultMangaModeChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ModeSelectorRow(
                    label = "Manhwa (KR)",
                    selected = preferences.defaultManhwaMode,
                    onSelect = onDefaultManhwaModeChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ModeSelectorRow(
                    label = "Manhua (CN)",
                    selected = preferences.defaultManhuaMode,
                    onSelect = onDefaultManhuaModeChange
                )
            }
        }

        // Reader Behavior
        item {
            SettingsCard {
                SectionHeader(title = "Reader")
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Default Page Canvas",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderBackground.entries.forEach { bg ->
                        FilterChip(
                            selected = preferences.readerBackground == bg,
                            onClick = { onReaderBgChange(bg) },
                            label = { Text(bg.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SwitchRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent display sleep while reading",
                    checked = preferences.keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SwitchRow(
                    title = "Tap Zone Navigation",
                    subtitle = "Tap left/right edges to turn pages in paged mode",
                    checked = preferences.tapNavigation,
                    onCheckedChange = onTapNavigationChange
                )
            }
        }

        // Network & Catalog
        item {
            SettingsCard {
                SectionHeader(title = "Catalog & Data")
                Spacer(modifier = Modifier.height(8.dp))
                SwitchRow(
                    title = "Data Saver Quality",
                    subtitle = "Load compressed pages from MangaDex to save bandwidth",
                    checked = preferences.dataSaver,
                    onCheckedChange = onDataSaverChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SwitchRow(
                    title = "Include Suggestive Ratings",
                    subtitle = "Show suggestive-rated titles alongside safe results",
                    checked = preferences.includeSuggestive,
                    onCheckedChange = onIncludeSuggestiveChange
                )
            }
        }

        // Storage
        item {
            SettingsCard {
                SectionHeader(
                    title = "Local Vault & Cache",
                    subtitle = "Current disk usage: ${formatStorageSize(localStorageBytes)}"
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onClearCache,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_clear_cache_button")
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Extracted Page Cache")
                }
            }
        }

        // About
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "InkFlow Reader · v1.0",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Online discovery and streaming powered by the public MangaDex API. Local CBZ and image imports stay strictly private on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun ModeSelectorRow(
    label: String,
    selected: ReadingMode,
    onSelect: (ReadingMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReadingMode.entries.forEach { mode ->
                FilterChip(
                    selected = selected == mode,
                    onClick = { onSelect(mode) },
                    label = { Text(mode.shortLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
