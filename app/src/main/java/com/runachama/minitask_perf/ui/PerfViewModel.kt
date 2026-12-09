package com.runachama.minitask_perf.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.runachama.minitask_perf.BuildConfig
import com.runachama.minitask_perf.data.UpdateRepository
import java.io.File
import androidx.lifecycle.viewModelScope
import com.runachama.minitask_perf.data.AppSettings
import com.runachama.minitask_perf.data.LocalPerfSource
import com.runachama.minitask_perf.data.PerfResult
import com.runachama.minitask_perf.data.PingResult
import com.runachama.minitask_perf.data.RemoteClient
import com.runachama.minitask_perf.data.RemoteTarget
import com.runachama.minitask_perf.data.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val LOCAL_TARGET_NAME = "__local__"

data class ConnectionStatus(
    val phase: Phase = Phase.Disconnected,
    val host: String = "",
    val appVersion: String = "",
    val rttMs: Long = 0,
    val serverAgeMs: Long = 0,
    val lastUpdated: Long = 0,
    val error: String? = null,
) {
    enum class Phase { Disconnected, Connecting, Connected, Error }
}

data class UpdateState(
    val checking: Boolean = false,
    val available: Boolean = false,
    val latestVersion: String = "",
    val downloadUrl: String = "",
    val downloading: Boolean = false,
    val progress: Int = 0,
    val downloadedFile: File? = null,
    val error: String? = null,
    val manual: Boolean = false,
)

class PerfViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsRepo = SettingsRepository(app)
    private val remoteClient = RemoteClient()
    private val localSource = LocalPerfSource(app.applicationContext)
    private val updateRepo = UpdateRepository()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _status = MutableStateFlow(ConnectionStatus())
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _envelope = MutableStateFlow<com.runachama.minitask_perf.data.PerfEnvelope?>(null)
    val envelope: StateFlow<com.runachama.minitask_perf.data.PerfEnvelope?> = _envelope.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _cpuHistory = MutableStateFlow<List<Float>>(emptyList())
    val cpuHistory: StateFlow<List<Float>> = _cpuHistory.asStateFlow()

    private val _memHistory = MutableStateFlow<List<Float>>(emptyList())
    val memHistory: StateFlow<List<Float>> = _memHistory.asStateFlow()

    private val _gpuHistory = MutableStateFlow<List<Float>>(emptyList())
    val gpuHistory: StateFlow<List<Float>> = _gpuHistory.asStateFlow()

    private val _netRecvHistory = MutableStateFlow<List<Float>>(emptyList())
    val netRecvHistory: StateFlow<List<Float>> = _netRecvHistory.asStateFlow()

    private val _netSentHistory = MutableStateFlow<List<Float>>(emptyList())
    val netSentHistory: StateFlow<List<Float>> = _netSentHistory.asStateFlow()

    private val _npuHistory = MutableStateFlow<List<Float>>(emptyList())
    val npuHistory: StateFlow<List<Float>> = _npuHistory.asStateFlow()

    private val _diskReadHistory = MutableStateFlow<List<Float>>(emptyList())
    val diskReadHistory: StateFlow<List<Float>> = _diskReadHistory.asStateFlow()

    private val _diskWriteHistory = MutableStateFlow<List<Float>>(emptyList())
    val diskWriteHistory: StateFlow<List<Float>> = _diskWriteHistory.asStateFlow()

    private val _coreHistory = MutableStateFlow<List<List<Float>>>(emptyList())
    val coreHistory: StateFlow<List<List<Float>>> = _coreHistory.asStateFlow()

    private var pollingJob: Job? = null
    private var historyTargetName: String? = null
    private var lastSeq: Long = 0
    private var pollIntervalMs: Long = 1000
    private val historyLimit = HISTORY_LIMIT

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _settings.value = settings
                restartPolling()
            }
        }
        viewModelScope.launch {
            checkForUpdates(manual = false)
        }
    }

    private fun restartPolling() {
        pollingJob?.cancel()
        val selectedName = _settings.value.selectedTargetName
        val target = _settings.value.targets.find { it.name == selectedName }
        // 接続先が選ばれていないときは、既定でこの端末の計測を表示する
        val isLocal = selectedName.isBlank() || selectedName == LOCAL_TARGET_NAME
        val sourceKey = when {
            isLocal -> LOCAL_TARGET_NAME
            target != null -> target.name
            else -> null
        }
        // 接続先が変わったら履歴を消す
        if (sourceKey != historyTargetName) {
            historyTargetName = sourceKey
            clearHistories()
        }
        if (isLocal) {
            lastSeq = 0
            _status.value = ConnectionStatus(ConnectionStatus.Phase.Connecting, host = localSource.deviceName)
            pollingJob = viewModelScope.launch {
                localPollLoop()
            }
            return
        }
        if (target == null) {
            _status.value = ConnectionStatus(ConnectionStatus.Phase.Disconnected)
            _envelope.value = null
            return
        }
        lastSeq = 0
        _status.value = ConnectionStatus(ConnectionStatus.Phase.Connecting, host = target.host)
        pollingJob = viewModelScope.launch {
            pollLoop(target)
        }
    }

    private suspend fun localPollLoop() {
        while (true) {
            val envelope = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                localSource.sample()
            }
            lastSeq = envelope.seq
            _envelope.value = envelope
            pollIntervalMs = _settings.value.intervalMs.toLong().coerceIn(200, 10000)
            _status.value = ConnectionStatus(
                phase = ConnectionStatus.Phase.Connected,
                host = envelope.host,
                appVersion = envelope.appVersion,
                rttMs = 0,
                serverAgeMs = 0,
                lastUpdated = System.currentTimeMillis(),
            )
            updateHistory(envelope)
            delay(pollIntervalMs)
        }
    }

    private suspend fun pollLoop(target: RemoteTarget) {
        var consecutiveErrors = 0
        while (true) {
            val result = remoteClient.fetchPerf(target, lastSeq)
            when (result) {
                is PerfResult.Updated -> {
                    consecutiveErrors = 0
                    lastSeq = result.envelope.seq
                    _envelope.value = result.envelope
                    pollIntervalMs = result.envelope.intervalMs.toLong().coerceIn(200, 10000)
                    _status.value = ConnectionStatus(
                        phase = ConnectionStatus.Phase.Connected,
                        host = result.envelope.host.ifEmpty { target.host },
                        appVersion = result.envelope.appVersion,
                        rttMs = result.rttMs,
                        serverAgeMs = result.envelope.ageMs,
                        lastUpdated = System.currentTimeMillis(),
                    )
                    updateHistory(result.envelope)
                }
                is PerfResult.NotModified -> {
                    consecutiveErrors = 0
                    _status.value = _status.value.copy(
                        phase = ConnectionStatus.Phase.Connected,
                        rttMs = result.rttMs,
                        lastUpdated = System.currentTimeMillis(),
                    )
                }
                is PerfResult.Error -> {
                    consecutiveErrors++
                    val backoff = when {
                        consecutiveErrors <= 1 -> 1000L
                        consecutiveErrors == 2 -> 2000L
                        else -> 5000L
                    }
                    _status.value = ConnectionStatus(
                        phase = ConnectionStatus.Phase.Error,
                        host = target.host,
                        error = result.message,
                    )
                    delay(backoff)
                    continue
                }
            }
            delay(pollIntervalMs)
        }
    }

    private fun updateHistory(envelope: com.runachama.minitask_perf.data.PerfEnvelope) {
        val load = envelope.load
        val memPct = if (load.memTotal > 0) {
            load.memUsed.toFloat() / load.memTotal.toFloat() * 100f
        } else 0f

        _cpuHistory.value = (_cpuHistory.value + load.cpu).takeLast(historyLimit)
        _memHistory.value = (_memHistory.value + memPct).takeLast(historyLimit)
        _gpuHistory.value = (_gpuHistory.value + load.gpu).takeLast(historyLimit)

        val totalRecv = load.adapters.sumOf { it.recvBps }
        val totalSent = load.adapters.sumOf { it.sentBps }
        _netRecvHistory.value = (_netRecvHistory.value + totalRecv.toFloat()).takeLast(historyLimit)
        _netSentHistory.value = (_netSentHistory.value + totalSent.toFloat()).takeLast(historyLimit)

        _npuHistory.value = (_npuHistory.value + load.npu).takeLast(historyLimit)

        val totalDiskRead = load.disks.sumOf { it.readBps }
        val totalDiskWrite = load.disks.sumOf { it.writeBps }
        _diskReadHistory.value = (_diskReadHistory.value + totalDiskRead.toFloat()).takeLast(historyLimit)
        _diskWriteHistory.value = (_diskWriteHistory.value + totalDiskWrite.toFloat()).takeLast(historyLimit)

        if (load.coreUsage.isNotEmpty()) {
            _coreHistory.value = (_coreHistory.value + listOf(load.coreUsage)).takeLast(historyLimit)
        }
    }

    private fun clearHistories() {
        _cpuHistory.value = emptyList()
        _memHistory.value = emptyList()
        _gpuHistory.value = emptyList()
        _netRecvHistory.value = emptyList()
        _netSentHistory.value = emptyList()
        _npuHistory.value = emptyList()
        _diskReadHistory.value = emptyList()
        _diskWriteHistory.value = emptyList()
        _coreHistory.value = emptyList()
    }

    suspend fun testConnection(target: RemoteTarget): PingResult {
        return remoteClient.ping(target)
    }

    fun saveTargets(targets: List<RemoteTarget>) {
        viewModelScope.launch {
            settingsRepo.saveTargets(targets)
        }
    }

    fun selectTarget(name: String) {
        viewModelScope.launch {
            settingsRepo.saveSelectedTarget(name)
        }
    }

    fun selectLocal() {
        viewModelScope.launch {
            settingsRepo.saveSelectedTarget(LOCAL_TARGET_NAME)
        }
    }

    fun saveInterval(intervalMs: Int) {
        viewModelScope.launch {
            settingsRepo.saveInterval(intervalMs)
        }
    }

    fun saveGraphSmoothing(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.saveGraphSmoothing(enabled)
        }
    }

    fun saveTempUnit(unit: String) {
        viewModelScope.launch {
            settingsRepo.saveTempUnit(unit)
        }
    }

    fun saveThemeMode(mode: String) {
        viewModelScope.launch {
            settingsRepo.saveThemeMode(mode)
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                checking = true, error = null, manual = manual, available = false,
            )
            val info = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                updateRepo.checkLatest()
            }
            val current = BuildConfig.VERSION_NAME
            if (info == null) {
                _updateState.value = _updateState.value.copy(
                    checking = false,
                    error = if (manual) "更新情報を取得できませんでした" else null,
                )
                return@launch
            }
            val isNewer = com.runachama.minitask_perf.data.isVersionNewer(info.version, current)
            _updateState.value = _updateState.value.copy(
                checking = false,
                available = isNewer,
                latestVersion = info.version,
                downloadUrl = info.downloadUrl,
                error = if (manual && !isNewer) "最新バージョンです" else null,
            )
        }
    }

    fun downloadUpdate(context: Context) {
        val url = _updateState.value.downloadUrl
        if (url.isBlank()) return
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(downloading = true, progress = 0, error = null)
            val dest = File(context.cacheDir, "minitask_perf_update.apk")
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                updateRepo.download(url, dest) { p ->
                    _updateState.value = _updateState.value.copy(progress = p)
                }
            }
            if (ok) {
                _updateState.value = _updateState.value.copy(
                    downloading = false, downloadedFile = dest, progress = 100,
                )
            } else {
                _updateState.value = _updateState.value.copy(
                    downloading = false, error = "ダウンロードに失敗しました",
                )
            }
        }
    }

    fun dismissUpdate() {
        _updateState.value = UpdateState()
    }
}