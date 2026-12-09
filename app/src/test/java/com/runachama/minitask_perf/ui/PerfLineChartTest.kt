package com.runachama.minitask_perf.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PerfLineChartTest {

    @Test
    fun fixedMaxIsUsedAsIs() {
        assertEquals(100f, chartAxisMaximum(listOf(listOf(1f, 2f)), 100f), 0.001f)
    }

    @Test
    fun autoMaxIsMaxTimesMargin() {
        val max = chartAxisMaximum(
            listOf(listOf(10f, 40f), listOf(5f, 20f)),
            null,
        )
        assertEquals(46f, max, 0.001f)
    }

    @Test
    fun emptyOrZeroSeriesFallsBackToOne() {
        assertEquals(1f, chartAxisMaximum(emptyList(), null), 0.001f)
        assertEquals(1f, chartAxisMaximum(listOf(emptyList()), null), 0.001f)
        assertEquals(1f, chartAxisMaximum(listOf(listOf(0f, 0f)), null), 0.001f)
    }

    @Test
    fun averageOrZeroHandlesEmpty() {
        assertEquals(0f, averageOrZero(emptyList()), 0.001f)
        assertEquals(20f, averageOrZero(listOf(10f, 20f, 30f)), 0.001f)
    }
}
