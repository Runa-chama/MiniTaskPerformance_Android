package com.runachama.minitask_perf.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

internal data class CpuTime(val busy: Long, val total: Long)

internal fun parseCpuTimes(statText: String): Map<String, CpuTime> {
    val result = mutableMapOf<String, CpuTime>()
    for (line in statText.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 8) continue
        val name = parts[0]
        if (name != "cpu" && !Regex("cpu\\d+").matches(name)) continue
        val values = parts.drop(1).mapNotNull { it.toLongOrNull() }
        if (values.size < 8) continue
        val idle = values[3] + values[4]
        val total = values.take(8).sum()
        result[name] = CpuTime(busy = total - idle, total = total)
    }
    return result
}

internal fun cpuUsagePercent(prev: CpuTime?, curr: CpuTime): Float {
    if (curr.total <= 0) return 0f
    if (prev == null) {
        return (curr.busy.toFloat() / curr.total.toFloat() * 100f).coerceIn(0f, 100f)
    }
    val totalDelta = curr.total - prev.total
    if (totalDelta <= 0) return 0f
    val busyDelta = (curr.busy - prev.busy).coerceAtLeast(0)
    return (busyDelta.toFloat() / totalDelta.toFloat() * 100f).coerceIn(0f, 100f)
}

internal fun parseSelfCpuTicks(statText: String): Long? {
    val closeIdx = statText.lastIndexOf(')')
    if (closeIdx < 0) return null
    val rest = statText.substring(closeIdx + 1).trim().split(Regex("\\s+"))
    val utime = rest.getOrNull(11)?.toLongOrNull() ?: return null
    val stime = rest.getOrNull(12)?.toLongOrNull() ?: return null
    return utime + stime
}

internal fun parseMeminfo(meminfoText: String): Map<String, Long> {
    val result = mutableMapOf<String, Long>()
    for (line in meminfoText.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 2) continue
        val key = parts[0].trimEnd(':')
        val valueKb = parts[1].toLongOrNull() ?: continue
        result[key] = valueKb * 1024L
    }
    return result
}

internal fun parseDiskSectorTotals(diskstatsText: String): Pair<Long, Long> {
    var readSectors = 0L
    var writtenSectors = 0L
    val wholeDisk = Regex("(mmcblk\\d+|sd[a-z]+|nvme\\d+n\\d+)")
    for (line in diskstatsText.lineSequence()) {
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 10) continue
        if (!wholeDisk.matches(parts[2])) continue
        readSectors += parts[5].toLongOrNull() ?: 0L
        writtenSectors += parts[9].toLongOrNull() ?: 0L
    }
    return readSectors to writtenSectors
}

// この端末自身の情報を SysLoad 形式で集める。公開APIと /proc で読める範囲だけを使う。
class LocalPerfSource(private val context: Context) {

    val deviceName: String
        get() = Build.MODEL

    private var lastCpuTimes: Map<String, CpuTime>? = null
    private var lastSelfTicks: Long? = null
    private var lastSampleAtMs = 0L
    private var lastRxBytes = -1L
    private var lastTxBytes = -1L
    private var lastDiskReadSectors = -1L
    private var lastDiskWrittenSectors = -1L
    private var seq = 0L

    @Suppress("DEPRECATION")
    fun sample(): PerfEnvelope {
        val now = System.currentTimeMillis()
        val elapsedSec = if (lastSampleAtMs > 0) {
            ((now - lastSampleAtMs).toDouble() / 1000.0).coerceAtLeast(0.001)
        } else {
            0.0
        }

        val cpuTimes = parseCpuTimes(readText("/proc/stat") ?: "")
        val prevCpuTimes = lastCpuTimes
        val coreCount = Runtime.getRuntime().availableProcessors()
        val cpuUsage: Float
        val coreUsage: List<Float>
        if (cpuTimes.containsKey("cpu")) {
            cpuUsage = cpuUsagePercent(prevCpuTimes?.get("cpu"), cpuTimes.getValue("cpu"))
            coreUsage = (0 until coreCount).map { idx ->
                cpuTimes["cpu$idx"]?.let { cpuUsagePercent(prevCpuTimes?.get("cpu$idx"), it) } ?: 0f
            }
        } else {
            // 全体の統計が読めない端末では自プロセスの使用率で代替する
            val selfTicks = parseSelfCpuTicks(readText("/proc/self/stat") ?: "")
            val prevSelf = lastSelfTicks
            cpuUsage = if (prevSelf != null && selfTicks != null && elapsedSec > 0) {
                val deltaSec = (selfTicks - prevSelf).coerceAtLeast(0) / 100.0
                ((deltaSec / elapsedSec * 100.0) / coreCount).toFloat().coerceIn(0f, 100f)
            } else {
                0f
            }
            coreUsage = List(coreCount) { cpuUsage }
            if (selfTicks != null) {
                lastSelfTicks = selfTicks
            }
        }

        val mem = parseMeminfo(readText("/proc/meminfo") ?: "")
        val memTotal = mem["MemTotal"] ?: 0L
        val memAvailable = mem["MemAvailable"] ?: 0L
        val memUsed = (memTotal - memAvailable).coerceAtLeast(0L)

        val (readSectors, writtenSectors) = parseDiskSectorTotals(readText("/proc/diskstats") ?: "")
        val diskReadBps = if (lastDiskReadSectors >= 0 && elapsedSec > 0) {
            ((readSectors - lastDiskReadSectors).coerceAtLeast(0L) * 512L / elapsedSec).toLong()
        } else 0L
        val diskWriteBps = if (lastDiskWrittenSectors >= 0 && elapsedSec > 0) {
            ((writtenSectors - lastDiskWrittenSectors).coerceAtLeast(0L) * 512L / elapsedSec).toLong()
        } else 0L

        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val recvBps = if (lastRxBytes >= 0 && elapsedSec > 0 && rx >= 0) {
            ((rx - lastRxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
        } else 0L
        val sentBps = if (lastTxBytes >= 0 && elapsedSec > 0 && tx >= 0) {
            ((tx - lastTxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
        } else 0L

        val statFs = try {
            StatFs(Environment.getDataDirectory().path)
        } catch (_: Exception) {
            null
        }

        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val connectivity = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = connectivity?.activeNetwork
        val capabilities = activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifiInfo = if (isWifi) {
            try {
                wifiManager?.connectionInfo
            } catch (_: Exception) {
                null
            }
        } else null

        val (ipv4, ipv6) = localAddresses()

        val disk = DiskInfo(
            id = "internal",
            label = "内部ストレージ",
            letters = emptyList(),
            readBps = diskReadBps,
            writeBps = diskWriteBps,
            activePct = 0f,
            responseMs = 0f,
            typeLabel = "StatFs",
            free = statFs?.availableBytes ?: 0L,
            total = statFs?.totalBytes ?: 0L,
            smart = null,
        )

        val rssi = wifiInfo?.rssi
        val wifiStandard = if (Build.VERSION.SDK_INT >= 30) {
            when (wifiInfo?.wifiStandard) {
                4 -> "Wi-Fi 5"
                5 -> "Wi-Fi 6"
                6 -> "Wi-Fi 6E"
                7 -> "Wi-Fi 7"
                else -> null
            }
        } else null

        val adapter = AdapterSample(
            id = "local",
            label = Build.MODEL,
            description = when {
                isWifi -> "Wi-Fi"
                isCellular -> "Cellular"
                else -> "Network"
            },
            isWifi = isWifi,
            recvBps = recvBps,
            sentBps = sentBps,
            ipv4 = ipv4,
            ipv6 = ipv6,
            linkSpeedBps = wifiInfo?.linkSpeed?.takeIf { it > 0 }?.let { it * 1_000_000L } ?: 0L,
            status = if (activeNetwork != null) "接続中" else "切断",
            ssid = "",
            signalPct = if (isWifi && rssi != null) {
                try {
                    WifiManager.calculateSignalLevel(rssi, 100)
                } catch (_: Exception) {
                    0
                }
            } else 0,
            wifiStandard = wifiStandard,
            signalDbm = rssi?.takeIf { isWifi && it in -100..0 },
        )

        val gpu = GpuInfo(
            id = "0",
            label = Build.MODEL,
            model = "${Build.MANUFACTURER} ${Build.MODEL}",
            usage = 0f,
            memUsed = 0L,
            memTotal = 0L,
            engines = emptyList(),
        )

        val load = SysLoad(
            cpu = cpuUsage,
            memUsed = memUsed,
            memTotal = memTotal,
            coreUsage = coreUsage,
            disks = listOf(disk),
            gpus = listOf(gpu),
            adapters = listOf(adapter),
            cpuBrand = readCpuBrand(),
            cpuFreqMhz = readCpuFreqMhz(),
            logicalCores = coreCount,
            cpuPhysicalCores = readPhysicalCoreCount(coreCount),
            cpuTempC = readCpuTempC(),
            memAvailable = memAvailable,
            commitUsed = mem["Committed_AS"] ?: 0L,
            commitLimit = mem["CommitLimit"] ?: 0L,
            cached = mem["Cached"] ?: 0L,
            kernelPaged = mem["Slab"] ?: 0L,
            kernelNonpaged = 0L,
            processes = countProcesses(),
            threads = countThreads(),
            handles = try {
                File("/proc/self/fd").list()?.size ?: 0
            } catch (_: Exception) {
                0
            },
            uptimeSecs = SystemClock.elapsedRealtime() / 1000L,
        )

        seq++
        val envelope = PerfEnvelope(
            protocol = 1,
            appVersion = com.runachama.minitask_perf.BuildConfig.VERSION_NAME,
            host = Build.MODEL,
            seq = seq,
            ageMs = 0L,
            intervalMs = 1000,
            load = load,
        )

        lastCpuTimes = cpuTimes
        lastSampleAtMs = now
        lastRxBytes = rx
        lastTxBytes = tx
        lastDiskReadSectors = readSectors
        lastDiskWrittenSectors = writtenSectors

        return envelope
    }

    private fun readText(path: String): String? {
        return try {
            File(path).readText()
        } catch (_: Exception) {
            null
        }
    }

    private fun readCpuBrand(): String {
        val cpuinfo = readText("/proc/cpuinfo") ?: return Build.HARDWARE ?: ""
        for (line in cpuinfo.lineSequence()) {
            val parts = line.split(':', limit = 2)
            if (parts.size != 2) continue
            val key = parts[0].trim().lowercase()
            if (key == "model name" || key == "hardware") {
                val value = parts[1].trim()
                if (value.isNotEmpty()) return value
            }
        }
        return if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE ?: ""
    }

    private fun readCpuFreqMhz(): Long {
        for (path in listOf(
            "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq",
            "/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_cur_freq",
        )) {
            val khz = readText(path)?.trim()?.toLongOrNull()
            if (khz != null && khz > 0) return khz / 1000L
        }
        return 0L
    }

    private fun readPhysicalCoreCount(logical: Int): Int? {
        val pairs = mutableSetOf<Pair<String, String>>()
        for (i in 0 until logical) {
            val base = "/sys/devices/system/cpu/cpu$i/topology"
            val pkg = readText("$base/physical_package_id")?.trim() ?: return null
            val core = readText("$base/core_id")?.trim() ?: return null
            pairs.add(pkg to core)
        }
        return pairs.size.takeIf { it > 0 }
    }

    private fun readCpuTempC(): Float? {
        val root = File("/sys/class/thermal")
        val zones = try {
            root.listFiles()?.filter { it.isDirectory && it.name.startsWith("thermal_zone") }
        } catch (_: Exception) {
            null
        } ?: return null
        for (zone in zones) {
            val type = try {
                File(zone, "type").readText().trim().lowercase()
            } catch (_: Exception) {
                continue
            }
            if (!type.contains("cpu") && !type.contains("soc")) continue
            val milli = try {
                File(zone, "temp").readText().trim().toLongOrNull()
            } catch (_: Exception) {
                null
            } ?: continue
            val temp = milli / 1000f
            if (temp in 0f..150f) return temp
        }
        return null
    }

    private fun countProcesses(): Int {
        val entries = try {
            File("/proc").listFiles()
        } catch (_: Exception) {
            null
        } ?: return 0
        return entries.count { it.isDirectory && it.name.all { ch -> ch.isDigit() } }
    }

    private fun countThreads(): Int {
        val entries = try {
            File("/proc").listFiles()
        } catch (_: Exception) {
            null
        } ?: return 0
        var total = 0
        for (entry in entries) {
            if (!entry.isDirectory || !entry.name.all { it.isDigit() }) continue
            val status = try {
                File(entry, "status").readText()
            } catch (_: Exception) {
                continue
            }
            for (line in status.lineSequence()) {
                if (line.startsWith("Threads:")) {
                    total += line.substringAfter("Threads:").trim().toIntOrNull() ?: 0
                    break
                }
            }
        }
        return total
    }

    private fun localAddresses(): Pair<List<String>, List<String>> {
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return ipv4 to ipv6
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    when (addr) {
                        is Inet4Address -> if (!addr.isLoopbackAddress) {
                            ipv4.add(addr.hostAddress ?: continue)
                        }
                        is Inet6Address -> if (!addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                            ipv6.add(addr.hostAddress ?: continue)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // アドレスが取れなくても計測自体は続ける
        }
        return ipv4 to ipv6
    }
}
