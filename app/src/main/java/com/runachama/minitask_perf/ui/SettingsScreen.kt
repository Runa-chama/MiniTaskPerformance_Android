package com.runachama.minitask_perf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runachama.minitask_perf.BuildConfig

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
                        "なめらかなグラフ表示 (MPAndroidChart の線形補間)",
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
                    TempUnitButton("°C", settings.tempUnit == "c") {
                        viewModel.saveTempUnit("c")
                    }
                    TempUnitButton("°F", settings.tempUnit == "f") {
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
private fun TempUnitButton(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilledTonalButton(
        onClick = onClick,
    ) {
        Text(label)
    }
}