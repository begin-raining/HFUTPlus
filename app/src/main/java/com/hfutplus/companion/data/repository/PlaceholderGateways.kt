package com.hfutplus.companion.data.repository

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.AssistantImage
import com.hfutplus.companion.core.model.AssistantReply
import com.hfutplus.companion.core.model.CampusCardGateway
import com.hfutplus.companion.core.model.CampusCardSnapshot
import com.hfutplus.companion.core.model.DshBridgeGateway
import com.hfutplus.companion.core.model.DshTask
import com.hfutplus.companion.core.model.LedgerEntry
import com.hfutplus.companion.core.model.LedgerGateway
import java.time.Instant

/**
 * 未配置时的显式空实现。UI 必须读取 isConfigured，不要假装功能已经可用。
 */
class UnconfiguredCampusCardGateway : CampusCardGateway {
    override val isConfigured: Boolean = false

    override suspend fun fetchSnapshot(): Result<CampusCardSnapshot> =
        Result.failure(UnsupportedOperationException("慧新易校接口尚未采集/配置"))

    override fun rechargeDeepLink(): String? = null
}

class UnconfiguredLedgerGateway : LedgerGateway {
    override suspend fun fetchSince(since: Instant): Result<List<LedgerEntry>> =
        Result.failure(UnsupportedOperationException("记账 App 接口尚未定义"))
}

class UnconfiguredAssistantGateway : AssistantGateway {
    override val isConfigured: Boolean = false

    override suspend fun chat(
        message: String,
        context: AssistantContext,
        image: AssistantImage?,
    ): Result<AssistantReply> =
        Result.failure(UnsupportedOperationException("AI 管家尚未配置"))
}

class UnconfiguredDshBridgeGateway : DshBridgeGateway {
    override val isConfigured: Boolean = false

    override suspend fun submit(task: DshTask): Result<String> =
        Result.failure(UnsupportedOperationException("DSH 远程桥尚未配置"))

    override suspend fun status(taskId: String): Result<String> =
        Result.failure(UnsupportedOperationException("DSH 远程桥尚未配置"))
}
