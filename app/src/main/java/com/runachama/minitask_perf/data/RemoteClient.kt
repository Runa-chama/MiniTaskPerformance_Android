package com.runachama.minitask_perf.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

data class RemoteTarget(
    val name: String,
    val host: String,
    val port: Int,
    val token: String,
) {
    val baseUrl: String get() = "http://$host:$port"
}

sealed class PerfResult {
    data class Updated(val envelope: PerfEnvelope, val rttMs: Long) : PerfResult()
    data class NotModified(val rttMs: Long) : PerfResult()
    data class Error(val message: String) : PerfResult()
}

sealed class PingResult {
    data class Ok(val info: RemoteInfo, val rttMs: Long) : PingResult()
    data class Error(val message: String) : PingResult()
}

class RemoteClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun ping(target: RemoteTarget): PingResult = withContext(Dispatchers.IO) {
        try {
            val started = System.currentTimeMillis()
            val request = Request.Builder()
                .url("${target.baseUrl}/api/v1/ping")
                .header("Authorization", "Bearer ${target.token}")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                val rtt = System.currentTimeMillis() - started
                when (response.code) {
                    200 -> {
                        val body = response.body?.string() ?: ""
                        val info = perfJson.decodeFromString<RemoteInfo>(body)
                        PingResult.Ok(info, rtt)
                    }
                    401 -> PingResult.Error("トークンが違います")
                    404 -> PingResult.Error("相手がリモート閲覧に対応していません")
                    else -> PingResult.Error("HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            PingResult.Error(e.message ?: "接続に失敗しました")
        }
    }

    suspend fun fetchPerf(target: RemoteTarget, lastSeq: Long): PerfResult = withContext(Dispatchers.IO) {
        try {
            val started = System.currentTimeMillis()
            val builder = Request.Builder()
                .url("${target.baseUrl}/api/v1/perf")
                .header("Authorization", "Bearer ${target.token}")
                .header("Accept", "application/json")
                .header("Accept-Encoding", "deflate")
            if (lastSeq > 0) {
                builder.header("If-None-Match", "\"$lastSeq\"")
            }
            val request = builder.build()
            client.newCall(request).execute().use { response ->
                val rtt = System.currentTimeMillis() - started
                when (response.code) {
                    200 -> {
                        val raw = response.body?.bytes() ?: ByteArray(0)
                        val body = decodeBody(raw, response.header("Content-Encoding"))
                        val envelope = perfJson.decodeFromString<PerfEnvelope>(String(body, Charsets.UTF_8))
                        PerfResult.Updated(envelope, rtt)
                    }
                    304 -> PerfResult.NotModified(rtt)
                    401 -> PerfResult.Error("トークンが違います")
                    404 -> PerfResult.Error("相手がリモート閲覧に対応していません")
                    503 -> PerfResult.Error("相手側のデータがまだ準備できていません")
                    else -> PerfResult.Error("HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            PerfResult.Error(e.message ?: "接続に失敗しました")
        }
    }

    private fun decodeBody(raw: ByteArray, contentEncoding: String?): ByteArray {
        if (contentEncoding.equals("deflate", ignoreCase = true)) {
            return inflate(raw)
        }
        return raw
    }

    private fun inflate(data: ByteArray): ByteArray {
        // Content-Encoding: deflate は zlib ラップ (MiniTask は miniz_oxide の zlib 出力)
        return try {
            val inflater = InflaterInputStream(ByteArrayInputStream(data), Inflater())
            inflater.useStream { it.readBytes() }
        } catch (e: Exception) {
            // zlib ヘッダなしの生 deflate として再試行
            try {
                val inflater = InflaterInputStream(ByteArrayInputStream(data), Inflater(true))
                inflater.useStream { it.readBytes() }
            } catch (e2: Exception) {
                data
            }
        }
    }

    private inline fun <T> java.io.InputStream.useStream(block: (java.io.InputStream) -> T): T {
        try {
            return block(this)
        } finally {
            close()
        }
    }
}