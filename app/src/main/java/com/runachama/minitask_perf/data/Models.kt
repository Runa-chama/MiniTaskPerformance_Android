package com.runachama.minitask_perf.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PerfEnvelope(
    val protocol: Int = 0,
    val appVersion: String = "",
    val host: String = "",
    val seq: Long = 0,
    val ageMs: Long = 0,
    val intervalMs: Int = 0,
    val load: SysLoad = SysLoad(),
)

@Serializable
data class RemoteInfo(
    val protocol: Int = 0,
    val appVersion: String = "",
    val host: String = "",
    val intervalMs: Int = 0,
)

@Serializable
data class SysLoad(
    val cpu: Float = 0f,
    val memUsed: Long = 0,
    val memTotal: Long = 0,
    val rom: Float = 0f,
    val gpu: Float = 0f,
    val npu: Float = 0f,
    val npuAvailable: Boolean = false,
    val npuDevicePresent: Boolean = false,
    val coreUsage: List<Float> = emptyList(),
    @Serializable(with = PairStringFloatListSerializer::class)
    val gpuEngines: List<Pair<String, Float>> = emptyList(),
    @Serializable(with = PairStringFloatListSerializer::class)
    val npuEngines: List<Pair<String, Float>> = emptyList(),
    val disks: List<DiskInfo> = emptyList(),
    val gpus: List<GpuInfo> = emptyList(),
    val npus: List<NpuInfo> = emptyList(),
    val adapters: List<AdapterSample> = emptyList(),
    val gpuDedicated: Long = 0,
    val gpuShared: Long = 0,
    val npuDedicated: Long = 0,
    val npuShared: Long = 0,
    val cpuBrand: String = "",
    val cpuFreqMhz: Long = 0,
    val logicalCores: Int = 0,
    val cpuBaseMhz: Int? = null,
    val cpuPhysicalCores: Int? = null,
    val cpuVirtualization: Boolean? = null,
    @Serializable(with = PairStringLongListSerializer::class)
    val cpuCaches: List<Pair<String, Long>> = emptyList(),
    val memFormFactor: String? = null,
    val memSlotsUsed: Int? = null,
    val memSlotsTotal: Int? = null,
    val cpuTempC: Float? = null,
    val gpuTemps: List<Float?> = emptyList(),
    val memAvailable: Long = 0,
    val commitUsed: Long = 0,
    val commitLimit: Long = 0,
    val cached: Long = 0,
    val kernelPaged: Long = 0,
    val kernelNonpaged: Long = 0,
    val processes: Int = 0,
    val threads: Int = 0,
    val handles: Int = 0,
    val uptimeSecs: Long = 0,
)

@Serializable
data class DiskInfo(
    val id: String = "",
    val label: String = "",
    val letters: List<String> = emptyList(),
    val readBps: Long = 0,
    val writeBps: Long = 0,
    val activePct: Float = 0f,
    val responseMs: Float = 0f,
    val typeLabel: String = "",
    val free: Long = 0,
    val total: Long = 0,
    val smart: SmartInfo? = null,
)

@Serializable
data class GpuInfo(
    val id: String = "",
    val label: String = "",
    val model: String = "",
    val usage: Float = 0f,
    val memUsed: Long = 0,
    val memTotal: Long = 0,
    @Serializable(with = PairStringFloatListSerializer::class)
    val engines: List<Pair<String, Float>> = emptyList(),
)

@Serializable
data class NpuInfo(
    val id: String = "",
    val label: String = "",
    val name: String = "",
    val usage: Float = 0f,
    @Serializable(with = PairStringFloatListSerializer::class)
    val engines: List<Pair<String, Float>> = emptyList(),
)

@Serializable
data class AdapterSample(
    val id: String = "",
    val label: String = "",
    val description: String = "",
    val isWifi: Boolean = false,
    val recvBps: Long = 0,
    val sentBps: Long = 0,
    val ipv4: List<String> = emptyList(),
    val ipv6: List<String> = emptyList(),
    val ipv4Global: List<String> = emptyList(),
    val ipv4Local: List<String> = emptyList(),
    val ipv6Global: List<String> = emptyList(),
    val ipv6Local: List<String> = emptyList(),
    val linkSpeedBps: Long = 0,
    val status: String = "",
    val ssid: String = "",
    val signalPct: Int = 0,
    val wifiStandard: String? = null,
    val signalDbm: Int? = null,
)

@Serializable
data class SmartInfo(
    val available: Boolean = false,
    val model: String = "",
    val serial: String = "",
    val firmware: String = "",
    val `interface`: String = "",
    val healthPct: Int? = null,
    val temperatureC: Int? = null,
    val status: SmartStatus = SmartStatus.Unknown,
    val powerOnHours: Long? = null,
    val powerCycles: Long? = null,
    val totalReadsGb: Double? = null,
    val totalWritesGb: Double? = null,
    val attributes: List<SmartAttribute> = emptyList(),
    @Serializable(with = PairStringStringListSerializer::class)
    val extra: List<Pair<String, String>> = emptyList(),
)

@Serializable
enum class SmartStatus {
    Good,
    Caution,
    Bad,
    @SerialName("Unknown")
    Unknown,
}

@Serializable
data class SmartAttribute(
    val id: Int = 0,
    val name: String = "",
    val current: Int = 0,
    val worst: Int = 0,
    val threshold: Int = 0,
    val raw: Long = 0,
    val rawText: String = "",
)
