package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prefs.GlobalSettingsState
import com.example.system.FloatingLaunchOutcome
import com.example.system.InstalledAppItem
import com.example.system.MultitaskingCapabilityReport
import com.example.system.NativeLaunchMode
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import kotlin.math.roundToInt

@Composable
fun FloatingAppsSectionCard(
    settings: GlobalSettingsState,
    capabilities: MultitaskingCapabilityReport,
    installedApps: List<InstalledAppItem>,
    overlayGranted: Boolean,
    compatibilityPrompt: FloatingLaunchOutcome.UnsupportedFallback?,
    loadIcon: (String) -> ImageBitmap?,
    onToggleAppSelection: (String) -> Unit,
    onLaunchFloatingApp: (packageName: String, displayName: String, mode: NativeLaunchMode) -> Unit,
    onOpenFloatingDock: () -> Unit,
    onCloseAllFloating: () -> Unit,
    onRescanApps: () -> Unit,
    onTogglePreferSplitScreen: (Boolean) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onResetBounds: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onDismissCompatibilityPrompt: () -> Unit
) {
    var showPickerDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Favourites, 1 = Recent, 2 = All Apps

    val filteredApps = remember(installedApps, settings.floatingAppsPackages, settings.recentFloatingPackages, searchQuery, selectedTab) {
        val byPkg = installedApps.associateBy { it.packageName }
        val base = when {
            searchQuery.isNotBlank() -> installedApps.filter {
                it.displayName.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
            }
            selectedTab == 0 -> installedApps.filter { settings.floatingAppsPackages.contains(it.packageName) }
            selectedTab == 1 -> settings.recentFloatingPackages.mapNotNull { byPkg[it] }
            else -> installedApps
        }
        base.take(24)
    }

    HvnixoCard(modifier = Modifier.testTag("floating_apps_section_card")) {
        HvnixoSectionHeader(
            title = "Universal Native Floating Apps",
            subtitle = "${capabilities.freeformSourceLabel} • ${installedApps.size} apps scanned",
            icon = Icons.Rounded.PictureInPictureAlt,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRescanApps,
                        modifier = Modifier.testTag("rescan_floating_apps_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan installed apps")
                    }
                    OutlinedButton(
                        onClick = { showPickerDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("choose_floating_apps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Favs (${settings.floatingAppsPackages.size})")
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (capabilities.isFreeformSupported) EmeraldSoft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ) {
            Text(
                text = capabilities.compatibilitySummary,
                style = MaterialTheme.typography.bodySmall,
                color = if (capabilities.isFreeformSupported) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (!overlayGranted) onOpenOverlayPermission() else onOpenFloatingDock()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_floating_dock_button")
            ) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (overlayGranted) "Open Floating Dock" else "Grant Overlay")
            }
            OutlinedButton(
                onClick = onCloseAllFloating,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("close_all_floating_button")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close all floating windows", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Close All")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search all installed apps directly
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search Instagram, WhatsApp, YouTube, Chrome...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("floating_apps_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Tabs: Favourites | Recent | All Apps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedTab == 0 && searchQuery.isBlank(),
                onClick = {
                    searchQuery = ""
                    selectedTab = 0
                },
                label = { Text("Favourites (${settings.floatingAppsPackages.size})", maxLines = 1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("floating_tab_favs")
            )
            FilterChip(
                selected = selectedTab == 1 && searchQuery.isBlank(),
                onClick = {
                    searchQuery = ""
                    selectedTab = 1
                },
                label = { Text("Recent (${settings.recentFloatingPackages.size})", maxLines = 1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("floating_tab_recent")
            )
            FilterChip(
                selected = selectedTab == 2 && searchQuery.isBlank(),
                onClick = {
                    searchQuery = ""
                    selectedTab = 2
                },
                label = { Text("All (${installedApps.size})", maxLines = 1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("floating_tab_all")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredApps.isEmpty()) {
            Text(
                text = when {
                    searchQuery.isNotBlank() -> "No installed launchable app matches \"$searchQuery\"."
                    selectedTab == 0 -> "No favourites pinned. Switch to All or tap Favs to star any installed app."
                    selectedTab == 1 -> "No recently opened floating apps yet."
                    else -> "Scanning installed applications via PackageManager..."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredApps.forEach { item ->
                    val isFav = settings.floatingAppsPackages.contains(item.packageName)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GameIconBadge(
                                iconBitmap = remember(item.packageName) { loadIcon(item.packageName) },
                                displayName = item.displayName,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.categoryLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = { onToggleAppSelection(item.packageName) }
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (isFav) "Remove favourite" else "Add favourite",
                                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (capabilities.isSplitScreenSupported) {
                                IconButton(
                                    onClick = {
                                        onLaunchFloatingApp(item.packageName, item.displayName, NativeLaunchMode.SPLIT_SCREEN)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Splitscreen,
                                        contentDescription = "Split-screen ${item.displayName}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    onLaunchFloatingApp(item.packageName, item.displayName, NativeLaunchMode.FULL_SCREEN)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Open ${item.displayName} full screen",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    onLaunchFloatingApp(item.packageName, item.displayName, NativeLaunchMode.AUTO_FLOATING)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("launch_float_${item.packageName}")
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Float")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        HvnixoToggleRow(
            title = "Prefer Split-Screen Adjacent Mode",
            subtitle = "Launches selected apps side-by-side via FLAG_ACTIVITY_LAUNCH_ADJACENT",
            checked = settings.floatingPreferSplitScreen,
            onCheckedChange = onTogglePreferSplitScreen,
            icon = Icons.Rounded.Splitscreen,
            testTag = "toggle_floating_prefer_split"
        )

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Floating Dock Opacity",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "${(settings.floatingWindowOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.floatingWindowOpacity,
            onValueChange = onOpacityChange,
            valueRange = 0.35f..1.0f,
            modifier = Modifier.testTag("floating_window_opacity_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Remembered frame: ${settings.floatingWindowWidthDp}×${settings.floatingWindowHeightDp}dp @ (${settings.floatingWindowX}, ${settings.floatingWindowY})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onResetBounds,
                modifier = Modifier.testTag("reset_floating_bounds_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
        }
    }

    if (showPickerDialog) {
        FloatingAppPickerDialog(
            apps = installedApps,
            selectedPackages = settings.floatingAppsPackages,
            loadIcon = loadIcon,
            onToggle = onToggleAppSelection,
            onDismiss = { showPickerDialog = false }
        )
    }

    if (compatibilityPrompt != null) {
        AlertDialog(
            onDismissRequest = onDismissCompatibilityPrompt,
            title = { Text("${compatibilityPrompt.appName} • Floating Compatibility") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = compatibilityPrompt.reason,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    compatibilityPrompt.oemHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                if (compatibilityPrompt.canTrySplitScreen) {
                    Button(
                        onClick = {
                            onDismissCompatibilityPrompt()
                            onLaunchFloatingApp(
                                compatibilityPrompt.packageName,
                                compatibilityPrompt.appName,
                                NativeLaunchMode.SPLIT_SCREEN
                            )
                        }
                    ) {
                        Text("Open Split-Screen")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (compatibilityPrompt.canLaunchFullScreen) {
                        OutlinedButton(
                            onClick = {
                                onDismissCompatibilityPrompt()
                                onLaunchFloatingApp(
                                    compatibilityPrompt.packageName,
                                    compatibilityPrompt.appName,
                                    NativeLaunchMode.FULL_SCREEN
                                )
                            }
                        ) {
                            Text("Full Screen")
                        }
                    }
                    TextButton(onClick = onDismissCompatibilityPrompt) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

@Composable
private fun FloatingAppPickerDialog(
    apps: List<InstalledAppItem>,
    selectedPackages: Set<String>,
    loadIcon: (String) -> ImageBitmap?,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        apps.filter { app ->
            query.isBlank() ||
                app.displayName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Favourite Floating Apps") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search WhatsApp, Instagram, Browser...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching launchable apps detected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered.take(120), key = { it.packageName }) { item ->
                            val isSelected = selectedPackages.contains(item.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggle(item.packageName) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GameIconBadge(
                                    iconBitmap = remember(item.packageName) { loadIcon(item.packageName) },
                                    displayName = item.displayName,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.categoryLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
