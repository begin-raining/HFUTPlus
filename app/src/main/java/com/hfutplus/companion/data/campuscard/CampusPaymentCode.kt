package com.hfutplus.companion.data.campuscard

/**
 * 慧新易校动态码批次。批次只保存在内存里用于当前页面轮换展示，不写入 Room、
 * DataStore 或 SharedPreferences，也不进入日志。
 *
 * [expiresSeconds] 是服务端返回的批次有效期（秒），0 表示服务端没有返回；
 * [fetchedAtMillis] 是本机拿到这批码的时间，用来判断批次是否仍然有效。
 */
data class CampusPaymentCodeBatch(
    val codes: List<String>,
    val expiresSeconds: Long,
    val fetchedAtMillis: Long,
) {
    override fun toString(): String =
        "CampusPaymentCodeBatch(codeCount=${codes.size}, expiresSeconds=$expiresSeconds, " +
            "fetchedAtMillis=$fetchedAtMillis)"
}

internal const val CAMPUS_PAYMENT_PAYTYPE = 2
