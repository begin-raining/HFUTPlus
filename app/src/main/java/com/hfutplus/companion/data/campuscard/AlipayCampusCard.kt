package com.hfutplus.companion.data.campuscard

import android.content.Context
import android.content.Intent

/**
 * 慧新易校本身不承载校园卡充值；学校官方渠道是支付宝“校园派/校园一卡通”。
 * 支付宝没有公开稳定的校园卡小程序 scheme，因此打开支付宝首页，并给出精确路径。
 */
object AlipayCampusCard {
    const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"

    const val GUIDE =
        "支付宝 → 校园派（或搜索「校园一卡通」）→ 选择 合肥工业大学 · 翡翠湖校区 " +
            "→ 输入姓名、学号 → 选择金额并充值"

    fun isInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(ALIPAY_PACKAGE) != null

    fun open(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(ALIPAY_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }
}
