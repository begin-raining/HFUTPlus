package com.hfutplus.companion.data.update

import com.hfutplus.companion.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 只允许访问 GitHub 官方 HTTPS 域的更新客户端。
 *
 * APK 下载会校验 GitHub 返回的 sha256 digest 和文件大小；不保留任何 token。
 */
class GitHubReleaseClient(
    private val http: OkHttpClient = defaultHttpClient(),
) {
    private val userAgent = "HFUTPlus/${BuildConfig.VERSION_NAME}"

    suspend fun fetchLatestRelease(repo: String): UpdateRelease = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", userAgent)
            .build()
        executeFollowingRedirects(request).use { response ->
            val body = response.body?.string().orEmpty()
            when (response.code) {
                200 -> GitHubReleaseParser.parse(body, repo)
                404 -> throw UpdateException("更新源不可用：仓库未公开、还没有 Release，或地址有误")
                403 -> throw UpdateException(
                    if (response.header("X-RateLimit-Remaining") == "0" ||
                        body.contains("rate limit", ignoreCase = true)
                    ) {
                        "GitHub 请求次数受限，请稍后再试"
                    } else {
                        "GitHub 拒绝了更新请求（HTTP 403）"
                    },
                )
                else -> throw UpdateException("检查更新失败（HTTP ${response.code}）")
            }
        }
    }

    /**
     * 下载并校验 APK。先写入 .part，校验通过后才替换目标文件。
     * [onProgress] 在 IO 线程调用，参数为已下载字节数和总字节数（未知时为 expectedSize）。
     */
    suspend fun downloadApk(
        apk: UpdateApk,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (apk.sha256.isBlank()) {
            throw UpdateException("更新源没有提供 APK 的 SHA-256 校验值，已拒绝下载")
        }
        if (apk.sizeBytes <= 0) {
            throw UpdateException("更新包大小无效，已拒绝下载")
        }
        val urls = listOf(apk.apiUrl, apk.downloadUrl)
            .asSequence()
            .mapNotNull { it.takeIf(String::isNotBlank)?.toHttpUrlOrNull() }
            .filter(::isAllowedUpdateUrl)
            .distinctBy { it.toString() }
            .toList()
        if (urls.isEmpty()) {
            throw UpdateException("拒绝从非 GitHub 地址下载更新包")
        }
        target.parentFile?.mkdirs()
        var lastError: Throwable? = null
        for ((index, url) in urls.withIndex()) {
            if (index > 0) onProgress(0, apk.sizeBytes)
            try {
                return@withContext downloadFromUrl(url, apk, target, onProgress)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
                File(target.parentFile, "${target.name}.part").delete()
            }
        }
        throw lastError ?: UpdateException("没有可用的下载地址")
    }

    private suspend fun downloadFromUrl(
        url: HttpUrl,
        apk: UpdateApk,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File {
        val part = File(target.parentFile, "${target.name}.part")
        part.delete()
        val expectedSha = apk.sha256.lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", userAgent)
                .build()
            executeFollowingRedirects(request).use { response ->
                if (response.code != 200) {
                    throw UpdateException("下载更新包失败（HTTP ${response.code}）")
                }
                val body = response.body ?: throw UpdateException("下载响应为空")
                val contentLength = body.contentLength()
                if (contentLength > 0 && contentLength != apk.sizeBytes) {
                    throw UpdateException("更新包大小与 GitHub 记录不一致，已取消下载")
                }
                val total = contentLength.takeIf { it > 0 } ?: apk.sizeBytes
                var downloaded = 0L
                var lastReport = 0L
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > apk.sizeBytes) {
                                throw UpdateException("更新包大小超过 GitHub 记录，已取消下载")
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 150 || downloaded == apk.sizeBytes) {
                                lastReport = now
                                onProgress(downloaded, total)
                            }
                        }
                        output.flush()
                    }
                }
                if (downloaded <= 0) throw UpdateException("安装包为空")
                if (downloaded != apk.sizeBytes) {
                    throw UpdateException("安装包大小不匹配，已取消下载")
                }
                val actualSha = digest.digest().toHexLower()
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    throw UpdateException("安装包 SHA-256 校验失败，已删除下载文件")
                }
                target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                return target
            }
        } catch (error: Throwable) {
            part.delete()
            throw error
        }
    }

    private fun executeFollowingRedirects(initial: Request): Response {
        var request = initial
        repeat(MAX_REDIRECTS + 1) {
            if (!isAllowedUpdateUrl(request.url)) {
                throw UpdateException("不受信任的更新地址")
            }
            val response = http.newCall(request).execute()
            if (response.code !in REDIRECT_CODES) return response
            val location = response.header("Location")
            response.close()
            if (location.isNullOrBlank()) throw UpdateException("更新地址重定向缺少目标")
            val next = request.url.resolve(location)
                ?: throw UpdateException("更新地址重定向无法解析")
            if (!isAllowedUpdateUrl(next)) throw UpdateException("拒绝跳转到非 GitHub 地址")
            request = request.newBuilder().url(next).build()
        }
        throw UpdateException("更新地址重定向次数过多")
    }

    internal fun isAllowedUpdateUrl(url: HttpUrl?): Boolean {
        if (url == null || url.scheme != "https") return false
        val host = url.host.lowercase(Locale.ROOT)
        return host == "github.com" ||
            host == "api.github.com" ||
            host.endsWith(".githubusercontent.com")
    }

    companion object {
        private const val MAX_REDIRECTS = 6
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .build()
    }
}


