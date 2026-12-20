package com.sciencekadard.rvmm.ui

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.type
import org.junit.Assert.assertEquals
import org.junit.Test

class HapticsMappingTest {
    @Test
    fun mapsSemanticEventsToExpectedFrameworkTypes() {
        assertEquals(HapticFeedbackType.SegmentTick, AppHaptic.Select.type())
        assertEquals(HapticFeedbackType.SegmentTick, AppHaptic.Tap.type())
        assertEquals(HapticFeedbackType.ToggleOn, AppHaptic.ToggleOn.type())
        assertEquals(HapticFeedbackType.ToggleOff, AppHaptic.ToggleOff.type())
        assertEquals(HapticFeedbackType.SegmentTick, AppHaptic.Tick.type())
        assertEquals(HapticFeedbackType.SegmentFrequentTick, AppHaptic.FrequentTick.type())
        assertEquals(HapticFeedbackType.Confirm, AppHaptic.Confirm.type())
        assertEquals(HapticFeedbackType.Confirm, AppHaptic.PrimaryAction.type())
        assertEquals(HapticFeedbackType.Reject, AppHaptic.Warning.type())
        assertEquals(HapticFeedbackType.Reject, AppHaptic.Reject.type())
        assertEquals(HapticFeedbackType.LongPress, AppHaptic.LongPress.type())
        assertEquals(HapticFeedbackType.TextHandleMove, AppHaptic.ImpactLight.type())
        assertEquals(HapticFeedbackType.SegmentTick, AppHaptic.ClockTick.type())
    }
}
