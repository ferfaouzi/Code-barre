package com.smartscan.core

/** Minimal GS1 Application Identifier support for GS1-128. Input format: (01)09501101530003(17)271231(10)ABC */
object Gs1 {
    const val FNC1 = 'ñ'

    val GTIN_AIS = setOf("01", "02")

    /** AIs whose first two digits mean a predefined (fixed) length: no FNC1 separator needed after them. */
    private val PREDEFINED_PREFIX = setOf(
        "00", "01", "02", "03", "04", "11", "12", "13", "14", "15", "16", "17", "18", "19",
        "20", "31", "32", "33", "34", "35", "36", "41",
    )

    private fun fixedLength(ai: String): Int? = when {
        ai == "00" -> 18
        ai in setOf("01", "02", "03") -> 14
        ai == "04" -> 16
        ai.length == 2 && ai[0] == '1' && ai != "10" -> 6
        ai == "20" -> 2
        ai.length == 4 && ai.substring(0, 2) in setOf("31", "32", "33", "34", "35", "36") -> 6
        ai.length == 3 && ai.startsWith("41") -> 13
        else -> null
    }

    private val segment = Regex("""\((\d{2,4})\)([^()]+)""")

    fun parse(input: String): List<Pair<String, String>>? {
        val s = input.replace(" ", "")
        if (!s.startsWith("(")) return null
        val result = mutableListOf<Pair<String, String>>()
        var pos = 0
        while (pos < s.length) {
            val m = segment.matchAt(s, pos) ?: return null
            val ai = m.groupValues[1]
            val value = m.groupValues[2]
            if (ai.length == 2 && ai.substring(0, 2) in setOf("31", "32", "33", "34", "35", "36")) return null
            val fixed = fixedLength(ai)
            if (fixed != null && (value.length != fixed || !value.all(Char::isDigit))) return null
            if (fixed == null && value.length > 90) return null
            if (value.any { it.code !in 32..126 }) return null
            result += ai to value
            pos = m.range.last + 1
        }
        return result.ifEmpty { null }
    }

    fun toHumanReadable(parts: List<Pair<String, String>>) = parts.joinToString("") { "(${it.first})${it.second}" }

    fun toBarcodeData(parts: List<Pair<String, String>>): String {
        val sb = StringBuilder().append(FNC1)
        parts.forEachIndexed { i, (ai, value) ->
            sb.append(ai).append(value)
            val variable = ai.substring(0, 2) !in PREDEFINED_PREFIX
            if (variable && i != parts.lastIndex) sb.append(FNC1)
        }
        return sb.toString()
    }
}
