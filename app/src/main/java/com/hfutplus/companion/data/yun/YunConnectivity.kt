package com.hfutplus.companion.data.yun

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI

data class YunConnectivityResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
)

object YunConnectivity {
    fun probe(settings: YunSettings, timeoutMs: Int = 5000): YunConnectivityResult {
        val uri = runCatching { URI(settings.host.trim()) }.getOrNull()
            ?: return YunConnectivityResult(false, "服务器地址格式错误")
        val host = uri.host ?: return YunConnectivityResult(false, "服务器地址缺少 host")
        val port = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
        val begin = System.currentTimeMillis()
        return runCatching {
            val addresses = InetAddress.getAllByName(host)
            if (addresses.isEmpty()) error("DNS 无结果")
            Socket().use { socket ->
                socket.connect(InetSocketAddress(addresses.first(), port), timeoutMs)
            }
            val cost = System.currentTimeMillis() - begin
            YunConnectivityResult(
                ok = true,
                message = "TCP $host:$port 可达（${cost}ms，DNS ${addresses.size} 条）",
                latencyMs = cost,
            )
        }.getOrElse {
            val hint = if (host == "210.45.246.53") {
                "；合工大服务器需要校园网或学校 VPN"
            } else {
                ""
            }
            YunConnectivityResult(
                ok = false,
                message = "连接 $host:$port 失败：${it.message ?: it.javaClass.simpleName}$hint",
            )
        }
    }
}
