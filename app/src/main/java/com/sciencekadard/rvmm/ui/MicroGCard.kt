package com.sciencekadard.rvmm.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
    val active = asset?.let { a -> (state.downloads[a.key] as? DownloadState.Running)?.let { a to it } }
    val failed = asset?.let { state.downloads[it.key] as? DownloadState.Failed }

    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    QuietCard(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon("microg", 40.dp, icon = state.icons["microg"])
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("MicroG", style = type.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                when {
                    state.installing == MicroG.LABEL ->
                        Text("Waiting for Android", style = type.labelSmall, color = colors.primary)
                    microg.hasUpdate && release != null && microg.installedVersion != null ->
                        VersionChange(microg.installedVersion, release.version)
                    microg.installed && release != null && asset != null ->
                        Text(
                            "v${microg.installedVersion}  ·  ${MicroG.assetArchLabel(asset)}",
                            style = type.bodySmall,
                            color = colors.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    microg.installed ->
                        Text(
                            "Installed  ·  v${microg.installedVersion}",
                            style = type.bodySmall,
                            color = colors.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    release != null && asset == null ->
                        Text(
                            "No matching file for ${device.arch}",
                            style = type.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    release != null && asset != null ->
                        Text(
                            "v${release.version}  ·  ${MicroG.assetArchLabel(asset)}  ·  ${formatBytes(asset.sizeBytes)}",
                            style = type.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    microg.loading ->
                        Text(
                            "Checking MicroG release…",
                            style = type.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    else ->
                        Text(
                            "Google sign-in · Not installed",
                            style = type.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                }
            }
            ExpressiveIconButton(
                onClick = onRefresh,
                enabled = !microg.loading && active == null,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Outlined.Refresh, "Refresh MicroG", Modifier.size(18.dp))
            }
            if (state.installing != MicroG.LABEL && active == null) {
                Spacer(Modifier.width(4.dp))
                val compactPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                when {
                    microg.installed && (!microg.hasUpdate || asset == null) ->
                        ExpressiveOutlinedButton(onClick = onOpen, contentPadding = compactPadding) {
                            Text("Open")
                        }
                    release == null ->
                        ExpressiveOutlinedButton(
                            onClick = onRefresh,
                            enabled = !microg.loading,
                            contentPadding = compactPadding,
                        ) {
                            Text("Check")
                        }
                    asset != null ->
                        ExpressivePrimaryButton(
                            onClick = { onInstall(hideIcon) },
                            contentPadding = compactPadding,
                        ) {
                            Text(if (microg.installed) "Update" else "Install")
                        }
                }
            }
        }
        val error = microg.error ?: failed?.error
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(error, style = type.bodySmall, color = colors.error)
        }
        if (active != null) {
            val (activeAsset, running) = active
            Spacer(Modifier.height(8.dp))
            DownloadProgress(running) { onCancel(activeAsset.key) }
        }
    }
}
