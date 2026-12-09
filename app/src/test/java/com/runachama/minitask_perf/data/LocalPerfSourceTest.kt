package com.runachama.minitask_perf.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPerfSourceTest {

    @Test
    fun parseCpuTimesAndSinceBootUsage() {
        val times = parseCpuTimes(
            """
            cpu  100 0 100 800 0 0 0 0 0 0
            cpu0 50 0 50 400 0 0 0 0 0 0
            cpu1 25 0 25 450 0 0 0 0 0 0
            intr 12345
            """.trimIndent()
        )
        assertEquals(3, times.size)
        assertEquals(1000L, times["cpu"]!!.total)
        assertEquals(200L, times["cpu"]!!.busy)
        assertEquals(20f, cpuUsagePercent(null, times["cpu"]!!), 0.001f)
        assertEquals(10f, cpuUsagePercent(null, times["cpu1"]!!), 0.001f)
    }

    @Test
    fun usagePercentUsesDelta() {
        val prev = CpuTime(busy = 200, total = 1000)
        val curr = CpuTime(busy = 300, total = 2000)
        assertEquals(10f, cpuUsagePercent(prev, curr), 0.001f)
        assertEquals(0f, cpuUsagePercent(curr, curr), 0.001f)
    }

    @Test
    fun parseSelfCpuTicksReadsUtimeAndStime() {
        val stat = "1234 (my app) S 1 2 3 4 -1 100 200 0 0 0 30 12 0 0 10 -10 5 0 999"
        assertEquals(42L, parseSelfCpuTicks(stat))
        assertEquals(null, parseSelfCpuTicks("no parens here"))
    }

    @Test
    fun parseMeminfoConvertsKbToBytes() {
        val mem = parseMeminfo(
            """
            MemTotal:       1000 kB
            MemAvailable:    400 kB
            Cached:          100 kB
            """.trimIndent()
        )
        assertEquals(1000L * 1024L, mem["MemTotal"])
        assertEquals(400L * 1024L, mem["MemAvailable"])
        assertTrue(mem["Missing"] == null)
    }

    @Test
    fun diskSectorTotalsSumsWholeDisksOnly() {
        val totals = parseDiskSectorTotals(
            """
              8    0 sda 0 0 100 0 0 0 50 0
            179    0 mmcblk0 0 0 200 0 0 0 60 0
            179    1 mmcblk0p1 0 0 999 0 0 0 999 0
            259    0 nvme0n1 0 0 10 0 0 0 20 0
            """.trimIndent()
        )
        assertEquals(310L, totals.first)
        assertEquals(130L, totals.second)
    }
}
