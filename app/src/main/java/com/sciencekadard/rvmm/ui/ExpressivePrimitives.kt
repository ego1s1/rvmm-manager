package com.sciencekadard.rvmm.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMEmphasized
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import com.sciencekadard.rvmm.ui.theme.TopBarSubtitleStyle
import com.sciencekadard.rvmm.ui.theme.TopBarTitleStyle
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics
import kotlinx.coroutines.CancellationException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ExpressiveButtonShape = CircleShape
private val ExpressiveButtonMinHeight = 48.dp
private val ExpressiveIconButtonMinSize = 48.dp

@Composable
fun ExpressivePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ExpressiveButtonShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    haptic: AppHaptic = AppHaptic.PrimaryAction,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberAppHaptics()
    Button(
        onClick = {
            haptics(haptic)
            onClick()
        },
        modifier = modifier.sizeIn(minHeight = ExpressiveButtonMinHeight),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ExpressiveButtonShape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    haptic: AppHaptic = AppHaptic.Select,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberAppHaptics()
    FilledTonalButton(
        onClick = {
            haptics(haptic)
            onClick()
        },
        modifier = modifier.sizeIn(minHeight = ExpressiveButtonMinHeight),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ExpressiveButtonShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    haptic: AppHaptic = AppHaptic.Select,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberAppHaptics()
    OutlinedButton(
        onClick = {
            haptics(haptic)
            onClick()
        },
        modifier = modifier.sizeIn(minHeight = ExpressiveButtonMinHeight),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ExpressiveButtonShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    haptic: AppHaptic = AppHaptic.Select,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberAppHaptics()
    TextButton(
        onClick = {
            haptics(haptic)
            onClick()
        },
        modifier = modifier.sizeIn(minHeight = ExpressiveButtonMinHeight),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    haptic: AppHaptic = AppHaptic.Select,
    content: @Composable () -> Unit,
) {
    val haptics = rememberAppHaptics()
    IconButton(
        onClick = {
            haptics(haptic)
            onClick()
        },
        modifier = modifier.sizeIn(
            minWidth = ExpressiveIconButtonMinSize,
            minHeight = ExpressiveIconButtonMinSize,
        ),
        enabled = enabled,
        colors = colors,
        content = content,
    )
}

data class ChoiceOption(
    val label: String,
    val icon: ImageVector? = null,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveChoiceGroup(
    options: List<ChoiceOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
) {
    val haptics = rememberAppHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (!fillWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            val shapes = when {
                options.size == 1 -> ToggleButtonDefaults.shapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                enabled = enabled,
                onCheckedChange = {
                    haptics(AppHaptic.Select)
                    onSelect(index)
                },
                shapes = shapes,
                contentPadding = contentPadding,
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .semantics { selected = isSelected },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (option.icon != null) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = option.label,
                        style = if (isSelected) {
                            RVMMEmphasized.labelLarge
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ExpressiveFilterPills(
    options: List<ChoiceOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberAppHaptics()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            val shapes = when {
                options.size == 1 -> ToggleButtonDefaults.shapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                enabled = enabled,
                onCheckedChange = {
                    haptics(AppHaptic.Select)
                    onSelect(index)
                },
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .semantics { selected = isSelected },
            ) {
                Text(
                    text = option.label,
                    style = if (isSelected) {
                        RVMMEmphasized.labelLarge
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberAppHaptics()
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange?.let { cb ->
            { next ->
                haptics(if (next) AppHaptic.ToggleOn else AppHaptic.ToggleOff)
                cb(next)
            }
        },
        enabled = enabled,
        modifier = modifier,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSplitButton(
    label: String,
    onPrimaryClick: () -> Unit,
    expanded: Boolean,
    onTrailingClick: () -> Unit,
    trailingContentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberAppHaptics()
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (expressiveMotion) RVMMMotion.defaultSpatialSpec() else RVMMMotion.calmFadeSpec(),
        label = "splitChevron",
    )
    SplitButtonLayout(
        modifier = modifier,
        leadingButton = {
            SplitButtonDefaults.LeadingButton(
                onClick = {
                    haptics(AppHaptic.PrimaryAction)
                    onPrimaryClick()
                },
                enabled = enabled,
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        trailingButton = {
            SplitButtonDefaults.TrailingButton(
                checked = expanded,
                onCheckedChange = {
                    haptics(AppHaptic.Select)
                    onTrailingClick()
                },
                enabled = enabled,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = trailingContentDescription,
                    modifier = Modifier
                        .size(SplitButtonDefaults.TrailingIconSize)
                        .rotate(rotation),
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val firstWave = remember { wavyRing(lobes = 5) }
    val secondWave = remember { wavyRing(lobes = 8) }
    LoadingIndicator(
        modifier = modifier,
        color = color,
        polygons = listOf(firstWave, secondWave),
    )
}

private fun wavyRing(lobes: Int = 5, points: Int = 60): RoundedPolygon {
    val vertices = FloatArray(points * 2)
    for (i in 0 until points) {
        val theta = 2f * PI.toFloat() * i / points
        val radius = 0.42f + 0.07f * sin(lobes * theta)
        vertices[i * 2] = 0.5f + radius * cos(theta)
        vertices[i * 2 + 1] = 0.5f + radius * sin(theta)
    }
    return RoundedPolygon(
        vertices = vertices,
        rounding = CornerRounding(0.5f),
        perVertexRounding = null,
        centerX = 0.5f,
        centerY = 0.5f,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveProgressBar(
    progress: (() -> Float)?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    animated: Boolean = true,
) {
    val decorated = modifier.then(
        if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
        },
    )
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    if (progress != null) {
        if (animated && expressiveMotion) {
            LinearWavyProgressIndicator(
                progress = progress,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = decorated,
            )
        } else {
            LinearProgressIndicator(
                progress = progress,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = decorated,
            )
        }
    } else {
        if (animated && expressiveMotion) {
            LinearWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = decorated,
            )
        } else {
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = decorated,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun expressiveTopBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = MaterialTheme.colorScheme.background,
    )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCollapsingTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
    colors: TopAppBarColors = expressiveTopBarColors(),
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            if (subtitle != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = TopBarTitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = TopBarSubtitleStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = title,
                    style = TopBarTitleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = colors,
        expandedHeight = if (subtitle != null) 76.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
        scrollBehavior = scrollBehavior,
        modifier = modifier,
    )
}

@Composable
fun ExpressiveDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier,
        content = content,
    )
}

data class PredictiveBackState(
    val progress: Float = 0f,
    val direction: Float = 1f,
    val touchY: Float? = null,
    val exitProgress: Float = 0f,
) {
    val active: Boolean get() = progress > 0.001f
}

@Composable
fun rememberPredictiveBackState(
    enabled: Boolean,
    onBack: () -> Unit,
): PredictiveBackState {
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val preview = remember { Animatable(0f) }
    var direction by remember { mutableStateOf(1f) }
    androidx.compose.runtime.LaunchedEffect(enabled) {
        if (enabled && preview.value > 0f) {
            preview.snapTo(0f)
        }
    }
    PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { event ->
                direction = if (event.swipeEdge == 1) -1f else 1f
                preview.snapTo(event.progress)
            }
            onBack()
        } catch (e: CancellationException) {
            preview.animateTo(
                0f,
                animationSpec = if (expressiveMotion) {
                    RVMMMotion.fastSpatialSpec()
                } else {
                    RVMMMotion.calmFadeSpec()
                },
            )
            throw e
        }
    }
    return PredictiveBackState(
        progress = preview.value,
        direction = direction,
    )
}

@Composable
fun rememberPredictiveBackPreview(
    enabled: Boolean,
    onBack: () -> Unit,
): Float = rememberPredictiveBackState(enabled = enabled, onBack = onBack).progress

fun Modifier.predictiveBackSurface(
    pull: Float,
    direction: Float = 1f,
    @Suppress("UNUSED_PARAMETER") touchY: Float? = null,
    @Suppress("UNUSED_PARAMETER") exitProgress: Float = 0f,
    @Suppress("UNUSED_PARAMETER") borderColor: Color = Color.Unspecified,
): Modifier {
    if (pull <= 0.001f) return this
    val p = pull.coerceIn(0f, 1f)
    return this.graphicsLayer {
        val scale = 1f - 0.06f * p
        translationX = direction * p * size.width * 0.14f
        scaleX = scale
        scaleY = scale
        shape = RoundedCornerShape(28.dp * p)
        clip = true
    }
}

fun Modifier.predictiveBackUnderlay(
    @Suppress("UNUSED_PARAMETER") pull: Float,
    @Suppress("UNUSED_PARAMETER") direction: Float = 1f,
    @Suppress("UNUSED_PARAMETER") exitProgress: Float = 0f,
): Modifier = this
