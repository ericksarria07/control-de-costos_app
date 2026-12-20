package com.ericksv.gastos

import com.ericksv.gastos.data.DriveCopies
import java.net.ServerSocket
import java.net.Socket
import java.time.Instant
import kotlin.concurrent.thread

/** Drive de mentira, en un puerto de esta máquina. Guarda los archivos en memoria. */
class FakeDrive : AutoCloseable {
    class File(val id: String, val created: Instant, val properties: String, var content: ByteArray)

    val files = mutableListOf<File>()
    val tokens = mutableSetOf("bueno")
    /** Respuesta de error para las subidas: código y motivo. */
    var failUpload: Pair<Int, String>? = null
    var cutUpload = false
    private var clock = Instant.parse("2026-12-20T12:00:00Z")
    private var next = 1
    private val server = ServerSocket(0)
    val base = "http://localhost:${server.localPort}"

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) runCatching { server.accept() }.getOrNull()?.use { runCatching { answer(it) } }
        }
    }

    override fun close() = server.close()

    private fun answer(socket: Socket) {
        val input = socket.getInputStream().buffered()
        fun line() = buildString { while (true) { val c = input.read(); if (c < 0 || c == 10) break; if (c != 13) append(c.toChar()) } }
        val (method, path) = line().split(" ")
        val headers = generateSequence { line().ifEmpty { null } }.associate { it.substringBefore(": ").lowercase() to it.substringAfter(": ") }
        val body = input.readNBytes(headers["content-length"]?.toInt() ?: 0)
        val id = path.substringAfter("/files/", "").substringBefore("?")
        val (code, result) = when {
            headers["authorization"]?.removePrefix("Bearer ") !in tokens -> 401 to error("authError")
            path.startsWith("/drive/v3/about") -> 200 to """{"user":{"emailAddress":"prueba@example.com"}}""".toByteArray()
            method == "POST" -> failUpload?.let { it.first to error(it.second) } ?: (200 to save(body, headers.getValue("content-type")))
            method == "DELETE" -> { files.removeAll { it.id == id }; 204 to ByteArray(0) }
            id.isNotEmpty() -> files.firstOrNull { it.id == id }?.let { 200 to it.content } ?: (404 to error("notFound"))
            else -> 200 to files.joinToString(",", """{"files":[""", "]}") { describe(it) }.toByteArray()
        }
        val length = if (code == 204) "" else "Content-Length: ${result.size}\r\n"
        socket.getOutputStream().apply { write("HTTP/1.1 $code X\r\n${length}Connection: close\r\n\r\n".toByteArray() + result); flush() }
    }

    private fun save(body: ByteArray, type: String): ByteArray {
        val parts = body.decodeToString().split("--" + type.substringAfter("boundary="))
        val properties = Regex(""""appProperties":(\{[^}]*\})""").find(parts[1])!!.groupValues[1]
        check("appDataFolder" in parts[1])
        val content = parts[2].substringAfter("\r\n\r\n").removeSuffix("\r\n").let { if (cutUpload) it.dropLast(5) else it }
        clock = clock.plusSeconds(60)
        return describe(File("f${next++}", clock, properties, content.toByteArray()).also { files += it }).toByteArray()
    }

    private fun describe(file: File) = """{"id":"${file.id}","createdTime":"${file.created}","otro":1,
        "md5Checksum":"${DriveCopies.digest("MD5", file.content)}","appProperties":${file.properties}}"""

    private fun error(reason: String) = """{"error":{"errors":[{"reason":"$reason"}]}}""".toByteArray()
}
