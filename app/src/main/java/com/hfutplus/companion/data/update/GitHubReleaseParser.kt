package com.hfutplus.companion.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val html_url: String = "",
    val published_at: String? = null,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0,
    val content_type: String = "",
    val url: String = "",
    val browser_download_url: String = "",
    val digest: String? = null,
)

internal object GitHubReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String, repo: String): UpdateRelease {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(raw) }
            .getOrElse { throw UpdateException("更新源返回的数据无法解析") }
        val tag = dto.tag_name.trim()
        if (tag.isBlank()) throw UpdateException("更新源没有返回版本号")
        val version = UpdateVersion.normalize(tag)
        if (version.isBlank()) throw UpdateException("更新源版本号为空")

        val apkAsset = pickApkAsset(dto.assets)
        return UpdateRelease(
            tagName = tag,
            versionName = version,
            title = dto.name.ifBlank { tag },
            notes = dto.body.trim(),
            releaseUrl = dto.html_url.ifBlank { "https://github.com/$repo/releases" },
            publishedAt = dto.published_at,
            apk = apkAsset?.let { asset ->
                UpdateApk(
                    name = asset.name,
                    sizeBytes = asset.size,
                    downloadUrl = asset.browser_download_url,
                    apiUrl = asset.url,
                    sha256 = parseSha256(asset.digest),
                )
            },
        )
    }

    /** 优先普通 APK；存在 preview 包时避免给正式版装上 preview。 */
    internal fun pickApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        return apks.firstOrNull { !it.name.contains("preview", ignoreCase = true) }
            ?: apks.firstOrNull()
    }

    private fun parseSha256(digest: String?): String {
        val value = digest?.trim().orEmpty()
        if (!value.startsWith("sha256:", ignoreCase = true)) return ""
        val hash = value.substringAfter(':').trim().lowercase()
        return if (hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) hash else ""
    }
}
