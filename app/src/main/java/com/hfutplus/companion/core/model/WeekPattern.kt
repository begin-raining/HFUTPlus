package com.hfutplus.companion.core.model

/**
 * 教学周表达式。支持：
 * - "1-16"
 * - "1-16单" / "1-16双"
 * - "1,3,5-9"
 * - "1-16周"（“周”会被忽略）
 *
 * 解析失败时按“全周有效”处理，保证课表不会因为一条坏数据而完全不显示。
 */
class WeekPattern(val raw: String) {
    private data class Rule(
        val start: Int,
        val end: Int,
        val parity: Int?,
    )

    private val rules: List<Rule> = parse(raw)

    fun isActive(week: Int): Boolean {
        if (week <= 0) return false
        if (rules.isEmpty()) return true
        return rules.any { rule ->
            week in rule.start..rule.end && (rule.parity == null || week % 2 == rule.parity)
        }
    }

    fun describe(): String = when {
        raw.isBlank() -> "全周"
        raw.contains("单") -> "$raw 周"
        raw.contains("双") -> "$raw 周"
        else -> "$raw 周"
    }

    private fun parse(value: String): List<Rule> {
        val normalized = value
            .replace("周", "")
            .replace("（", "(")
            .replace("）", ")")
            .trim()
        if (normalized.isBlank()) return emptyList()

        return normalized
            .split(',', '，', ';', '；')
            .mapNotNull { part ->
                val text = part.trim()
                if (text.isEmpty()) return@mapNotNull null
                val parity = when {
                    text.contains("单") -> 1
                    text.contains("双") -> 0
                    else -> null
                }
                val numbers = Regex("\\d+")
                    .findAll(text)
                    .map { it.value.toInt() }
                    .toList()
                when {
                    numbers.isEmpty() -> null
                    numbers.size == 1 -> Rule(numbers[0], numbers[0], parity)
                    else -> Rule(
                        start = minOf(numbers.first(), numbers.last()),
                        end = maxOf(numbers.first(), numbers.last()),
                        parity = parity,
                    )
                }
            }
    }
}
