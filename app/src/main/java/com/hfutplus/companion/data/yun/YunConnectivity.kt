package com.hfutplus.companion.data.yun

import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL

data class YunConnectivityStep(
    val title: String,
    val ok: Boolean,
    val detail: String,
)

data class YunConnectivityResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
    val steps: List<YunConnectivityStep> = emptyList(),
)

/**
 * 学校服务器的网络诊断：DNS → TCP → HTTP 网关。
 *
 * 只做只读探测，不发送账号、Token 或跑步数据。这里不对“是否必须校园网”下结论：
 * 不同学校、不同学期服务器地址可能变化（例如合工大从旧的 8080 换到官方学校列表
 * 当前给出的 8088 + /m-api），所以结果只陈述每一层的实测情况和具体错误。
 */
object YunConnectivity {
    fun probe(settings: YunSettings, timeoutMs: Int = 5000): YunConnectivityResult {
        val steps = mutableListOf<YunConnectivityStep>()
        val uri = runCatching { URI(settings.host.trim()) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        val host = uri?.host
        if (uri == null || (scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            val detail = "服务器地址格式错误：${settings.host.ifBlank { "（空）" }}"
            steps += YunConnectivityStep("服务器地址", false, detail)
            return YunConnectivityResult(ok = false, message = detail, steps = steps)
        }
        val port = if (uri.port > 0) uri.port else if (scheme == "https") 443 else 80

        val dnsBegin = System.currentTimeMillis()
        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrElse {
            val detail = "解析 $host 失败：${it.message ?: it.javaClass.simpleName}"
            steps += YunConnectivityStep("DNS 解析", false, detail)
            return YunConnectivityResult(ok = false, message = detail, steps = steps)
        }
        if (addresses.isEmpty()) {
            val detail = "解析 $host 失败：没有返回地址"
            steps += YunConnectivityStep("DNS 解析", false, detail)
            return YunConnectivityResult(ok = false, message = detail, steps = steps)
        }
        steps += YunConnectivityStep(
            title = "DNS 解析",
            ok = true,
            detail = "解析到 ${addresses.size} 个地址 · ${System.currentTimeMillis() - dnsBegin}ms",
        )

        var latency = 0L
        var lastError: Throwable? = null
        var tcpOk = false
        for (address in addresses) {
            val begin = System.currentTimeMillis()
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(address, port), timeoutMs)
                }
            }.onSuccess {
                latency = System.currentTimeMillis() - begin
                steps += YunConnectivityStep(
                    title = "TCP 连接",
                    ok = true,
                    detail = "$host:$port 可达 · ${latency}ms · ${address.hostAddress}",
                )
                tcpOk = true
            }.onFailure { lastError = it }
            if (tcpOk) break
        }
        if (!tcpOk) {
            val detail = "连接 $host:$port 失败：${lastError?.message ?: lastError?.javaClass?.simpleName ?: "未知错误"}"
            steps += YunConnectivityStep("TCP 连接", false, detail)
            return YunConnectivityResult(ok = false, message = detail, latencyMs = latency, steps = steps)
        }

        val httpResult = runCatching {
            val probeUrl = probeUrl(uri, scheme, host, port)
            val begin = System.currentTimeMillis()
            val connection = (URL(probeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
                // 网关会在缺少版本头时误报“版本过低”；这里只做连通性探测，带上与真实请求一致的标识。
                setRequestProperty("isApp", "app")
                setRequestProperty("platform", "android")
                setRequestProperty("version", settings.appEdition)
                setRequestProperty("User-Agent", "okhttp/4.9.1")
            }
            val code = connection.responseCode
            runCatching { connection.inputStream.close() }
                .recoverCatching { connection.errorStream?.close() }
            connection.disconnect()
            Triple(code, System.currentTimeMillis() - begin, probeUrl)
        }
        httpResult.onSuccess { (code, cost, probeUrl) ->
            val ok = code in 200..499
            steps += YunConnectivityStep(
                title = "HTTP 网关",
                ok = ok,
                detail = "HTTP $code · ${cost}ms · $probeUrl",
            )
        }.onFailure {
            steps += YunConnectivityStep(
                title = "HTTP 网关",
                ok = false,
                detail = "HTTP 请求失败：${it.message ?: it.javaClass.simpleName}",
            )
        }
        val httpOk = steps.lastOrNull()?.ok == true
        val message = if (httpOk) {
            "DNS、TCP、HTTP 网关检查通过（TCP ${latency}ms）"
        } else {
            steps.last().detail
        }
        return YunConnectivityResult(
            ok = httpOk,
            message = message,
            latencyMs = latency,
            steps = steps,
        )
    }

    private fun probeUrl(uri: URI, scheme: String, host: String, port: Int): String {
        val rawPath = uri.rawPath.orEmpty()
        val basePath = when {
            rawPath.isBlank() -> "/"
            else -> rawPath.trimEnd('/') + "/"
        }
        val safeHost = if (host.contains(':')) "[$host]" else host
        return "$scheme://$safeHost:$port$basePath"
    }
}
