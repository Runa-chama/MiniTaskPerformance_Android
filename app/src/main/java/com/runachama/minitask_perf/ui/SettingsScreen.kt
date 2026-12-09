package com.runachama.minitask_perf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.runachama.minitask_perf.BuildConfig
import android.content.Context
import android.content.Intent
import java.io.File

@Composable
fun SettingsScreen(viewModel: PerfViewModel) {
    val settings by viewModel.settings.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("設定", fontWeight = FontWeight.Bold, fontSize = 20.sp)

        // テーマ
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("テーマ", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionButton("ライト", settings.themeMode == "light") {
                        viewModel.saveThemeMode("light")
                    }
                    SelectionButton("ダーク", settings.themeMode == "dark") {
                        viewModel.saveThemeMode("dark")
                    }
                    SelectionButton("システム", settings.themeMode == "system") {
                        viewModel.saveThemeMode("system")
                    }
                }
            }
        }

        // 更新間隔
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("更新間隔", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "${settings.intervalMs} ms",
                    fontSize = 13.sp,
                    color = Color.Gray,
                )
                Slider(
                    value = settings.intervalMs.toFloat(),
                    onValueChange = { viewModel.saveInterval(it.toInt()) },
                    valueRange = 200f..10000f,
                    steps = 48,
                )
                Text(
                    "小さいほど滑らかですが、通信量が増えます。相手の更新間隔より細かくしても速度は変わりません。",
                    fontSize = 11.sp,
                    color = Color.Gray,
                )
            }
        }

        // グラフ補間
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("グラフ補間", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "なめらかなグラフ表示（曲線で補間します）",
                        fontSize = 12.sp,
                        color = Color.Gray,
                    )
                }
                Switch(
                    checked = settings.graphSmoothing,
                    onCheckedChange = { viewModel.saveGraphSmoothing(it) },
                )
            }
        }

        // 温度単位
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("温度単位", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionButton("°C", settings.tempUnit == "c") {
                        viewModel.saveTempUnit("c")
                    }
                    SelectionButton("°F", settings.tempUnit == "f") {
                        viewModel.saveTempUnit("f")
                    }
                }
            }
        }

        // アップデート
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("アップデート", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            updateState.checking -> "確認中..."
                            updateState.available -> "新しいバージョン ${updateState.latestVersion}"
                            updateState.error != null -> updateState.error!!
                            else -> "最新バージョンです"
                        },
                        fontSize = 13.sp,
                        color = Color.Gray,
                    )
                    Button(onClick = { viewModel.checkForUpdates(manual = true) }) {
                        Text("更新を確認")
                    }
                }
            }
        }

        // クラッシュログ
        CrashLogCard()

        // 情報
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("MiniTask Perf", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("バージョン ${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "MiniTask のリモート パフォーマンス表示用 Android アプリ。同一 LAN / VPN 内の PC に接続して CPU / メモリ / ディスク / ネットワーク / GPU / NPU の情報を表示します。",
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun SelectionButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick) {
            Text(label)
        }
    }
}

@Composable
private fun CrashLogCard() {
    val context = LocalContext.current
    var latest by remember { mutableStateOf(findLatestCrashLog(context)) }
    val file = latest ?: return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("クラッシュログ", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                "前回の異常終了を記録しています。共有ボタンから送れます。",
                fontSize = 12.sp,
                color = Color.Gray,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { shareCrashLog(context, file) }) {
                    Text("共有")
                }
                TextButton(onClick = {
                    clearCrashLogs(context)
                    latest = null
                }) {
                    Text("削除")
                }
            }
        }
    }
}

private fun findLatestCrashLog(context: Context): File? {
    val dir = File(context.filesDir, "crash")
    return dir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
        ?.maxByOrNull { it.lastModified() }
}

private fun shareCrashLog(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "クラッシュログを共有"))
    } catch (_: Exception) {
        // 共有先のアプリがない場合は何もしない
    }
}

private fun clearCrashLogs(context: Context) {
    File(context.filesDir, "crash").listFiles()?.forEach { it.delete() }
}