package com.sciencekadard.rvmm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.data.AppColorScheme
import com.sciencekadard.rvmm.data.AppSettings
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.RVMMTheme
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

@Composable
fun SchemePickerRow(
    settings: AppSettings,
    onDynamic: () -> Unit,
    onScheme: (AppColorScheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    val darkTheme = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        key("dynamic") {
            val onClick = remember { { onDynamic() } }
            PhoneMockup(
                label = "Dynamic",
                selected = settings.dynamicColor,
                onClick = onClick,
                darkTheme = darkTheme,
                dynamicColor = true,
                choice = AppColorScheme.DEFAULT,
                amoled = settings.amoled,
            )
        }
        AppColorScheme.entries.forEach { choice ->
            key(choice) {
                val onClick = remember(choice) { { onScheme(choice) } }
                PhoneMockup(
                    label = choice.displayName,
                    selected = !settings.dynamicColor && settings.colorScheme == choice,
                    onClick = onClick,
                    darkTheme = darkTheme,
                    dynamicColor = false,
                    choice = choice,
                    amoled = settings.amoled,
                )
            }
        }
    }
}

@Composable
private fun PhoneMockup(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    choice: AppColorScheme,
    amoled: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    val outerScheme = MaterialTheme.colorScheme
    val ringShape = RoundedCornerShape(18.dp)
    val phoneShape = RoundedCornerShape(14.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(82.dp)
            .clickable(
                onClick = {
                    haptics(AppHaptic.Select)
                    onClick()
                },
                role = Role.RadioButton,
            )
            .semantics { this.selected = selected },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.border(2.dp, outerScheme.primary, ringShape)
                    } else {
                        Modifier
                    },
                )
                .padding(3.dp),
        ) {
            RVMMTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                colorScheme = choice,
                amoled = amoled,
                expressiveMotion = false,
            ) {
                Surface(
                    shape = phoneShape,
                    color = MaterialTheme.colorScheme.background,
                    border = if (selected) {
                        BorderStroke(1.5.dp, outerScheme.primary.copy(alpha = 0.65f))
                    } else {
                        BorderStroke(1.dp, outerScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 15.5f)
                        .clip(phoneShape),
                ) {
                    Column(modifier = Modifier.padding(7.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .weight(1f)
                                    .background(
                                        MaterialTheme.colorScheme.onSurface,
                                        MaterialTheme.shapes.extraSmall,
                                    ),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .fillMaxWidth(0.72f)
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.shapes.extraSmall,
                                ),
                        )
                        Spacer(Modifier.height(4.dp))
                        repeat(2) {
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHighest,
                                        MaterialTheme.shapes.extraSmall,
                                    ),
                            )
                            Spacer(Modifier.height(3.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .align(Alignment.End)
                                .background(
                                    MaterialTheme.colorScheme.tertiaryContainer,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }

            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(19.dp)
                        .background(outerScheme.primary, CircleShape)
                        .border(1.5.dp, outerScheme.surface, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = outerScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) outerScheme.primary else outerScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 5.dp)
                .fillMaxWidth(),
        )
    }
}
