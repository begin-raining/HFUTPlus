package com.hfutplus.companion.data.yun

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.ServerSocket
import java.util.zip.GZIPOutputStream
import kotlin.concurrent.thread

class YunApiGzipTest {
    @Test
    fun parsedGzipResponseIsTransparentlyDecompressed() {
        val json = """{"code":200,"msg":"ok","data":{"qualifiedCount":1}}"""
        val compressed = ByteArrayOutputStream().also { buffer ->
            GZIPOutputStream(buffer).use { gzip ->
                gzip.write(json.toByteArray(Charsets.UTF_8))
            }
        }.toByteArray()
        val server = ServerSocket(0)
        val serverThread = thread(name = "yun-gzip-test-server") {
            runCatching {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    var contentLength = 0
                    while (true) {
                        val line = readLine(input) ?: break
                        if (line.isEmpty()) break
                        if (line.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
                        }
                    }
                    val discard = ByteArray(4096)
                    var remaining = contentLength
                    while (remaining > 0) {
                        val read = input.read(discard, 0, minOf(discard.size, remaining))
                        if (read < 0) break
                        remaining -= read
                    }
                    val headers = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/json; charset=utf-8\r\n" +
                        "Content-Encoding: gzip\r\n" +
                        "Content-Length: ${compressed.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.US_ASCII))
                        write(compressed)
                        flush()
                    }
                }
            }
        }
        try {
            val api = YunApi(
                host = "http://127.0.0.1:${server.localPort}/m-api",
                loginUrl = "appLoginHGD",
                appEdition = "3.6.6",
                token = "test-token",
                deviceId = "1234567890123456",
                deviceName = "Xiaomi",
                uuid = "1234567890123456",
                sysEdition = "14",
            )
            val result = api.getHomeRunInfo()

            assertEquals(200, result.optInt("code"))
            assertEquals(
                1,
                result.optJSONObject("data")?.optInt("qualifiedCount"),
            )
        } finally {
            server.close()
            serverThread.join(2_000)
        }
    }

    private fun readLine(input: InputStream): String? {
        val line = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte < 0) return if (line.size() == 0) null else line.toString("UTF-8")
            if (byte == '\n'.code) return line.toString("UTF-8")
            if (byte != '\r'.code) line.write(byte)
        }
    }
}
