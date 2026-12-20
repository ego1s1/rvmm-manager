package com.sciencekadard.rvmm.ui.theme

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.swmansion.pulsar.Pulsar
import com.swmansion.pulsar.presets.PresetsWrapper
import com.swmansion.pulsar.types.CompatibilityMode

enum class AppHaptic {
    Tap,
    Select,
    ToggleOn,
    ToggleOff,
    Tick,
    FrequentTick,
    Confirm,
    Warning,
    PrimaryAction,
    Reject,
    LongPress,
    ImpactLight,
    ClockTick,
}

fun AppHaptic.type(): HapticFeedbackType = when (this) {
    AppHaptic.Tap,
    AppHaptic.Select -> HapticFeedbackType.SegmentTick
    AppHaptic.ToggleOn -> HapticFeedbackType.ToggleOn
    AppHaptic.ToggleOff -> HapticFeedbackType.ToggleOff
    AppHaptic.Tick -> HapticFeedbackType.SegmentTick
    AppHaptic.FrequentTick -> HapticFeedbackType.SegmentFrequentTick
    AppHaptic.Confirm -> HapticFeedbackType.Confirm
    AppHaptic.Warning -> HapticFeedbackType.Reject
    AppHaptic.PrimaryAction -> HapticFeedbackType.Confirm
    AppHaptic.Reject -> HapticFeedbackType.Reject
    AppHaptic.LongPress -> HapticFeedbackType.LongPress
    AppHaptic.ImpactLight -> HapticFeedbackType.TextHandleMove
    AppHaptic.ClockTick -> HapticFeedbackType.SegmentTick
}

fun HapticFeedback.perform(event: AppHaptic) {
    performHapticFeedback(event.type())
}

val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun rememberAppHaptics(): (AppHaptic) -> Unit {
    val enabled = LocalHapticsEnabled.current
    if (!enabled) {
        return remember { {} }
    }
    val context = LocalContext.current
    val framework = LocalHapticFeedback.current
    val pulsar = remember(context) {
        val activity = context as? Activity ?: return@remember null
        runCatching { Pulsar(activity) }.getOrNull()
    }
    val pulsarCapable = remember(pulsar) {
        runCatching {
            (pulsar?.hapticSupport() ?: CompatibilityMode.NO_SUPPORT) >=
                CompatibilityMode.LIMITED_SUPPORT
        }.getOrDefault(false)
    }
    return remember(pulsar, framework, pulsarCapable) {
        { event ->
            val played = runCatching {
                if (!pulsarCapable) return@runCatching false
                val presets = pulsar?.getPresets() ?: return@runCatching false
                event.playWith(presets)
                true
            }.getOrDefault(false)
            if (!played) {
                framework.perform(event)
            }
        }
    }
}

private fun AppHaptic.playWith(presets: PresetsWrapper) {
    when (this) {
        AppHaptic.Tap,
        AppHaptic.Select -> presets.systemSelection()
        AppHaptic.ToggleOn -> presets.systemToggleOn()
        AppHaptic.ToggleOff -> presets.systemToggleOff()
        AppHaptic.Tick -> presets.systemSegmentTick()
        AppHaptic.FrequentTick -> presets.systemSegmentFrequentTick()
        AppHaptic.Confirm -> presets.systemNotificationSuccess()
        AppHaptic.Warning -> presets.systemNotificationWarning()
        AppHaptic.PrimaryAction -> presets.systemImpactMedium()
        AppHaptic.Reject -> presets.systemNotificationError()
        AppHaptic.LongPress -> presets.systemLongPress()
        AppHaptic.ImpactLight -> presets.systemImpactLight()
        AppHaptic.ClockTick -> presets.systemClockTick()
    }
}
