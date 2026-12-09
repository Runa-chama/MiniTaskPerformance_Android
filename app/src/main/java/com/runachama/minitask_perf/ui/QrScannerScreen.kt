package com.runachama.minitask_perf.ui

import android.Manifest
import java.util.concurrent.atomic.AtomicBoolean
import android.content.pm.PackageManager
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

data class QrScanResult(
    val host: String,
    val port: Int,
    val token: String,
)

fun parseMinitaskUri(uri: String): QrScanResult? {
    val trimmed = uri.trim()
    if (trimmed.startsWith("minitask://", ignoreCase = true)) {
        val body = trimmed.removePrefix("minitask://").removePrefix("MINITASK://")
        val parts = body.split("?", limit = 2)
        val hostPort = parts[0]
        val query = if (parts.size > 1) parts[1] else ""
        val hp = hostPort.split(":", limit = 2)
        val host = hp[0]
        val portStr = if (hp.size > 1) hp[1] else "47777"
        val token = query.split("&")
            .firstOrNull { it.startsWith("token=", ignoreCase = true) }
            ?.substringAfter("=")
            ?: ""
        val port = portStr.toIntOrNull() ?: 47777
        if (host.isBlank()) return null
        return QrScanResult(host, port, token)
    }
    val parts = trimmed.split(":", limit = 2)
    if (parts.size == 2 && parts[0].isNotBlank()) {
        val port = parts[1].toIntOrNull() ?: 47777
        return QrScanResult(parts[0], port, "")
    }
    return null
}

@Composable
fun QrScannerScreen(
    onResult: (QrScanResult) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
        )
    }
    val emitted = remember { AtomicBoolean(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasPermission) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("カメラ権限が必要です")
                    Button(onClick = {
                        val activity = context as? androidx.activity.ComponentActivity
                        if (activity != null) {
                            ActivityCompat.requestPermissions(
                                activity,
                                arrayOf(Manifest.permission.CAMERA),
                                1001,
                            )
                        }
                    }) {
                        Text("権限を付与")
                    }
                }
            }
            LaunchedEffect(Unit) {
                // 権付与後に再チェック
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val options = BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                            .build()
                        val scanner = BarcodeScanning.getClient(options)

                        val analysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(1280, 720))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { ia ->
                                ia.setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                    processImageProxy(imageProxy, scanner, emitted, onResult)
                                }
                            }

                        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                analysis,
                            )
                        } catch (_: Exception) {
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
            )
            Button(
                onClick = onClose,
                modifier = Modifier.padding(16.dp),
            ) {
                Text("閉じる")
            }
        }
    }
}

private fun processImageProxy(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    emitted: AtomicBoolean,
    onResult: (QrScanResult) -> Unit,
) {
    if (emitted.get()) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage != null) {
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                if (!emitted.get()) {
                    for (barcode in barcodes) {
                        val raw = barcode.rawValue ?: continue
                        val parsed = parseMinitaskUri(raw)
                        if (parsed != null && emitted.compareAndSet(false, true)) {
                            onResult(parsed)
                            break
                        }
                    }
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
                if (emitted.get()) scanner.close()
            }
    } else {
        imageProxy.close()
    }
}