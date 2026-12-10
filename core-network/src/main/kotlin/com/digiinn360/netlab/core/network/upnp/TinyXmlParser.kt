package com.digiinn360.netlab.core.network.upnp

/** An XML element reduced to what UPnP descriptions need: local name, text and child elements. */
class XmlNode(
    /** Local name: any namespace prefix is dropped. */
    val name: String,
    val text: String,
    val children: List<XmlNode>,
) {
    fun child(name: String): XmlNode? = children.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun childrenNamed(name: String): List<XmlNode> = children.filter { it.name.equals(name, ignoreCase = true) }

    /** Trimmed text of the first child called [name], or null when absent or blank. */
    fun childText(name: String): String? = child(name)?.text?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * A small, tolerant, non-validating XML reader for device descriptions.
 *
 * It never loads DTDs or external entities: any `<!DOCTYPE` or `<!ENTITY` makes the whole
 * document rejected, so XXE and entity-expansion attacks have nothing to work with. Only the
 * five predefined entities and numeric character references are decoded. Depth, element count
 * and text length are all bounded. Attributes are skipped (UPnP descriptions do not use them).
 */
object TinyXmlParser {
    const val MAX_DEPTH = 32
    const val MAX_ELEMENTS = 4_000
    const val MAX_TEXT_CHARS = 2_048

    private const val RADIX_HEX = 16
    private const val RADIX_DECIMAL = 10
    private const val MAX_ENTITY_CHARS = 10

    /** Returns the root element, or null when the input is not acceptable XML. */
    fun parse(xml: String): XmlNode? = runCatching { Reader(xml).readDocument() }.getOrNull()

    private class Builder(
        val name: String,
    ) {
        val text = StringBuilder()
        val children = mutableListOf<XmlNode>()

        fun appendText(value: String) {
            val room = MAX_TEXT_CHARS - text.length
            if (room > 0) text.append(value, 0, minOf(room, value.length))
        }

        fun build(): XmlNode = XmlNode(name, text.toString().trim(), children.toList())
    }

    private class RejectedXmlException : IllegalArgumentException("Rejected XML")

    private class Reader(
        private val xml: String,
    ) {
        private var pos = 0
        private var elements = 0
        private val stack = ArrayDeque<Builder>()
        private var root: XmlNode? = null

        fun readDocument(): XmlNode? {
            while (pos < xml.length && root == null) {
                if (xml[pos] == '<') readMarkup() else readText()
            }
            // Tolerate unclosed elements at end of input by closing them in order.
            while (root == null && stack.isNotEmpty()) closeTop()
            return root
        }

        private fun readMarkup() {
            when {
                xml.startsWith("<?", pos) -> skipPast("?>")

                xml.startsWith("<!--", pos) -> skipPast("-->")

                xml.startsWith("<![CDATA[", pos) -> readCdata()

                xml.startsWith("<!", pos) -> throw RejectedXmlException()

                // DOCTYPE, ENTITY and friends.
                xml.startsWith("</", pos) -> readEndTag()

                else -> readStartTag()
            }
        }

        private fun readCdata() {
            val start = pos + "<![CDATA[".length
            val end = xml.indexOf("]]>", start).takeIf { it >= 0 } ?: throw RejectedXmlException()
            stack.lastOrNull()?.appendText(xml.substring(start, end))
            pos = end + "]]>".length
        }

        private fun readStartTag() {
            val end = tagEnd(pos + 1)
            val body = xml.substring(pos + 1, end)
            pos = end + 1
            val selfClosing = body.endsWith("/")
            val name = localName(body.removeSuffix("/").trim().takeWhile { !it.isWhitespace() })
            if (name.isEmpty()) throw RejectedXmlException()
            elements++
            if (elements > MAX_ELEMENTS || stack.size >= MAX_DEPTH) throw RejectedXmlException()
            stack.addLast(Builder(name))
            if (selfClosing) closeTop()
        }

        private fun readEndTag() {
            val end = tagEnd(pos + 2)
            val name = localName(xml.substring(pos + 2, end).trim())
            pos = end + 1
            // Tolerant: close up to the matching element; ignore a stray end tag.
            if (stack.none { it.name.equals(name, ignoreCase = true) }) return
            while (stack.isNotEmpty()) {
                val closing = stack.last().name
                closeTop()
                if (closing.equals(name, ignoreCase = true)) return
            }
        }

        private fun closeTop() {
            val node = stack.removeLast().build()
            val parent = stack.lastOrNull()
            if (parent == null) root = node else parent.children += node
        }

        private fun readText() {
            val end = xml.indexOf('<', pos).takeIf { it >= 0 } ?: xml.length
            val raw = xml.substring(pos, end)
            pos = end
            stack.lastOrNull()?.appendText(decodeEntities(raw))
        }

        /** Finds the closing '>' of a tag, honouring quoted attribute values. */
        private fun tagEnd(from: Int): Int {
            var quote: Char? = null
            var i = from
            while (i < xml.length) {
                val c = xml[i]
                when {
                    quote != null -> if (c == quote) quote = null
                    c == '"' || c == '\'' -> quote = c
                    c == '>' -> return i
                }
                i++
            }
            throw RejectedXmlException()
        }

        private fun skipPast(terminator: String) {
            val end = xml.indexOf(terminator, pos).takeIf { it >= 0 } ?: throw RejectedXmlException()
            pos = end + terminator.length
        }

        private fun localName(qualified: String): String = qualified.substringAfter(':')
    }

    /** Decodes predefined and numeric entities; anything else is kept literally. */
    fun decodeEntities(raw: String): String {
        if ('&' !in raw) return raw
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            val semicolon = if (c == '&') raw.indexOf(';', i) else -1
            val isEntity = semicolon > i && semicolon - i <= MAX_ENTITY_CHARS
            val decoded = if (isEntity) entity(raw.substring(i + 1, semicolon)) else null
            if (decoded != null) {
                out.append(decoded)
                i = semicolon + 1
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    private fun entity(name: String): String? =
        when {
            name == "lt" -> "<"
            name == "gt" -> ">"
            name == "amp" -> "&"
            name == "quot" -> "\""
            name == "apos" -> "'"
            name.startsWith("#x") || name.startsWith("#X") -> codePoint(name.substring(2), RADIX_HEX)
            name.startsWith("#") -> codePoint(name.substring(1), RADIX_DECIMAL)
            else -> null
        }

    /**
     * A numeric reference: only digits of [radix] (no sign, no spaces), and never a control
     * character or a lone surrogate. Anything else stays literal text.
     */
    private fun codePoint(
        digits: String,
        radix: Int,
    ): String? {
        val allDigits = digits.isNotEmpty() && digits.all { Character.digit(it, radix) >= 0 }
        val value = if (allDigits) digits.toIntOrNull(radix) else null
        val acceptable =
            value != null &&
                Character.isValidCodePoint(value) &&
                !Character.isISOControl(value) &&
                Character.getType(value) != Character.SURROGATE.toInt()
        return if (acceptable) String(Character.toChars(requireNotNull(value))) else null
    }
}
