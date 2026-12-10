package com.digiinn360.netlab.core.network.upnp

/** Description and SSDP fixtures modelled on real devices (values anonymised). */
internal object UpnpFixtures {
    const val ROUTER_UUID = "11111111-2222-3333-4444-555555555555"

    val ROUTER_RESPONSE =
        "HTTP/1.1 200 OK\r\n" +
            "CACHE-CONTROL: max-age=120\r\n" +
            "ST: urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n" +
            "USN: uuid:$ROUTER_UUID::urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n" +
            "EXT:\r\n" +
            "SERVER: Linux/5.4 UPnP/1.1 MiniUPnPd/2.2.1\r\n" +
            "LOCATION: http://192.168.1.1:5000/rootDesc.xml\r\n" +
            "\r\n"

    val ROUTER_ROOT_RESPONSE =
        "HTTP/1.1 200 OK\r\n" +
            "ST: upnp:rootdevice\r\n" +
            "USN: uuid:$ROUTER_UUID::upnp:rootdevice\r\n" +
            "LOCATION: http://192.168.1.1:5000/rootDesc.xml\r\n" +
            "\r\n"

    val TV_NOTIFY =
        "NOTIFY * HTTP/1.1\n" +
            "HOST: 239.255.255.250:1900\n" +
            "NT: urn:schemas-upnp-org:device:MediaRenderer:1\n" +
            "NTS: ssdp:alive\n" +
            "USN: uuid:AAAA-BBBB::urn:schemas-upnp-org:device:MediaRenderer:1\n" +
            "LOCATION: http://192.168.1.42:9197/dmr\n" +
            "\n"

    val PUBLIC_LOCATION_RESPONSE =
        "HTTP/1.1 200 OK\r\n" +
            "ST: upnp:rootdevice\r\n" +
            "USN: uuid:evil-1::upnp:rootdevice\r\n" +
            "LOCATION: http://203.0.113.7/desc.xml\r\n" +
            "\r\n"

    val ROUTER_DESCRIPTION =
        """
        <?xml version="1.0"?>
        <root xmlns="urn:schemas-upnp-org:device-1-0">
          <specVersion><major>1</major><minor>0</minor></specVersion>
          <device>
            <deviceType>urn:schemas-upnp-org:device:InternetGatewayDevice:1</deviceType>
            <friendlyName>Home Router &amp; Gateway</friendlyName>
            <manufacturer>ExampleCorp</manufacturer>
            <modelName>XR-500</modelName>
            <modelNumber>v2</modelNumber>
            <UDN>uuid:$ROUTER_UUID</UDN>
            <serviceList>
              <service>
                <serviceType>urn:schemas-upnp-org:service:Layer3Forwarding:1</serviceType>
                <serviceId>urn:upnp-org:serviceId:L3Forwarding1</serviceId>
              </service>
            </serviceList>
            <deviceList>
              <device>
                <deviceType>urn:schemas-upnp-org:device:WANDevice:1</deviceType>
                <deviceList>
                  <device>
                    <deviceType>urn:schemas-upnp-org:device:WANConnectionDevice:1</deviceType>
                    <serviceList>
                      <service>
                        <serviceType>urn:schemas-upnp-org:service:WANIPConnection:1</serviceType>
                        <serviceId>urn:upnp-org:serviceId:WANIPConn1</serviceId>
                      </service>
                    </serviceList>
                  </device>
                </deviceList>
              </device>
            </deviceList>
            <presentationURL>/</presentationURL>
          </device>
        </root>
        """.trimIndent()

    val RENDERER_DESCRIPTION =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <!-- comment before root -->
        <root xmlns="urn:schemas-upnp-org:device-1-0" xmlns:dlna="urn:schemas-dlna-org:device-1-0">
          <URLBase>http://192.168.1.42:9197/</URLBase>
          <device>
            <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
            <friendlyName><![CDATA[Living Room TV]]></friendlyName>
            <manufacturer>TV Maker</manufacturer>
            <modelName>UE55</modelName>
            <dlna:X_DLNADOC>DMR-1.50</dlna:X_DLNADOC>
            <serviceList>
              <service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType></service>
              <service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType></service>
              <service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType></service>
            </serviceList>
            <presentationURL>http://8.8.8.8/admin</presentationURL>
          </device>
        </root>
        """.trimIndent()

    val XXE_DESCRIPTION =
        """
        <?xml version="1.0"?>
        <!DOCTYPE root [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
        <root><device><friendlyName>&xxe;</friendlyName></device></root>
        """.trimIndent()

    fun httpResponse(
        body: String,
        extraHeaders: String = "",
    ): ByteArray =
        (
            "HTTP/1.1 200 OK\r\nContent-Type: text/xml; charset=\"utf-8\"\r\n" +
                "Content-Length: ${body.toByteArray().size}\r\n$extraHeaders\r\n$body"
        ).toByteArray()
}
