package com.sciencekadard.rvmm.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.FloatingToolbarScrollBehavior
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

internal data class NavDestinationSpec(
    val key: String,
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
)

internal val mainDestinations = listOf(
    NavDestinationSpec("apps", "Builds", Icons.Outlined.Apps, Icons.Filled.Apps),
    NavDestinationSpec("updates", "Updates", Icons.Outlined.SystemUpdateAlt, Icons.Filled.SystemUpdateAlt),
    NavDestinationSpec("releases", "Releases", Icons.Outlined.History, Icons.Filled.History),
    NavDestinationSpec("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
)

/**
 * Floating navigator copied directly in structure from ~/git/iridium MainNavigator.kt:
 * a [HorizontalFloatingToolbar] carrying the destinations as pill [ToggleButton]s.
 * The selected tab swaps to its filled icon and expands to reveal its label;
 * idle tabs stay bare outlined icons with tooltips.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MainNavigator(
    selectedTab: String,
    onSelectTab: (String) -> Unit,
    updateCount: Int,
    modifier: Modifier = Modifier,
    scrollBehavior: FloatingToolbarScrollBehavior = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        FloatingToolbarExitDirection.Bottom,
    ),
) {
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val expressive = LocalExpressiveMotionEnabled.current
    val motionScheme = MaterialTheme.motionScheme
    val toggleButtonColors = navToggleColors(
        container = Color.Transparent,
        content = onSurfaceVariant.copy(alpha = 0.85f),
        checkedContainer = secondaryContainer.copy(alpha = 0.72f),
        checkedContent = onSecondaryContainer,
    )
    val navExpandSpec: () -> FiniteAnimationSpec<IntSize> =
        { if (expressive) motionScheme.defaultSpatialSpec() else RVMMMotion.calmFadeSpec() }

    HorizontalFloatingToolbar(
        expanded = true,
        scrollBehavior = scrollBehavior,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = surfaceContainerHigh.copy(alpha = 0.86f),
        ),
        expandedShadowElevation = 0.dp,
        collapsedShadowElevation = 0.dp,
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f),
            shape = CircleShape,
        ),
    ) {
        mainDestinations.forEach { dest ->
            NavDestination(
                selected = selectedTab == dest.key,
                onClick = { onSelectTab(dest.key) },
                outlinedIcon = dest.outlinedIcon,
                filledIcon = dest.filledIcon,
                label = dest.label,
                badgeCount = if (dest.key == "updates") updateCount else 0,
                colors = toggleButtonColors,
                expandSpec = navExpandSpec,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun navToggleColors(
    container: Color,
    content: Color,
    checkedContainer: Color,
    checkedContent: Color,
): ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(
    containerColor = container,
    contentColor = content,
    checkedContainerColor = checkedContainer,
    checkedContentColor = checkedContent,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavDestination(
    selected: Boolean,
    onClick: () -> Unit,
    outlinedIcon: ImageVector,
    filledIcon: ImageVector,
    label: String,
    badgeCount: Int,
    colors: ToggleButtonColors,
    expandSpec: () -> FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        ToggleButton(
            checked = selected,
            onCheckedChange = {
                haptics(AppHaptic.Select)
                onClick()
            },
            colors = colors,
            shapes = ToggleButtonDefaults.shapes(CircleShape, CircleShape, CircleShape),
            modifier = modifier
                .height(56.dp)
                .semantics { this.selected = selected },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgedBox(
                    badge = {
                        if (badgeCount > 0) {
                            Badge {
                                Text(badgeCount.toString())
                            }
                        }
                    },
                ) {
                    Crossfade(targetState = selected, label = "navIcon") { isSelected ->
                        Icon(
                            imageVector = if (isSelected) filledIcon else outlinedIcon,
                            contentDescription = if (badgeCount > 0) {
                                "$label, $badgeCount update${if (badgeCount == 1) "" else "s"}"
                            } else {
                                label
                            },
                        )
                    }
                }
                AnimatedVisibility(
                    visible = selected,
                    enter = expandHorizontally(animationSpec = expandSpec()),
                    exit = shrinkHorizontally(animationSpec = expandSpec()),
                ) {
                    Text(
                        text = label,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                    )
                }
            }
        }
    }
}

/** Standalone refresh action: a 56dp circle riding beside the floating navigator. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RefreshCircleButton(
    refreshing: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    Surface(
        onClick = {
            haptics(AppHaptic.PrimaryAction)
            onClick()
        },
        enabled = !refreshing,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.size(56.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(56.dp),
        ) {
            if (refreshing) {
                LoadingIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
