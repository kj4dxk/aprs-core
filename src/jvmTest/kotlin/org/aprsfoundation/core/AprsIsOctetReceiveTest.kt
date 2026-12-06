package org.aprsfoundation.core

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class AprsIsOctetReceiveTest {
    @Test fun mixedEncodingsAndOversizedLineDoNotInterruptReception() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val done = CountDownLatch(1)
            val peer = thread(isDaemon = true) {
                server.accept().use { socket ->
                    val output = socket.getOutputStream()
                    output.write("# loopback\r\n".toByteArray())
                    socket.getInputStream().bufferedReader().readLine()
                    output.write("# logresp N0CALL unverified, server TEST\r\n".toByteArray())
                    output.write("N1CALL>SUSUR1:`CF\"l#![/caf\u00e9\r\n".toByteArray(Charsets.ISO_8859_1))
                    output.write(("x".repeat(4096) + "\r\n").toByteArray())
                    output.write("N2CALL>APRS:!4903.50N/07201.75W>无线\r\n".toByteArray())
                    output.flush()
                    done.await(10, TimeUnit.SECONDS)
                }
            }
            val client = AprsIsClient()
            try {
                client.start(AprsIsConfig("N0CALL", host="127.0.0.1", port=server.localPort, latitude=0.0, longitude=0.0))
                val stations = withTimeout(10000) { client.stations.first { it.size == 2 } }.associateBy { it.callsign }
                assertEquals(35.5868333333, stations.getValue("N1CALL").latitude, 1e-8)
                assertEquals("café", stations.getValue("N1CALL").comment)
                assertEquals("无线", stations.getValue("N2CALL").comment)
                assertFalse(client.canSend())
            } finally {
                done.countDown()
                client.stop()
                peer.join(2000)
            }
        }
    }
}
