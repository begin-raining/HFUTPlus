package com.hfutplus.companion.data.yun

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hfutplus.companion.HFUTPlusApplication
import kotlinx.coroutines.flow.first

class YunRunWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? HFUTPlusApplication ?: return Result.success()
        val repository = app.container.yunRepository
        if (!repository.hasAccounts()) {
            YunRunNotifier(applicationContext).notifyResult(
                success = false,
                message = "定时任务未执行：还没有导入云运动 token",
            )
            return Result.success()
        }
        val settings = repository.settings.first()
        val result = repository.runAll(settings) { line ->
            android.util.Log.i("YunRunWorker", line)
        }
        result.onSuccess {
            YunRunNotifier(applicationContext).notifyResult(
                success = true,
                message = "云运动已完成：${it.take(160)}",
            )
        }.onFailure {
            YunRunNotifier(applicationContext).notifyResult(
                success = false,
                message = "云运动失败：${it.message ?: it.javaClass.simpleName}",
            )
        }
        return if (result.isSuccess) Result.success() else Result.failure()
    }

    companion object {
        private const val WORK_NAME = "yun-scheduled-run"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<YunRunWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
