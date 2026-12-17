package com.primebox.app.pro.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadMathTest {

    @Test
    fun `parses a valid content range`() {
        val r = DownloadMath.parseContentRange("bytes 0-1023/4096")!!
        assertEquals(0L, r.start)
        assertEquals(1023L, r.end)
        assertEquals(4096L, r.total)
        assertEquals(1024L, r.length)
    }

    @Test
    fun `rejects malformed content ranges`() {
        assertNull(DownloadMath.parseContentRange(null))
        assertNull(DownloadMath.parseContentRange(""))
        assertNull(DownloadMath.parseContentRange("bytes */4096"))
        assertNull(DownloadMath.parseContentRange("bytes 100-50/4096"))
        assertNull(DownloadMath.parseContentRange("bytes 0-4096/4096"))
        assertNull(DownloadMath.parseContentRange("bytes 0-10/0"))
    }

    @Test
    fun `plans exact ranges with no overlap and no gaps`() {
        val ranges = DownloadMath.planRanges(10L, 4L)
        assertEquals(listOf(0L..3L, 4L..7L, 8L..9L), ranges)
        var expectedStart = 0L
        for (r in ranges) {
            assertEquals(expectedStart, r.first)
            expectedStart = r.last + 1L
        }
        assertEquals(10L, expectedStart)
    }

    @Test
    fun `plans a single range when the chunk is larger than the file`() {
        assertEquals(listOf(0L..99L), DownloadMath.planRanges(100L, 4096L))
    }

    @Test
    fun `empty plans for invalid input`() {
        assertTrue(DownloadMath.planRanges(0L, 10L).isEmpty())
        assertTrue(DownloadMath.planRanges(10L, 0L).isEmpty())
    }

    @Test
    fun `retry after seconds are converted and clamped`() {
        assertEquals(5_000L, DownloadMath.parseRetryAfterMs("5"))
        assertEquals(30_000L, DownloadMath.parseRetryAfterMs("120"))
        assertEquals(0L, DownloadMath.parseRetryAfterMs(null))
        assertEquals(0L, DownloadMath.parseRetryAfterMs("not-a-date"))
    }

    @Test
    fun `adaptive gate grows to the ceiling and shrinks to the floor`() {
        val gate = AdaptiveConcurrency(initial = 2, ceiling = 4, floor = 2)
        assertEquals(2, gate.current)
        gate.grow(); gate.grow(); gate.grow()
        assertEquals(4, gate.current)
        gate.shrink(); gate.shrink(); gate.shrink()
        assertEquals(2, gate.current)
    }

    @Test
    fun `controller grows only after two improving windows`() {
        val gate = AdaptiveConcurrency(initial = 2, ceiling = 8, floor = 2)
        val c = ThroughputController(gate)
        c.onSample(1_000.0, 0)
        assertEquals(2, gate.current)
        c.onSample(2_000.0, 0)
        assertEquals(3, gate.current)
    }

    @Test
    fun `controller shrinks on any error`() {
        val gate = AdaptiveConcurrency(initial = 4, ceiling = 8, floor = 2)
        val c = ThroughputController(gate)
        c.onSample(1_000.0, 1)
        assertEquals(3, gate.current)
    }
}
