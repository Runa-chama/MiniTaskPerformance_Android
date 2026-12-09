package com.runachama.minitask_perf.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.runachama.minitask_perf.data.PingResult
import com.runachama.minitask_perf.data.RemoteTarget
import kotlinx.coroutines.launch

@Composable
fun TargetsScreen(viewModel: PerfViewModel) {
    val settings by viewModel.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showEditor by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<RemoteTarget?>(null) }
    var testResult by remember { mutableStateOf<Pair<String, PingResult>?>(null) }
    var testing by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showQrScanner = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("接続先", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Row {
                Button(onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        showQrScanner = true
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("QR")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = {
                    editingTarget = null
                    showEditor = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("追加")
                }
            }
        }

        if (settings.targets.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("接続先がまだありません", fontWeight = FontWeight.Bold)
                    Text("「追加」を押して PC の情報を登録してください。", fontSize = 13.sp)
                }
            }
        }

        settings.targets.forEach { target ->
            val isSelected = target.name == settings.selectedTargetName
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(target.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("${target.host}:${target.port}", fontSize = 12.sp, color = Color.Gray)
                        }
                        Row {
                            if (isSelected) {
                                FilledIconButton(onClick = {
                                    viewModel.selectTarget(target.name)
                                }) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "選択中",
                                    )
                                }
                            } else {
                                IconButton(onClick = {
                                    viewModel.selectTarget(target.name)
                                }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "選択",
                                        tint = Color.Gray,
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingTarget = target
                                showEditor = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "編集")
                            }
                            IconButton(onClick = {
                                val updated = settings.targets.filter { it.name != target.name }
                                viewModel.saveTargets(updated)
                                if (settings.selectedTargetName == target.name) {
                                    viewModel.selectTarget(updated.firstOrNull()?.name ?: "")
                                }
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "削除")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    FilledTonalButton(onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            val result = viewModel.testConnection(target)
                            testResult = target.name to result
                            testing = false
                        }
                    }, enabled = !testing) {
                        Text(if (testing) "テスト中..." else "接続テスト")
                    }
                    testResult?.let { (name, result) ->
                        if (name == target.name) {
                            Spacer(modifier = Modifier.height(4.dp))
                            when (result) {
                                is PingResult.Ok -> {
                                    Text(
                                        "接続成功: ${result.info.host} (v${result.info.appVersion}, ${result.rttMs} ms)",
                                        fontSize = 12.sp,
                                        color = Color(0xFF4CAF50),
                                    )
                                }
                                is PingResult.Error -> {
                                    Text(
                                        "接続失敗: ${result.message}",
                                        fontSize = 12.sp,
                                        color = Color(0xFFF44336),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        TargetEditorDialog(
            target = editingTarget,
            onDismiss = { showEditor = false },
            onSave = { target ->
                val updated = if (editingTarget != null) {
                    settings.targets.map { if (it.name == editingTarget!!.name) target else it }
                } else {
                    settings.targets + target
                }
                viewModel.saveTargets(updated)
                if (settings.selectedTargetName.isEmpty() || settings.selectedTargetName == LOCAL_TARGET_NAME) {
                    viewModel.selectTarget(target.name)
                }
                showEditor = false
            },
        )
    }

    if (showQrScanner) {
        QrScannerScreen(
            onResult = { result ->
                val name = result.host.ifBlank { "PC" }
                val target = RemoteTarget(
                    name = name,
                    host = result.host,
                    port = result.port,
                    token = result.token,
                )
                val updated = settings.targets + target
                viewModel.saveTargets(updated)
                if (settings.selectedTargetName.isEmpty() || settings.selectedTargetName == LOCAL_TARGET_NAME) {
                    viewModel.selectTarget(target.name)
                }
                showQrScanner = false
            },
            onClose = { showQrScanner = false },
        )
    }
}

@Composable
private fun TargetEditorDialog(
    target: RemoteTarget?,
    onDismiss: () -> Unit,
    onSave: (RemoteTarget) -> Unit,
) {
    var name by remember { mutableStateOf(target?.name ?: "") }
    var host by remember { mutableStateOf(target?.host ?: "") }
    var port by remember { mutableStateOf(target?.port?.toString() ?: "47777") }
    var token by remember { mutableStateOf(target?.token ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target != null) "接続先を編集" else "接続先を追加") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名前") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("ホスト (IP または ホスト名)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it },
                    label = { Text("ポート") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("トークン") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val portNum = port.toIntOrNull() ?: 47777
                    onSave(
                        RemoteTarget(
                            name = name.ifBlank { host },
                            host = host,
                            port = portNum,
                            token = token,
                        )
                    )
                },
                enabled = host.isNotBlank(),
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        },
    )
}