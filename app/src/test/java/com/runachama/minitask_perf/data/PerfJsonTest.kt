package com.runachama.minitask_perf.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfJsonTest {

    private val sample = """
        {
          "protocol": 1,
          "app_version": "0.3.23",
          "host": "TESTPC",
          "seq": 42,
          "age_ms": 10,
          "interval_ms": 1000,
          "load": {
            "cpu": 12.5,
            "gpu_engines": [["3D", 55.5], ["Copy", 1.5]],
            "npu_engines": [["Compute", 7.5]],
            "cpu_caches": [["L1 Cache", 32768], ["L3 Cache", 33554432]],
            "disks": [
              {
                "id": "0",
                "smart": {
                  "available": true,
                  "model": "SSD",
                  "extra": [["power_on_hours_text", "123"]]
                }
              }
            ],
            "gpus": [
              {"id": "0", "engines": [["3D", 42.0]]}
            ],
            "npus": [
              {"id": "0", "engines": [["NPU", 3.25]]}
            ]
          }
        }
    """.trimIndent()

    @Test
    fun pairSecondElementTypesMatchDeclaration() {
        val envelope = perfJson.decodeFromString<PerfEnvelope>(sample)
        val load = envelope.load

        val cacheSecond = load.cpuCaches[0].second
        assertTrue(
            "cpuCaches[0].second は Long のはずが ${cacheSecond?.javaClass?.name}: $cacheSecond",
            cacheSecond is Long,
        )
        assertEquals(32768L, cacheSecond)
        // CpuTab と同じ分解の使い方でも落ちないこと
        val (cacheName, cacheSize) = load.cpuCaches[0]
        assertEquals("L1 Cache", cacheName)
        assertEquals(32768L, cacheSize)

        val gpuEngineSecond = load.gpuEngines[0].second
        assertTrue(
            "gpuEngines[0].second は Float のはずが ${gpuEngineSecond?.javaClass?.name}: $gpuEngineSecond",
            gpuEngineSecond is Float,
        )
        assertEquals(55.5f, gpuEngineSecond)

        val gpuSecond = load.gpus[0].engines[0].second
        assertTrue(
            "gpus[0].engines[0].second は Float のはずが ${gpuSecond?.javaClass?.name}: $gpuSecond",
            gpuSecond is Float,
        )

        val npuSecond = load.npus[0].engines[0].second
        assertTrue(
            "npus[0].engines[0].second は Float のはずが ${npuSecond?.javaClass?.name}: $npuSecond",
            npuSecond is Float,
        )

        val extraSecond = load.disks[0].smart!!.extra[0].second
        assertTrue(
            "smart.extra[0].second は String のはずが ${extraSecond?.javaClass?.name}: $extraSecond",
            extraSecond is String,
        )
        assertEquals("123", extraSecond)
    }
}
