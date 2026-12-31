package com.hfutplus.companion.data.yun

/**
 * 把底层网络异常转成可读提示。不要在这里断言“需要校园网/学校 VPN”：
 * 服务器地址由官方学校列表给出，能否直连只取决于当前网络和服务器本身。
 */
fun friendlyYunError(raw: String): String {
    val message = raw.trim().ifBlank { "未知错误" }
    val networkMarkers = listOf(
        "Failed to connect",
        "timeout",
        "timed out",
        "ConnectException",
        "No route to host",
        "EHOSTUNREACH",
        "UnknownHostException",
        "Unable to resolve host",
        "Network is unreachable",
        "SSLHandshakeException",
        "SSLException",
    )
    return if (networkMarkers.any { message.contains(it, ignoreCase = true) }) {
        "连接服务器失败：${message.take(180)}。请检查手机网络/代理，或在“学校与连通性”里运行诊断。"
    } else {
        message.take(300)
    }
}
