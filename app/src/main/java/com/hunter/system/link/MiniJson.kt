package com.hunter.system.link

/**
 * Tiny JSON reader for the few request bodies the link accepts.
 * Returns Map<String, Any?>, List<Any?>, String, Long, Double, Boolean or null.
 * Written by hand so the protocol code has no Android dependency and can be tested on a PC.
 */
object MiniJson {
    class JsonError(msg: String) : Exception(msg)

    fun parse(text: String): Any? {
        if (text.length > 400_000) throw JsonError("too large")
        val p = Reader(text)
        p.ws()
        val v = p.value(0)
        p.ws()
        if (p.i != text.length) throw JsonError("trailing data")
        return v
    }

    private class Reader(val s: String) {
        var i = 0

        fun ws() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(depth: Int): Any? {
            if (depth > 8) throw JsonError("nested too deep")
            ws()
            if (i >= s.length) throw JsonError("unexpected end")
            val c = s[i]
            return when {
                c == '{' -> obj(depth)
                c == '[' -> arr(depth)
                c == '"' -> str()
                c == 't' -> lit("true", true)
                c == 'f' -> lit("false", false)
                c == 'n' -> lit("null", null)
                c == '-' || c.isDigit() -> num()
                else -> throw JsonError("unexpected character")
            }
        }

        private fun lit(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) throw JsonError("bad literal")
            i += word.length
            return v
        }

        private fun obj(depth: Int): Map<String, Any?> {
            val m = LinkedHashMap<String, Any?>()
            i++
            ws()
            if (i < s.length && s[i] == '}') {
                i++
                return m
            }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') throw JsonError("expected key")
                val k = str()
                ws()
                if (i >= s.length || s[i] != ':') throw JsonError("expected colon")
                i++
                m[k] = value(depth + 1)
                ws()
                if (i >= s.length) throw JsonError("unterminated object")
                if (s[i] == ',') {
                    i++
                    continue
                }
                if (s[i] == '}') {
                    i++
                    return m
                }
                throw JsonError("bad object")
            }
        }

        private fun arr(depth: Int): List<Any?> {
            val l = ArrayList<Any?>()
            i++
            ws()
            if (i < s.length && s[i] == ']') {
                i++
                return l
            }
            while (true) {
                l.add(value(depth + 1))
                ws()
                if (i >= s.length) throw JsonError("unterminated array")
                if (s[i] == ',') {
                    i++
                    continue
                }
                if (s[i] == ']') {
                    i++
                    return l
                }
                throw JsonError("bad array")
            }
        }

        private fun str(): String {
            val sb = StringBuilder()
            i++
            while (true) {
                if (i >= s.length) throw JsonError("unterminated string")
                val c = s[i++]
                if (c == '"') return sb.toString()
                if (c != '\\') {
                    sb.append(c)
                    continue
                }
                if (i >= s.length) throw JsonError("bad escape")
                when (val e = s[i++]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 > s.length) throw JsonError("bad unicode escape")
                        val hex = s.substring(i, i + 4)
                        sb.append(hex.toIntOrNull(16)?.toChar() ?: throw JsonError("bad unicode escape"))
                        i += 4
                    }
                    else -> throw JsonError("bad escape \\$e")
                }
            }
        }

        private fun num(): Any {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            val t = s.substring(start, i)
            return if (t.any { it == '.' || it == 'e' || it == 'E' }) {
                t.toDoubleOrNull() ?: throw JsonError("bad number")
            } else {
                t.toLongOrNull() ?: throw JsonError("bad number")
            }
        }
    }
}
