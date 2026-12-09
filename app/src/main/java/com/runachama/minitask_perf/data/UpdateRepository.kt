package com.runachama.minitask_perf.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ReleaseInfo(
    val version: String,
    val downloadUrl: String,
)

class UpdateRepository {
    private val client = OkHttpClient()
    private val apiUrl =
        "https://api.github.com/repos/Runa-chama/MiniTaskPerformance_Android/releases/latest"

    fun checkLatest(): ReleaseInfo? {
        val request = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", "MiniTaskPerf")
            .header("Accept", "application/vnd.github+json")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val tag = json.optString("tag_name")
                val assets = json.optJSONArray("assets") ?: return null
                var apkUrl: String? = null
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
                if (tag.isBlank() || apkUrl.isNullOrBlank()) return null
                ReleaseInfo(tag.trim().trimStart('v', 'V'), apkUrl!!)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun download(url: String, dest: File, onProgress: (Int) -> Unit): Boolean {
        val request = Request.Builder().url(url).build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                val total = body.contentLength()
                FileOutputStream(dest).use { out ->
                    val input = body.byteStream()
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress(((downloaded * 100) / total).toInt())
                        }
                    }
                }
                true
            }
        } catch (e: Exception) {
            false
        }
    }
}

fun isVersionNewer(remote: String, current: String): Boolean {
    val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
    val c = current.split(".").map { it.toIntOrNull() ?: 0 }
    val n = maxOf(r.size, c.size)
    for (i in 0 until n) {
        val rv = r.getOrElse(i) { 0 }
        val cv = c.getOrElse(i) { 0 }
        if (rv != cv) return rv > cv
    }
    return false
}