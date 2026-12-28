package com.melody.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun formatDuration_handlesMinutesSecondsAndHours() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:01", formatDuration(1_000L))
        assertEquals("1:01", formatDuration(61_000L))
        assertEquals("1:01:01", formatDuration(3_661_000L))
        assertEquals("0:00", formatDuration(-5_000L))
    }

    @Test
    fun formatCountdown_roundsPartialSecondsUp() {
        assertEquals("0:00", formatCountdown(0L))
        assertEquals("1:00", formatCountdown(59_950L))
        assertEquals("1:00", formatCountdown(60_000L))
        assertEquals("0:01", formatCountdown(1L))
        assertEquals("0:00", formatCountdown(-10L))
    }

    @Test
    fun formatSpeed_formatsCommonValues() {
        assertEquals("1.0x", formatSpeed(1.0f))
        assertEquals("0.75x", formatSpeed(0.75f))
        assertEquals("1.25x", formatSpeed(1.25f))
        assertEquals("1.5x", formatSpeed(1.5f))
        assertEquals("2.0x", formatSpeed(2.0f))
    }
}
