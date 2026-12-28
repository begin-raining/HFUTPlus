package com.hfutplus.companion.data.update

/** GitHub Release 中的一个 APK 附件。 */
data class UpdateApk(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    /** GitHub API 的资源地址，优先走它；某些网络只放行 api.github.com。 */
    val apiUrl: String,
    val sha256: String,
)

/** 已解析的 GitHub Release 元数据。 */
data class UpdateRelease(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val releaseUrl: String,
    val publishedAt: String?,
    val apk: UpdateApk?,
)

/** 已确认有新版本且具备可下载 APK 的更新候选。 */
data class UpdateCandidate(
    val release: UpdateRelease,
    val apk: UpdateApk,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersionName: String) : UpdateState
    data class Available(val candidate: UpdateCandidate) : UpdateState
    data class Downloading(
        val candidate: UpdateCandidate,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState
    data class Verifying(val candidate: UpdateCandidate) : UpdateState
    data class ReadyToInstall(
        val candidate: UpdateCandidate,
        val apkPath: String,
    ) : UpdateState
    data class NeedsInstallPermission(
        val candidate: UpdateCandidate,
        val apkPath: String,
    ) : UpdateState
    data class Error(
        val message: String,
        val candidate: UpdateCandidate? = null,
    ) : UpdateState
}

class UpdateException(message: String) : Exception(message)
