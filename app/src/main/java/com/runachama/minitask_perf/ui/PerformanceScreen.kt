package com.runachama.minitask_perf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runachama.minitask_perf.data.AppSettings
import com.runachama.minitask_perf.data.SysLoad
import java.util.Locale

private val tabLabels = listOf("CPU", "メモリ", "ディスク", "ネットワーク", "GPU", "NPU")

@Composable
fun PerformanceScreen(viewModel: PerfViewModel) {
    val status by viewModel.status.collectAsState()
    val envelope by viewModel.envelope.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val cpuHistory by viewModel.cpuHistory.collectAsState()
    val memHistory by viewModel.memHistory.collectAsState()
    val gpuHistory by viewModel.gpuHistory.collectAsState()
    val npuHistory by viewModel.npuHistory.collectAsState()
    val netRecvHistory by viewModel.netRecvHistory.collectAsState()
    val netSentHistory by viewModel.netSentHistory.collectAsState()
    val diskReadHistory by viewModel.diskReadHistory.collectAsState()
    val diskWriteHistory by viewModel.diskWriteHistory.collectAsState()
    val coreHistory by viewModel.coreHistory.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        // 接続先選択
        TargetSelector(viewModel, settings)

        // 接続状態バー
        ConnectionStatusBar(status)

        // タブ行
        TabRow(selectedTabIndex = selectedTab) {
            tabLabels.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == index) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                )
            }
        }

        // タブコンテンツ
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val load = envelope?.load
            val smoothing = settings.graphSmoothing
            when (selectedTab) {
                0 -> if (load != null) CpuTab(load, settings.tempUnit, cpuHistory, coreHistory, smoothing) else EmptyState()
                1 -> if (load != null) MemoryTab(load, memHistory, smoothing) else EmptyState()
                2 -> if (load != null) DiskTab(load, diskReadHistory, diskWriteHistory, smoothing) else EmptyState()
                3 -> if (load != null) NetworkTab(load, netRecvHistory, netSentHistory, smoothing) else EmptyState()
                4 -> if (load != null) GpuTab(load, gpuHistory, smoothing) else EmptyState()
                5 -> if (load != null) NpuTab(load, npuHistory, smoothing) else EmptyState()
            }
        }
    }
}

@Composable
private fun TargetSelector(viewModel: PerfViewModel, settings: AppSettings) {
    val targets = settings.targets
    val selectedName = settings.selectedTargetName
    var expanded by remember { mutableStateOf(false) }
    val fieldText = if (selectedName.isBlank() || selectedName == LOCAL_TARGET_NAME) {
        "このスマートフォン"
    } else {
        selectedName
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        OutlinedTextField(
            value = fieldText,
            onValueChange = {},
            readOnly = true,
            label = { Text("接続先") },
            trailingIcon = {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // 読み取り専用の入力欄はタップを受け取らないため、上に透明な領域を重ねてメニューを開く
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("このスマートフォン") },
                onClick = {
                    expanded = false
                    viewModel.selectLocal()
                },
            )
            if (targets.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("「接続先」タブで PC を登録してください") },
                    onClick = { expanded = false },
                    enabled = false,
                )
            } else {
                for (target in targets) {
                    DropdownMenuItem(
                        text = { Text("${target.name} (${target.host}:${target.port})") },
                        onClick = {
                            expanded = false
                            viewModel.selectTarget(target.name)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBar(status: ConnectionStatus) {
    val (color, text) = when (status.phase) {
        ConnectionStatus.Phase.Connected -> Color(0xFF4CAF50) to "接続中 (${status.rttMs} ms)"
        ConnectionStatus.Phase.Connecting -> Color(0xFFFFC107) to "接続中..."
        ConnectionStatus.Phase.Error -> Color(0xFFF44336) to "切断: ${status.error ?: "再試行中"}"
        ConnectionStatus.Phase.Disconnected -> Color(0xFF9E9E9E) to "未接続"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 13.sp,
        )
        if (status.host.isNotEmpty()) {
            Text(
                text = status.host,
                color = Color(0xFFAAAAAA),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("接続先が選択されていません", fontWeight = FontWeight.Bold)
            Text("「接続先」タブで PC を登録し、選択してください。", fontSize = 13.sp)
        }
    }
}

@Composable
private fun CpuTab(
    load: SysLoad,
    tempUnit: String,
    history: List<Float>,
    coreHistory: List<List<Float>>,
    smoothing: Boolean,
) {
    var showCores by remember { mutableStateOf(false) }
    val coreCount = coreHistory.maxOfOrNull { it.size } ?: 0
    val showingCores = showCores && coreCount > 0

    if (showingCores) {
        CoreHistoryGraphs(
            coreHistory = coreHistory,
            coreCount = coreCount,
            smoothing = smoothing,
            onDoubleTap = { showCores = false },
        )
    } else {
        HistoryGraphSection(
            title = "CPU 使用率の推移",
            series = listOf(
                PerfChartSeries(history, android.graphics.Color.parseColor("#4FC3F7"))
            ),
            fixedMax = 100f,
            smoothing = smoothing,
            formatValue = { "${String.format(Locale.getDefault(), "%.1f", it)}%" },
            hint = "ダブルタップでコア数表示に切り替えます",
            onDoubleTap = { showCores = !showCores },
        )
    }

    SectionCard("CPU") {
        DetailRow("利用率", "${String.format(Locale.getDefault(), "%.1f", load.cpu)}%")
        DetailRow("速度", "${load.cpuFreqMhz} MHz")
        if (load.cpuBaseMhz != null) {
            DetailRow("基本速度", "${load.cpuBaseMhz} MHz")
        }
        DetailRow("コア数", "${load.logicalCores} 論理 / ${load.cpuPhysicalCores ?: load.logicalCores} 物理")
        if (load.cpuTempC != null) {
            val temp = if (tempUnit == "f") load.cpuTempC * 9 / 5 + 32 else load.cpuTempC
            val unit = if (tempUnit == "f") "°F" else "°C"
            DetailRow("温度", "${String.format(Locale.getDefault(), "%.0f", temp)}$unit")
        }
        DetailRow("仮想化", if (load.cpuVirtualization == true) "有効" else "無効/不明")
        DetailRow("プロセス数", "${load.processes}")
        DetailRow("スレッド数", "${load.threads}")
        DetailRow("ハンドル数", "${load.handles}")
        DetailRow("稼働時間", formatUptime(load.uptimeSecs))
        if (load.cpuBrand.isNotEmpty()) {
            DetailRow("プロセッサ", load.cpuBrand)
        }
        if (load.cpuCaches.isNotEmpty()) {
            load.cpuCaches.forEach { (name, size) ->
                DetailRow(name, formatBytes(size))
            }
        }
    }

    // コアごとの使用率
    if (load.coreUsage.isNotEmpty()) {
        SectionCard("論理プロセッサ (${load.coreUsage.size})") {
            load.coreUsage.chunked(4).forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEachIndexed { idx, usage ->
                        val coreIndex = rowIndex * 4 + idx
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Core $coreIndex", fontSize = 11.sp, color = Color.Gray)
                            Text("${String.format(Locale.getDefault(), "%.0f", usage)}%", fontSize = 13.sp)
                        }
                    }
                    repeat(4 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryTab(load: SysLoad, history: List<Float>, smoothing: Boolean) {
    val memPct = if (load.memTotal > 0) load.memUsed.toFloat() / load.memTotal.toFloat() * 100f else 0f

    HistoryGraphSection(
        title = "メモリ使用率の推移",
        series = listOf(
            PerfChartSeries(history, android.graphics.Color.parseColor("#BA68C8"))
        ),
        fixedMax = 100f,
        smoothing = smoothing,
        formatValue = { "${String.format(Locale.getDefault(), "%.1f", it)}%" },
    )

    SectionCard("メモリ") {
        DetailRow("使用中", "${formatBytes(load.memUsed)} / ${formatBytes(load.memTotal)} (${String.format(Locale.getDefault(), "%.0f", memPct)}%)")
        DetailRow("利用可能", formatBytes(load.memAvailable))
        DetailRow("コミット済み", "${formatBytes(load.commitUsed)} / ${formatBytes(load.commitLimit)}")
        DetailRow("キャッシュ済み", formatBytes(load.cached))
        DetailRow("ページ プール", formatBytes(load.kernelPaged))
        DetailRow("非ページ プール", formatBytes(load.kernelNonpaged))
        if (load.memFormFactor != null) {
            DetailRow("フォームファクタ", load.memFormFactor)
        }
        if (load.memSlotsUsed != null && load.memSlotsTotal != null) {
            DetailRow("スロット", "${load.memSlotsUsed} / ${load.memSlotsTotal} 使用")
        }
    }
}

@Composable
private fun DiskTab(load: SysLoad, readHistory: List<Float>, writeHistory: List<Float>, smoothing: Boolean) {
    if (load.disks.isEmpty()) {
        Text("ディスクが検出されていません", color = Color.Gray)
        return
    }

    HistoryGraphSection(
        title = "ディスクの推移",
        series = listOf(
            PerfChartSeries(
                readHistory,
                android.graphics.Color.parseColor("#4FC3F7"),
                label = "読み取り",
            ),
            PerfChartSeries(
                writeHistory,
                android.graphics.Color.parseColor("#BA68C8"),
                label = "書き込み",
            ),
        ),
        fixedMax = null,
        smoothing = smoothing,
        formatValue = { formatRate(it.toLong()) },
    )

    load.disks.forEach { disk ->
        SectionCard(disk.label.ifEmpty { "ディスク ${disk.id}" }) {
            DetailRow("種類", disk.typeLabel)
            DetailRow("読み取り", formatRate(disk.readBps))
            DetailRow("書き込み", formatRate(disk.writeBps))
            DetailRow("アクティブ", "${String.format(Locale.getDefault(), "%.0f", disk.activePct)}%")
            DetailRow("応答時間", "${String.format(Locale.getDefault(), "%.1f", disk.responseMs)} ms")
            DetailRow("容量", "${formatBytes(disk.free)} 空き / ${formatBytes(disk.total)} 合計")
            if (disk.letters.isNotEmpty()) {
                DetailRow("ドライブレター", disk.letters.joinToString(", "))
            }

            disk.smart?.let { smart ->
                Spacer(modifier = Modifier.height(8.dp))
                Text("SMART", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val statusText = when (smart.status) {
                    com.runachama.minitask_perf.data.SmartStatus.Good -> "正常"
                    com.runachama.minitask_perf.data.SmartStatus.Caution -> "注意"
                    com.runachama.minitask_perf.data.SmartStatus.Bad -> "異常"
                    com.runachama.minitask_perf.data.SmartStatus.Unknown -> "取得不可"
                }
                val healthText = smart.healthPct?.let { "$statusText ($it%)" } ?: statusText
                DetailRow("健康状態", healthText)
                smart.temperatureC?.let { DetailRow("温度", "${it}°C") }
                DetailRow("モデル", smart.model)
                DetailRow("シリアル", smart.serial)
                DetailRow("ファームウェア", smart.firmware)
                DetailRow("インターフェイス", smart.`interface`)
                smart.powerOnHours?.let { DetailRow("電源投入時間", "${it} 時間") }
                smart.powerCycles?.let { DetailRow("電源投入回数", "$it 回") }
                smart.totalReadsGb?.let { DetailRow("総読み取り量", "${String.format(Locale.getDefault(), "%.1f", it)} GB") }
                smart.totalWritesGb?.let { DetailRow("総書き込み量", "${String.format(Locale.getDefault(), "%.1f", it)} GB") }

                if (smart.attributes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("SMART 属性", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    smart.attributes.forEach { attr ->
                        DetailRow(
                            "${attr.id}: ${attr.name}",
                            "現在値 ${attr.current} / 最悪値 ${attr.worst} / しきい値 ${attr.threshold} / 生: ${attr.rawText}"
                        )
                    }
                }
                if (smart.extra.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    smart.extra.forEach { (key, value) ->
                        DetailRow(key, value)
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkTab(
    load: SysLoad,
    recvHistory: List<Float>,
    sentHistory: List<Float>,
    smoothing: Boolean,
) {
    if (load.adapters.isEmpty()) {
        Text("ネットワーク アダプターが検出されていません", color = Color.Gray)
        return
    }

    HistoryGraphSection(
        title = "ネットワークの推移",
        series = listOf(
            PerfChartSeries(
                recvHistory,
                android.graphics.Color.parseColor("#4FC3F7"),
                label = "受信",
            ),
            PerfChartSeries(
                sentHistory,
                android.graphics.Color.parseColor("#FFB74D"),
                label = "送信",
            ),
        ),
        fixedMax = null,
        smoothing = smoothing,
        formatValue = { formatRate(it.toLong()) },
    )

    load.adapters.forEach { adapter ->
        SectionCard(adapter.label.ifEmpty { adapter.id }) {
            DetailRow("説明", adapter.description)
            DetailRow("受信", formatRate(adapter.recvBps))
            DetailRow("送信", formatRate(adapter.sentBps))
            DetailRow("状態", adapter.status)
            DetailRow("リンク速度", formatLinkSpeed(adapter.linkSpeedBps))
            if (adapter.ipv4.isNotEmpty()) {
                DetailRow("IPv4", adapter.ipv4.joinToString(", "))
            }
            if (adapter.ipv6.isNotEmpty()) {
                DetailRow("IPv6", adapter.ipv6.joinToString(", "))
            }
            if (adapter.isWifi) {
                if (adapter.ssid.isNotEmpty()) {
                    DetailRow("SSID", adapter.ssid)
                }
                DetailRow("信号強度", "${adapter.signalPct}%")
                adapter.wifiStandard?.let { DetailRow("規格", it) }
                adapter.signalDbm?.let { DetailRow("RSSI", "${it} dBm") }
            }
        }
    }
}

@Composable
private fun GpuTab(load: SysLoad, history: List<Float>, smoothing: Boolean) {
    HistoryGraphSection(
        title = "GPU 使用率の推移",
        series = listOf(
            PerfChartSeries(history, android.graphics.Color.parseColor("#81C784"))
        ),
        fixedMax = 100f,
        smoothing = smoothing,
        formatValue = { "${String.format(Locale.getDefault(), "%.1f", it)}%" },
    )

    SectionCard("GPU") {
        DetailRow("使用率", "${String.format(Locale.getDefault(), "%.1f", load.gpu)}%")
        DetailRow("専用メモリ", formatBytes(load.gpuDedicated))
        DetailRow("共有メモリ", formatBytes(load.gpuShared))
    }

    if (load.gpus.isNotEmpty()) {
        load.gpus.forEachIndexed { index, gpu ->
            SectionCard(gpu.label.ifEmpty { "GPU ${gpu.id}" }) {
                DetailRow("モデル", gpu.model)
                DetailRow("使用率", "${String.format(Locale.getDefault(), "%.1f", gpu.usage)}%")
                DetailRow("メモリ", "${formatBytes(gpu.memUsed)} / ${formatBytes(gpu.memTotal)}")
                load.gpuTemps.getOrNull(index)?.let { temp ->
                    DetailRow("温度", "${String.format(Locale.getDefault(), "%.0f", temp)}°C")
                }
                if (gpu.engines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("エンジン", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    gpu.engines.forEach { (name, usage) ->
                        DetailRow(name, "${String.format(Locale.getDefault(), "%.1f", usage)}%")
                    }
                }
            }
        }
    }

    if (load.gpuEngines.isNotEmpty()) {
        SectionCard("GPU エンジン (全体)") {
            load.gpuEngines.forEach { (name, usage) ->
                DetailRow(name, "${String.format(Locale.getDefault(), "%.1f", usage)}%")
            }
        }
    }
}

@Composable
private fun NpuTab(load: SysLoad, history: List<Float>, smoothing: Boolean) {
    HistoryGraphSection(
        title = "NPU 使用率の推移",
        series = listOf(
            PerfChartSeries(history, android.graphics.Color.parseColor("#FFA000"))
        ),
        fixedMax = 100f,
        smoothing = smoothing,
        formatValue = { "${String.format(Locale.getDefault(), "%.1f", it)}%" },
    )

    SectionCard("NPU") {
        DetailRow("使用率", "${String.format(Locale.getDefault(), "%.1f", load.npu)}%")
        DetailRow("専用メモリ", formatBytes(load.npuDedicated))
        DetailRow("共有メモリ", formatBytes(load.npuShared))
        DetailRow("デバイス", if (load.npuDevicePresent) "搭載" else "非搭載")
        DetailRow("カウンタ", if (load.npuAvailable) "利用可能" else "利用不可")
    }

    if (load.npus.isNotEmpty()) {
        load.npus.forEach { npu ->
            SectionCard(npu.label.ifEmpty { "NPU ${npu.id}" }) {
                DetailRow("名前", npu.name)
                DetailRow("使用率", "${String.format(Locale.getDefault(), "%.1f", npu.usage)}%")
                if (npu.engines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("エンジン", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    npu.engines.forEach { (name, usage) ->
                        DetailRow(name, "${String.format(Locale.getDefault(), "%.1f", usage)}%")
                    }
                }
            }
        }
    }

    if (load.npuEngines.isNotEmpty()) {
        SectionCard("NPU エンジン (全体)") {
            load.npuEngines.forEach { (name, usage) ->
                DetailRow(name, "${String.format(Locale.getDefault(), "%.1f", usage)}%")
            }
        }
    }
}

@Composable
private fun CoreHistoryGraphs(
    coreHistory: List<List<Float>>,
    coreCount: Int,
    smoothing: Boolean,
    onDoubleTap: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .pointerInput(onDoubleTap) {
                    detectTapGestures(onDoubleTap = { onDoubleTap() })
                },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CPU コアごとの推移", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("ダブルタップで全体表示に戻します", fontSize = 11.sp, color = Color.Gray)
            }
            // 横は最大4グラフまで並べ、残りは次の行に回す
            (0 until coreCount).toList().chunked(4).forEach { rowIndices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowIndices.forEach { idx ->
                        val current = coreHistory.lastOrNull()?.getOrElse(idx) { 0f } ?: 0f
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("Core $idx", fontSize = 11.sp, color = Color.Gray)
                            Text(
                                "${String.format(Locale.getDefault(), "%.0f", current)}%",
                                fontSize = 12.sp,
                            )
                            PerfLineChart(
                                series = listOf(
                                    PerfChartSeries(
                                        values = coreHistory.map { it.getOrElse(idx) { 0f } },
                                        color = coreColor(idx),
                                    )
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp),
                                maxValue = 100f,
                                smoothing = smoothing,
                            )
                        }
                    }
                    repeat(4 - rowIndices.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun coreColor(idx: Int): Int {
    val hue = (idx * 137.5f) % 360f
    return android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.75f, 0.95f))
}

@Composable
private fun HistoryGraphSection(
    title: String,
    series: List<PerfChartSeries>,
    fixedMax: Float?,
    smoothing: Boolean,
    formatValue: (Float) -> String,
    hint: String? = null,
    onDoubleTap: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (hint != null) {
                Text(hint, fontSize = 11.sp, color = Color.Gray)
            }
            PerfLineChart(
                series = series,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .then(
                        if (onDoubleTap != null) {
                            Modifier.pointerInput(onDoubleTap) {
                                detectTapGestures(onDoubleTap = { onDoubleTap() })
                            }
                        } else {
                            Modifier
                        }
                    ),
                maxValue = fixedMax,
                smoothing = smoothing,
            )
            series.forEach { s ->
                val prefix = if (s.label.isNotBlank()) "${s.label} " else ""
                DetailRow("${prefix}現在", formatValue(s.values.lastOrNull() ?: 0f))
                DetailRow("${prefix}最大", formatValue(s.values.maxOrNull() ?: 0f))
                DetailRow("${prefix}平均", formatValue(averageOrZero(s.values)))
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            content()
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFFAAAAAA))
        Text(value, fontSize = 13.sp)
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1L shl 30 -> "${String.format(Locale.getDefault(), "%.1f", bytes.toDouble() / (1L shl 30))} GB"
        bytes >= 1L shl 20 -> "${String.format(Locale.getDefault(), "%.0f", bytes.toDouble() / (1L shl 20))} MB"
        bytes >= 1L shl 10 -> "${String.format(Locale.getDefault(), "%.0f", bytes.toDouble() / (1L shl 10))} KB"
        else -> "$bytes B"
    }
}

private fun formatRate(bytesPerSec: Long): String {
    return when {
        bytesPerSec >= 1L shl 30 -> "${String.format(Locale.getDefault(), "%.1f", bytesPerSec.toDouble() / (1L shl 30))} GB/s"
        bytesPerSec >= 1L shl 20 -> "${String.format(Locale.getDefault(), "%.1f", bytesPerSec.toDouble() / (1L shl 20))} MB/s"
        bytesPerSec >= 1L shl 10 -> "${String.format(Locale.getDefault(), "%.0f", bytesPerSec.toDouble() / (1L shl 10))} KB/s"
        else -> "$bytesPerSec B/s"
    }
}

private fun formatLinkSpeed(bitsPerSec: Long): String {
    return when {
        bitsPerSec >= 1_000_000_000L -> "${String.format(Locale.getDefault(), "%.1f", bitsPerSec.toDouble() / 1_000_000_000L)} Gbps"
        bitsPerSec >= 1_000_000L -> "${String.format(Locale.getDefault(), "%.0f", bitsPerSec.toDouble() / 1_000_000L)} Mbps"
        bitsPerSec >= 1_000L -> "${String.format(Locale.getDefault(), "%.0f", bitsPerSec.toDouble() / 1_000L)} Kbps"
        else -> "$bitsPerSec bps"
    }
}

private fun formatUptime(seconds: Long): String {
    val days = seconds / 86400
    val hours = (seconds % 86400) / 3600
    val minutes = (seconds % 3600) / 60
    return buildString {
        if (days > 0) append("${days}日 ")
        if (hours > 0 || days > 0) append("${hours}時間 ")
        append("${minutes}分")
    }
}