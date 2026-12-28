package com.hfutplus.companion.data.update

/**
 * 比较 GitHub release tag 与 BuildConfig.VERSION_NAME。
 *
 * 只用于“有没有新版本”的提示；真正安装前还会解析 APK 的 versionCode 和签名。
 * 支持 v 前缀、任意段数的点分数字版本，以及 -pre.release 形式的预发布后缀。
 */
object UpdateVersion {
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    fun compare(left: String, right: String): Int {
        val a = normalize(left)
        val b = normalize(right)
        val coreA = a.substringBefore('-').substringBefore('+')
        val coreB = b.substringBefore('-').substringBefore('+')
        val partsA = coreA.split('.')
        val partsB = coreB.split('.')
        val count = maxOf(partsA.size, partsB.size)
        for (index in 0 until count) {
            val valueA = partsA.getOrNull(index)?.takeWhile(Char::isDigit)?.toIntOrNull() ?: 0
            val valueB = partsB.getOrNull(index)?.takeWhile(Char::isDigit)?.toIntOrNull() ?: 0
            if (valueA != valueB) return if (valueA > valueB) 1 else -1
        }
        val preA = a.contains('-')
        val preB = b.contains('-')
        if (preA != preB) return if (preA) -1 else 1
        return 0
    }

    fun isNewer(latest: String, current: String): Boolean = compare(latest, current) > 0
}

internal fun ByteArray.toHexLower(): String = buildString(size * 2) {
    for (byte in this@toHexLower) {
        val value = byte.toInt() and 0xff
        if (value < 0x10) append('0')
        append(Integer.toHexString(value))
    }
}
