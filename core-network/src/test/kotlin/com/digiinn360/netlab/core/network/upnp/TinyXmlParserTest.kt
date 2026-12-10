package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TinyXmlParserTest {
    @Test
    fun `reads nested elements, drops namespace prefixes and decodes entities`() {
        val xml = "<a:root xmlns:a='x'><a:child>1 &lt; 2 &amp; &#65;&#x42;</a:child><empty/></a:root>"
        val root = TinyXmlParser.parse(xml)

        assertNotNull(root)
        assertEquals("root", root!!.name)
        assertEquals("1 < 2 & AB", root.childText("child"))
        assertNotNull(root.child("empty"))
        assertNull(root.childText("empty"))
    }

    @Test
    fun `CDATA is kept literally and comments and processing instructions are skipped`() {
        val root = TinyXmlParser.parse("<?xml version='1.0'?><!-- c --><r><v><![CDATA[<b>&amp;</b>]]></v></r>")

        assertEquals("<b>&amp;</b>", root!!.childText("v"))
    }

    @Test
    fun `any DOCTYPE or ENTITY declaration rejects the whole document`() {
        assertNull(TinyXmlParser.parse(UpnpFixtures.XXE_DESCRIPTION))
        assertNull(TinyXmlParser.parse("<!DOCTYPE r><r/>"))
    }

    @Test
    fun `unknown entities are kept literally instead of expanded`() {
        assertEquals("&xxe; &", TinyXmlParser.parse("<r><v>&xxe; &</v></r>")!!.childText("v"))
    }

    @Test
    fun `attributes with a quoted greater-than do not end the tag early`() {
        val root = TinyXmlParser.parse("<r a=\"x>y\"><v>ok</v></r>")

        assertEquals("ok", root!!.childText("v"))
    }

    @Test
    fun `unclosed elements at the end of input are closed tolerantly`() {
        val root = TinyXmlParser.parse("<r><v>text</v><w>more")

        assertEquals("more", root!!.childText("w"))
    }

    @Test
    fun `depth beyond the limit is rejected`() {
        val deep = "<a>".repeat(TinyXmlParser.MAX_DEPTH + 1) + "</a>".repeat(TinyXmlParser.MAX_DEPTH + 1)

        assertNull(TinyXmlParser.parse(deep))
    }

    @Test
    fun `element count beyond the limit is rejected`() {
        val many = "<r>" + "<i/>".repeat(TinyXmlParser.MAX_ELEMENTS + 1) + "</r>"

        assertNull(TinyXmlParser.parse(many))
    }

    @Test
    fun `text per element is truncated to the cap`() {
        val root = TinyXmlParser.parse("<r><v>" + "x".repeat(TinyXmlParser.MAX_TEXT_CHARS * 2) + "</v></r>")

        assertEquals(TinyXmlParser.MAX_TEXT_CHARS, root!!.childText("v")!!.length)
    }

    @Test
    fun `unterminated tags and comments fail closed`() {
        assertNull(TinyXmlParser.parse("<r><v"))
        assertNull(TinyXmlParser.parse("<r><!-- never closed"))
        assertNull(TinyXmlParser.parse("plain text"))
    }

    @Test
    fun `numeric entities for control characters are kept literally`() {
        assertEquals("a&#1;b&#x7;c", TinyXmlParser.decodeEntities("a&#1;b&#x7;c"))
    }

    @Test
    fun `numeric entities must be digits only`() {
        assertEquals("&#+65;&#x-41;&# 65;&#;", TinyXmlParser.decodeEntities("&#+65;&#x-41;&# 65;&#;"))
        assertEquals("A", TinyXmlParser.decodeEntities("&#65;"))
    }

    @Test
    fun `a bidi override entity decodes so the description cleaner can drop it`() {
        assertEquals("\u202E", TinyXmlParser.decodeEntities("&#x202E;"))
    }
}
