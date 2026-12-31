package com.hfutplus.companion.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.hfutplus.companion.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * GitHub Releases 应用内更新。
 *
 * 流程：检查最新 release → 校验版本 → 下载 APK 并校验大小/SHA-256 →
 * 校验包名/versionCode/签名 → 交给系统安装器覆盖安装。
 *
 * 不请求、不保存 GitHub token；不执行静默安装，也不会先卸载旧版本。
 */
class UpdateRepository(
    context: Context,
    private val client: GitHubReleaseClient = GitHubReleaseClient(),
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val installInProgress = AtomicBoolean(false)
    private val checkPrefs = appContext.getSharedPreferences("update_check", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val updatesDir: File
        get() = File(appContext.filesDir, "updates")

    /**
     * 自动检测入口：应用启动或回到前台时调用，同一时间窗口内只检查一次。
     * 这里只负责“发现新版本”，下载和安装仍需用户在“版本与更新”里确认。
     */
    fun checkForUpdatesIfDue(intervalMillis: Long = AUTO_CHECK_INTERVAL_MS) {
        val current = _state.value
        if (current is UpdateState.Checking ||
            current is UpdateState.Downloading ||
            current is UpdateState.Verifying
        ) {
            return
        }
        val now = System.currentTimeMillis()
        val last = checkPrefs.getLong(KEY_LAST_CHECK, 0L)
        if (last > 0L && now - last in 0 until intervalMillis) return
        checkForUpdates()
    }

    fun checkForUpdates() {
        val current = _state.value
        if (current is UpdateState.Checking ||
            current is UpdateState.Downloading ||
            current is UpdateState.Verifying
        ) {
            return
        }
        checkPrefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
        _state.value = UpdateState.Checking
        scope.launch {
            try {
                val release = client.fetchLatestRelease(BuildConfig.UPDATE_REPO)
                if (!UpdateVersion.isNewer(release.versionName, currentVersionName)) {
                    _state.value = UpdateState.UpToDate(currentVersionName)
                    return@launch
                }
                val apk = release.apk
                if (apk == null) {
                    _state.value = UpdateState.Error("最新版本 ${release.tagName} 没有 APK 附件，无法自动更新")
                    return@launch
                }
                val candidate = UpdateCandidate(release, apk)
                if (apk.sha256.isBlank()) {
                    _state.value = UpdateState.Error(
                        "最新版本没有提供 SHA-256 校验值，已拒绝自动下载；请前往 Releases 手动下载",
                        candidate,
                    )
                    return@launch
                }
                if (apk.sizeBytes <= 0) {
                    _state.value = UpdateState.Error("最新版本 APK 大小无效", candidate)
                    return@launch
                }
                _state.value = UpdateState.Available(candidate)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = UpdateState.Error(friendlyMessage(error))
            }
        }
    }

    fun downloadUpdate() {
        val candidate = when (val current = _state.value) {
            is UpdateState.Available -> current.candidate
            is UpdateState.Error -> current.candidate
            else -> null
        } ?: return
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Verifying) return

        _state.value = UpdateState.Downloading(
            candidate = candidate,
            downloadedBytes = 0,
            totalBytes = candidate.apk.sizeBytes,
        )
        scope.launch {
            val target = File(updatesDir, updateFileName(candidate))
            try {
                updatesDir.mkdirs()
                cleanOldUpdateFiles(keep = null)
                client.downloadApk(candidate.apk, target) { downloaded, total ->
                    _state.value = UpdateState.Downloading(candidate, downloaded, total)
                }
                _state.value = UpdateState.Verifying(candidate)
                verifyApk(target)
                _state.value = UpdateState.ReadyToInstall(candidate, target.absolutePath)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                target.delete()
                _state.value = UpdateState.Error(friendlyMessage(error), candidate)
            }
        }
    }

    /**
     * 校验下载文件后拉起系统安装器。若缺少“安装未知应用”权限，先打开系统授权页，
     * 返回设置页时由 [resumeAfterInstallPermission] 自动继续。
     */
    fun installUpdate() {
        val (candidate, path) = when (val current = _state.value) {
            is UpdateState.ReadyToInstall -> current.candidate to current.apkPath
            is UpdateState.NeedsInstallPermission -> current.candidate to current.apkPath
            else -> return
        }
        if (!installInProgress.compareAndSet(false, true)) return
        scope.launch {
            val file = File(path)
            try {
                if (!file.isFile) {
                    _state.value = UpdateState.Error("安装包已不存在，请重新下载", candidate)
                    return@launch
                }
                verifyApk(file)
                if (!appContext.packageManager.canRequestPackageInstalls()) {
                    _state.value = UpdateState.NeedsInstallPermission(candidate, path)
                    withContext(Dispatchers.Main) {
                        runCatching { openInstallPermissionSettings() }
                            .onFailure {
                                _state.value = UpdateState.Error(
                                    "无法打开“安装未知应用”设置：${it.message ?: "未知错误"}",
                                    candidate,
                                )
                            }
                    }
                    return@launch
                }
                _state.value = UpdateState.ReadyToInstall(candidate, path)
                withContext(Dispatchers.Main) {
                    runCatching { launchInstaller(file) }
                        .onFailure {
                            _state.value = UpdateState.Error(
                                "无法打开系统安装器：${it.message ?: "未知错误"}",
                                candidate,
                            )
                        }
                }
            } catch (error: UpdateException) {
                file.delete()
                _state.value = UpdateState.Error(error.message ?: "更新包校验失败", candidate)
            } catch (error: Exception) {
                _state.value = UpdateState.Error(friendlyMessage(error), candidate)
            } finally {
                installInProgress.set(false)
            }
        }
    }

    /** 从“安装未知应用”设置页返回时调用；只自动继续已经被打断的一次安装。 */
    fun resumeAfterInstallPermission() {
        if (_state.value !is UpdateState.NeedsInstallPermission) return
        if (appContext.packageManager.canRequestPackageInstalls()) {
            installUpdate()
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(file: File) {
        if (!file.isFile || file.length() <= 0) throw UpdateException("安装包不存在或为空")
        val packageManager = appContext.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw UpdateException("无法读取下载的安装包")
        if (archive.packageName != appContext.packageName) {
            throw UpdateException("安装包包名不匹配，已拒绝安装")
        }
        if (PackageInfoCompat.getLongVersionCode(archive) <= currentVersionCode) {
            throw UpdateException("下载的版本没有高于当前版本，已拒绝安装")
        }
        val current = packageManager.getPackageInfo(appContext.packageName, flags)
        val archiveSigners = signerDigests(archive)
        val currentSigners = signerDigests(current)
        if (archiveSigners.isEmpty() || currentSigners.isEmpty() || archiveSigners != currentSigners) {
            throw UpdateException("安装包签名与当前应用不一致，已拒绝安装")
        }
    }

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures.orEmpty()
            .map { signature ->
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .toHexLower()
            }
            .toSet()
    }

    private fun launchInstaller(apk: File) {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
    }

    private fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }

    private fun updateFileName(candidate: UpdateCandidate): String {
        val safeVersion = candidate.release.versionName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "update" }
            .take(60)
        return "HFUTPlus-${safeVersion}.apk"
    }

    private fun cleanOldUpdateFiles(keep: File?) {
        val keepPath = keep?.absolutePath
        updatesDir.listFiles()?.forEach { file ->
            if (file.absolutePath != keepPath && file.isFile &&
                (file.name.endsWith(".apk") || file.name.endsWith(".part"))
            ) {
                file.delete()
            }
        }
    }

    private fun friendlyMessage(error: Throwable): String = when (error) {
        is UpdateException -> error.message ?: "更新失败"
        is SocketTimeoutException -> "连接 GitHub 超时，请检查网络后重试"
        is UnknownHostException -> "无法解析 GitHub 域名，请检查网络后重试"
        is IOException -> "网络连接失败，请检查网络或手机 VPN 后重试"
        else -> "更新失败，请稍后重试"
    }

    private companion object {
        const val KEY_LAST_CHECK = "last_check_epoch_millis"
        const val AUTO_CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L
    }
}
