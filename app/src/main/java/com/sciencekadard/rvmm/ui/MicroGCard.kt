package com.sciencekadard.rvmm.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.data.DownloadState
import com.sciencekadard.rvmm.data.MicroG

@Composable
fun MicroGCard(
    state: UiState,
    onInstall: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpen: () -> Unit,
    onCancel: (String) -> Unit,
) {
    val device = state.device
    val microg = state.microg
    val release = microg.release
    val hideIcon = state.settings.microgHideIcon
    val asset = remember(release, device.arch, hideIcon) {
        release?.let { MicroG.pickAsset(it, device, hideIcon) }
    }
    val download = asset?.let { state.downloads[it.key] }
    val running = download as? DownloadState.Running
    val failed = download as? DownloadState.Failed

    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    QuietCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon("microg", 44.dp, icon = state.icons["microg"])
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("MicroG", style = type.titleMedium)
                Text("Google sign-in for patched apps", style = type.bodySmall, color = colors.onSurfaceVariant)
            }
            IconButton(onClick = onRefresh, enabled = !microg.loading && running == null) {
                Icon(Icons.Outlined.Refresh, "Refresh MicroG", Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            state.installing == MicroG.LABEL -> Text("Waiting for Android", style = type.labelMedium)
            microg.hasUpdate && release != null && microg.installedVersion != null ->
                VersionChange(microg.installedVersion, release.version)
            microg.installed -> Text("Installed  ·  v${microg.installedVersion}", style = type.labelMedium, color = colors.secondary)
            else -> Text("Not installed", style = type.labelMedium)
        }
        if (release != null) {
            Text(
                if (asset == null) "No matching file for ${device.arch}"
                else "Latest v${release.version}  ·  ${MicroG.assetArchLabel(asset)}  ·  ${formatBytes(asset.sizeBytes)}",
                style = type.bodySmall, color = colors.onSurfaceVariant,
            )
        } else if (microg.loading) {
            Text("Checking MicroG release…", style = type.bodySmall, color = colors.onSurfaceVariant)
        }
        (microg.error ?: failed?.error)?.let { Text(it, style = type.bodySmall, color = colors.error) }
        Spacer(Modifier.height(8.dp))
        when {
            state.installing == MicroG.LABEL -> Unit
            running != null -> DownloadProgress(running) { onCancel(asset.key) }
            microg.installed && (!microg.hasUpdate || asset == null) ->
                OutlinedButton(onClick = onOpen, shape = RoundedCornerShape(12.dp)) { Text("Open MicroG") }
            release == null -> OutlinedButton(onClick = onRefresh, enabled = !microg.loading,
                shape = RoundedCornerShape(12.dp)) { Text("Check for MicroG") }
            asset != null -> Button(onClick = { onInstall(hideIcon) }, shape = RoundedCornerShape(12.dp)) {
                Text(if (microg.installed) "Update MicroG" else "Install MicroG")
            }
        }
    }
}
