package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.PlansClient
import com.qasimha.android.sdk.internal.PromoResolver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

class PlansClientTest {

    private class TinyServer {
        private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        private val routes = HashMap<String, Pair<Int, ByteArray>>()
        val seenKeys: MutableList<String?> = Collections.synchronizedList(ArrayList())
        val base: String get() = "http://127.0.0.1:${socket.localPort}"

        fun route(path: String, status: Int, body: ByteArray) {
            routes[path] = status to body
        }

        fun start() {
            Thread({ while (!socket.isClosed) accept() }, "tiny-server").apply { isDaemon = true }.start()
        }

        fun stop() = socket.close()

        private fun accept() {
            val client = try {
                socket.accept()
            } catch (e: IOException) {
                return
            }
            client.use { handle(it) }
        }

        private fun handle(client: Socket) {
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
            val requestLine = reader.readLine() ?: return
            var key: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("X-Public-Key:", ignoreCase = true)) key = line.substringAfter(':').trim()
            }
            seenKeys.add(key)
            val path = requestLine.split(' ').getOrNull(1) ?: "/"
            val out = client.getOutputStream()
            if (path == "/redirect") {
                write(out, 302, ByteArray(0), "Location: $base/ok\r\n")
                return
            }
            val (status, body) = routes[path] ?: (404 to ByteArray(0))
            write(out, status, body, "")
        }

        private fun write(out: OutputStream, status: Int, body: ByteArray, extraHeaders: String) {
            val head = "HTTP/1.1 $status Status\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n" +
                "Connection: close\r\n$extraHeaders\r\n"
            out.write(head.toByteArray(Charsets.ISO_8859_1))
            out.write(body)
            out.flush()
        }
    }

    private lateinit var server: TinyServer
    private lateinit var base: String

    private val body = """{"success":true,"data":{"currency":"SAR","minAmount":100,"maxAmount":20000,
        "plans":[{"instalments":4,"frequency":"monthly","instalmentAmount":300,"totalPayable":1200}]}}"""

    @Before
    fun start() {
        server = TinyServer()
        server.route("/ok", 200, body.toByteArray())
        server.route("/error", 500, body.toByteArray())
        server.route("/unauthorized", 401, """{"success":false}""".toByteArray())
        server.route("/html", 200, "<html>".toByteArray())
        server.route("/huge", 200, ByteArray(70 * 1024) { ' '.code.toByte() })
        server.start()
        base = server.base
    }

    @After
    fun stop() {
        server.stop()
    }

    @Test
    fun successfulResponseRendersAPlan() {
        val line = PromoResolver.resolve(PlansClient.get("$base/ok", "pk_test_abc"), 1200.0, "en")
        assertNotNull(line)
        assertEquals("300", line!!.digits)
        assertEquals(listOf("pk_test_abc"), server.seenKeys)
    }

    @Test
    fun anyFailureRendersNothing() {
        assertNull(PlansClient.get("$base/error", "pk_test_abc"))
        assertNull(PlansClient.get("$base/unauthorized", "pk_test_abc"))
        assertNull(PlansClient.get("$base/missing", "pk_test_abc"))
        assertNull(PlansClient.get("$base/redirect", "pk_test_abc"))
        assertNull(PlansClient.get("$base/huge", "pk_test_abc"))
        assertNull(PromoResolver.resolve(PlansClient.get("$base/html", "pk_test_abc"), 1200.0, "ar"))
        assertNull(PlansClient.get("http://127.0.0.1:1/ok", "pk_test_abc"))
        assertNull(PlansClient.get("not a url", "pk_test_abc"))
    }
}
