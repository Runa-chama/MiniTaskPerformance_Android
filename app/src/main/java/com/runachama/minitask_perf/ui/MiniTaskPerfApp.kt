package com.runachama.minitask_perf.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    data object Performance : Screen("performance", "パフォーマンス", Icons.Filled.Speed)
    data object Targets : Screen("targets", "接続先", Icons.Filled.Storage)
    data object Settings : Screen("settings", "設定", Icons.Filled.Settings)
}

@Composable
fun MiniTaskPerfApp(viewModel: PerfViewModel = viewModel()) {
    val navController = rememberNavController()
    val screens = listOf(Screen.Performance, Screen.Targets, Screen.Settings)
    val updateState by viewModel.updateState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current

    val darkTheme = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme(),
    ) {

    // インストール準備完了時に自動でインストール画面を起動
    LaunchedEffect(updateState.downloadedFile) {
        updateState.downloadedFile?.let { file ->
            installApk(context, file)
            viewModel.dismissUpdate()
        }
    }

    Scaffold(
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            NavigationBar {
                screens.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Performance.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Screen.Performance.route) {
                PerformanceScreen(viewModel)
            }
            composable(Screen.Targets.route) {
                TargetsScreen(viewModel)
            }
            composable(Screen.Settings.route) {
                SettingsScreen(viewModel)
            }
        }
    }

    UpdateDialog(viewModel, updateState)
    }
}

@Composable
private fun UpdateDialog(viewModel: PerfViewModel, state: UpdateState) {
    val context = LocalContext.current
    val show = state.available || state.downloading || state.downloadedFile != null ||
        (state.manual && (state.error != null || (!state.available && !state.checking && !state.downloading)))
    if (!show) return

    AlertDialog(
        onDismissRequest = { if (!state.downloading) viewModel.dismissUpdate() },
        title = { Text("アップデート") },
        text = {
            when {
                state.downloading -> Text("ダウンロード中... ${state.progress}%")
                state.downloadedFile != null -> Text("ダウンロード完了。インストールを開始します。")
                state.available -> Text("新しいバージョン ${state.latestVersion} が利用可能です。")
                state.error != null -> Text(state.error!!)
                else -> Text("最新バージョンです。")
            }
        },
        confirmButton = {
            if (state.available && !state.downloading) {
                Button(onClick = { viewModel.downloadUpdate(context) }) {
                    Text("ダウンロード")
                }
            }
        },
        dismissButton = {
            if (!state.downloading) {
                TextButton(onClick = { viewModel.dismissUpdate() }) {
                    Text("閉じる")
                }
            }
        },
    )
}

private fun installApk(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
    }
    context.startActivity(intent)
}