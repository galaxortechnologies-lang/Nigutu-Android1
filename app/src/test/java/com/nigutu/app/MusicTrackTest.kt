package com.nigutu.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatterTest {
    @Test
    fun formatsWholeMinutesAndSeconds() {
        assertEquals("3:05", formatDuration(185_000L))
    }

    @Test
    fun handlesZeroDuration() {
        assertEquals("0:00", formatDuration(0L))
    }
}
