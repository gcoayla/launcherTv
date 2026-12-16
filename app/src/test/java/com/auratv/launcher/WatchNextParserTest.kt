package com.auratv.launcher

import com.auratv.launcher.data.WatchNextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchNextParserTest {

    @Test
    fun `computes safe watch next progress fraction`() {
        assertNull(WatchNextParser.computeProgressFraction(0L, 1000L))
        assertNull(WatchNextParser.computeProgressFraction(500L, 0L))
        assertNull(WatchNextParser.computeProgressFraction(-10L, 1000L))

        assertEquals(0.5f, WatchNextParser.computeProgressFraction(1800_000L, 3600_000L)!!, 0.001f)
        assertEquals(0.02f, WatchNextParser.computeProgressFraction(1L, 3600_000L)!!, 0.001f)
        assertEquals(1.0f, WatchNextParser.computeProgressFraction(5000_000L, 3600_000L)!!, 0.001f)
    }

    @Test
    fun `formats watch next subtitle cleanly across missing fields`() {
        assertEquals("S1 E4 · Jellyfin", WatchNextParser.formatSubtitle("S1 E4", "Desc", "Jellyfin"))
        assertEquals("S1 E4", WatchNextParser.formatSubtitle("S1 E4", "Desc", null))
        assertEquals("Netflix", WatchNextParser.formatSubtitle("", "Desc", "Netflix"))
        assertEquals("Short description", WatchNextParser.formatSubtitle(null, "Short description", null))
    }
}
