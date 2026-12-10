package com.digiinn360.netlab.app.ui.screens.dns

import com.digiinn360.netlab.core.network.dns.DnsRecord
import com.digiinn360.netlab.core.network.dns.DnsRecordType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("dnsRecordIconLabel")
class DnsRecordIconLabelTest {
    @Test
    fun `known record types use their display name`() {
        val record = DnsRecord(DnsRecordType.MX, "example.com", "10 mail.example.com", 300, "")
        assertEquals("MX", dnsRecordIconLabel(record))
    }

    @Test
    fun `OPT pseudo-record is labelled OPT rather than the TXT fallback`() {
        val opt = DnsRecord(type = null, name = "", value = "", ttl = 0, rawLine = "", rrTypeName = "OPT")
        assertEquals("OPT", dnsRecordIconLabel(opt))
    }

    @Test
    fun `longer type names are not truncated`() {
        val cname = DnsRecord(DnsRecordType.CNAME, "www.example.com", "example.com", 300, "")
        assertEquals("CNAME", dnsRecordIconLabel(cname))
    }
}
