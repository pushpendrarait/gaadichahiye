package com.gaadichahiye.app.data

/**
 * Pure Kotlin RFC-8259 JSON parser and serializer.
 * Avoids Android org.json stub failures in local JVM unit tests and adds zero dependencies.
 */
sealed interface JsonValue {
    data object JsonNull : JsonValue
    data class JsonBool(val value: Boolean) : JsonValue
    data class JsonNumber(val raw: String) : JsonValue {
        fun asDouble(): Double = raw.toDoubleOrNull() ?: 0.0
        fun asLong(): Long = raw.toLongOrNull() ?: raw.toDoubleOrNull()?.toLong() ?: 0L
        fun asInt(): Int = asLong().toInt()
    }
    data class JsonString(val value: String) : JsonValue
    data class JsonArray(val items: List<JsonValue>) : JsonValue {
        operator fun get(index: Int): JsonValue? = items.getOrNull(index)
    }
    data class JsonObject(val fields: Map<String, JsonValue>) : JsonValue {
        operator fun get(key: String): JsonValue? = fields[key]
        fun stringOrNull(key: String): String? = (fields[key] as? JsonString)?.value
        fun objOrNull(key: String): JsonObject? = fields[key] as? JsonObject
        fun arrayOrNull(key: String): JsonArray? = fields[key] as? JsonArray
        fun boolOrNull(key: String): Boolean? = (fields[key] as? JsonBool)?.value
        fun numOrNull(key: String): JsonNumber? = fields[key] as? JsonNumber
    }
}

class JsonParseException(message: String) : IllegalArgumentException(message)

object SimpleJson {
    fun parse(input: String): JsonValue {
        val parser = Parser(input)
        parser.skipWhitespace()
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw JsonParseException("Unexpected trailing character at index ${parser.index}")
        }
        return value
    }

    fun parseObject(input: String): JsonValue.JsonObject {
        val v = parse(input)
        return v as? JsonValue.JsonObject
            ?: throw JsonParseException("Expected JSON object")
    }

    fun parseArray(input: String): JsonValue.JsonArray {
        val v = parse(input)
        return v as? JsonValue.JsonArray
            ?: throw JsonParseException("Expected JSON array")
    }

    fun stringify(value: JsonValue): String {
        val sb = StringBuilder()
        writeValue(value, sb)
        return sb.toString()
    }

    fun obj(vararg pairs: Pair<String, JsonValue>): JsonValue.JsonObject =
        JsonValue.JsonObject(linkedMapOf(*pairs))

    fun arr(vararg items: JsonValue): JsonValue.JsonArray =
        JsonValue.JsonArray(items.toList())

    fun str(value: String): JsonValue.JsonString = JsonValue.JsonString(value)

    fun bool(value: Boolean): JsonValue.JsonBool = JsonValue.JsonBool(value)

    fun num(value: Long): JsonValue.JsonNumber = JsonValue.JsonNumber(value.toString())

    fun num(value: Int): JsonValue.JsonNumber = JsonValue.JsonNumber(value.toString())

    fun num(value: Double): JsonValue.JsonNumber {
        require(value.isFinite()) { "Non-finite JSON number: $value" }
        return JsonValue.JsonNumber(value.toString())
    }

    private fun writeValue(value: JsonValue, sb: StringBuilder) {
        when (value) {
            is JsonValue.JsonNull -> sb.append("null")
            is JsonValue.JsonBool -> sb.append(if (value.value) "true" else "false")
            is JsonValue.JsonNumber -> sb.append(value.raw)
            is JsonValue.JsonString -> writeString(value.value, sb)
            is JsonValue.JsonArray -> {
                sb.append('[')
                value.items.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    writeValue(item, sb)
                }
                sb.append(']')
            }
            is JsonValue.JsonObject -> {
                sb.append('{')
                var first = true
                for ((k, v) in value.fields) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(k, sb)
                    sb.append(':')
                    writeValue(v, sb)
                }
                sb.append('}')
            }
        }
    }

    private fun writeString(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        var index: Int = 0

        fun isAtEnd(): Boolean = index >= src.length

        fun skipWhitespace() {
            while (index < src.length) {
                when (src[index]) {
                    ' ', '\t', '\r', '\n' -> index++
                    else -> return
                }
            }
        }

        fun parseValue(): JsonValue {
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("Unexpected end of JSON input")
            return when (src[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonValue.JsonString(parseString())
                't' -> parseLiteral("true", JsonValue.JsonBool(true))
                'f' -> parseLiteral("false", JsonValue.JsonBool(false))
                'n' -> parseLiteral("null", JsonValue.JsonNull)
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonParseException("Unexpected character '${src[index]}' at index $index")
            }
        }

        private fun parseLiteral(literal: String, result: JsonValue): JsonValue {
            if (!src.startsWith(literal, index)) {
                throw JsonParseException("Expected '$literal' at index $index")
            }
            index += literal.length
            return result
        }

        private fun parseObject(): JsonValue.JsonObject {
            expect('{')
            skipWhitespace()
            val map = linkedMapOf<String, JsonValue>()
            if (peek() == '}') {
                index++
                return JsonValue.JsonObject(map)
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') {
                    throw JsonParseException("Expected string key at index $index")
                }
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> {
                        index++
                        skipWhitespace()
                    }
                    '}' -> {
                        index++
                        return JsonValue.JsonObject(map)
                    }
                    else -> throw JsonParseException("Expected ',' or '}' at index $index")
                }
            }
        }

        private fun parseArray(): JsonValue.JsonArray {
            expect('[')
            skipWhitespace()
            val list = mutableListOf<JsonValue>()
            if (peek() == ']') {
                index++
                return JsonValue.JsonArray(list)
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> {
                        index++
                        skipWhitespace()
                    }
                    ']' -> {
                        index++
                        return JsonValue.JsonArray(list)
                    }
                    else -> throw JsonParseException("Expected ',' or ']' at index $index")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (index < src.length) {
                val ch = src[index++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (isAtEnd()) throw JsonParseException("Unterminated escape sequence")
                        when (val esc = src[index++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 > src.length) {
                                    throw JsonParseException("Incomplete unicode escape at index $index")
                                }
                                val hex = src.substring(index, index + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonParseException("Invalid unicode escape '\\u$hex'")
                                sb.append(code.toChar())
                                index += 4
                            }
                            else -> throw JsonParseException("Invalid escape '\\$esc' at index ${index - 1}")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw JsonParseException("Unescaped control character at index ${index - 1}")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw JsonParseException("Unterminated JSON string")
        }

        private fun parseNumber(): JsonValue.JsonNumber {
            val start = index
            if (peek() == '-') index++
            when (peek()) {
                '0' -> index++
                in '1'..'9' -> {
                    index++
                    while (peek() in '0'..'9') index++
                }
                else -> throw JsonParseException("Invalid number at index $index")
            }
            if (peek() == '.') {
                index++
                if (peek() !in '0'..'9') {
                    throw JsonParseException("Expected digit after decimal point at index $index")
                }
                while (peek() in '0'..'9') index++
            }
            if (peek() == 'e' || peek() == 'E') {
                index++
                if (peek() == '+' || peek() == '-') index++
                if (peek() !in '0'..'9') {
                    throw JsonParseException("Expected digit in exponent at index $index")
                }
                while (peek() in '0'..'9') index++
            }
            return JsonValue.JsonNumber(src.substring(start, index))
        }

        private fun peek(): Char = if (index < src.length) src[index] else '\u0000'

        private fun expect(expected: Char) {
            if (index >= src.length || src[index] != expected) {
                throw JsonParseException("Expected '$expected' at index $index")
            }
            index++
        }
    }
}
