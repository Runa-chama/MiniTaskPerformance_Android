package com.runachama.minitask_perf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.runachama.minitask_perf.ui.MiniTaskPerfApp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashLogger()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MiniTaskPerfApp()
                }
            }
        }
    }

    // 予期しない例外の内容をファイルに残す。設定画面から共有できるようにする。
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val dir = File(filesDir, "crash").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val file = File(dir, "crash-$stamp.txt")
                file.writeText(
                    buildString {
                        append("時刻: ").append(Date()).append('\n')
                        append("端末: ").append(android.os.Build.MANUFACTURER).append(' ')
                        append(android.os.Build.MODEL).append(" / Android ")
                        append(android.os.Build.VERSION.RELEASE).append('\n')
                        append("アプリ: ").append(BuildConfig.VERSION_NAME).append('\n')
                        append("スレッド: ").append(thread.name).append("\n\n")
                        append(android.util.Log.getStackTraceString(throwable))
                    }
                )
                // 古いログは 10 件まで残す
                dir.listFiles()
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(10)
                    ?.forEach { it.delete() }
            } catch (_: Throwable) {
                // 記録に失敗しても元の例外処理は続ける
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
