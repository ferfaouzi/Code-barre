package com.smartscan.core

object Csv {
    fun escape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }
        val v = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$v\"" else v
    }

    /** UTF-8 CSV with BOM so Excel opens Arabic/Chinese/Japanese text correctly. */
    fun build(header: List<String>, rows: List<List<String>>): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(header.joinToString(",") { escape(it) }).append("\r\n")
        rows.forEach { r -> sb.append(r.joinToString(",") { escape(it) }).append("\r\n") }
        return sb.toString()
    }
}
