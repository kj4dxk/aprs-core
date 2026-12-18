package org.aprsfoundation.core

import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.*
import kotlin.test.*

class SharedArtworkTest {
    private fun resource(name:String)=checkNotNull(javaClass.getResourceAsStream("/aprs-symbols/$name")){"Missing shared artwork: $name"}.use {it.readBytes()}
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    @Test fun completeTablesAndNativeDerivativesMatchTheirManifest() {
        val manifest=Json.parseToJsonElement(resource("manifest.json").decodeToString()).jsonObject
        val symbols=manifest.getValue("symbols").jsonObject
        assertEquals(188,symbols.size)
        val xml=DocumentBuilderFactory.newInstance().apply {isNamespaceAware=true;setFeature("http://apache.org/xml/features/disallow-doctype-decl",true)}.newDocumentBuilder()
        for(table in listOf("primary","alternate"))for(code in 33..126) {
            val name="$table/${code.toString(16)}.svg"
            val svg=resource(name).decodeToString().replace("\r\n","\n").encodeToByteArray()
            val png=resource("png/"+name.replace(".svg",".png"))
            val expected=symbols.getValue(name).jsonObject
            assertEquals(expected.getValue("svg_sha256").jsonPrimitive.content,sha(svg),name)
            assertEquals(expected.getValue("png_sha256").jsonPrimitive.content,sha(png),name)
            val doc=xml.parse(svg.inputStream())
            assertEquals("svg",doc.documentElement.localName,name)
            assertEquals(0,doc.getElementsByTagName("text").length,"Artwork must not depend on platform fonts: $name")
            assertContentEquals(byteArrayOf(-119,80,78,71,13,10,26,10),png.copyOfRange(0,8),name)
            val size=ByteBuffer.wrap(png,16,8)
            assertEquals(96,size.int,name);assertEquals(96,size.int,name)
        }
    }
}
