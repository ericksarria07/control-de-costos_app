package com.ericksv.gastos.data

import com.ericksv.gastos.domain.RemoteCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

/** Motivo por el que no se pudo guardar. [WAITING] se resuelve solo; los demás necesitan a la persona. */
enum class CopyProblem { WAITING, SIGN_IN, FULL, SETUP, OTHER }

class AccountException(val problem: CopyProblem) : Exception(problem.name)

/** Acceso temporal a la cuenta. */
interface Access {
    /** Lanza [AccountException] si Google necesita que la persona confirme. */
    suspend fun token(): String
    suspend fun expired(token: String)
}

/** Copias en la carpeta privada de la app en Google Drive. La app no puede ver ningún otro archivo. */
class DriveCopies(private val access: Access, private val base: String = GOOGLE) {
    suspend fun account(): String =
        json.decodeFromString<About>(call("GET", "/drive/v3/about?fields=user(emailAddress)").decodeToString()).user.emailAddress

    suspend fun list(): List<RemoteCopy> {
        val fields = URLEncoder.encode("files($FIELDS)", "UTF-8")
        val body = call("GET", "/drive/v3/files?spaces=appDataFolder&pageSize=1000&orderBy=createdTime%20desc&fields=$fields")
        return json.decodeFromString<Files>(body.decodeToString()).files.map { it.toCopy() }
    }

    suspend fun download(id: String): String = call("GET", "/drive/v3/files/$id?alt=media").decodeToString()

    suspend fun delete(id: String) { call("DELETE", "/drive/v3/files/$id") }

    /** Solo termina bien si Drive confirma que recibió exactamente el mismo contenido. */
    suspend fun upload(text: String, day: String, session: String, hash: String): RemoteCopy {
        val content = text.toByteArray()
        val metadata = json.encodeToString(
            NewFile.serializer(),
            NewFile("gastos-copia-$day.json", listOf("appDataFolder"), mapOf("day" to day, "session" to session, "hash" to hash)),
        )
        val mark = "copia-${UUID.randomUUID()}"
        val body = "--$mark\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n--$mark\r\nContent-Type: application/json\r\n\r\n"
            .toByteArray() + content + "\r\n--$mark--\r\n".toByteArray()
        val fields = URLEncoder.encode(FIELDS, "UTF-8")
        val answer = call(
            "POST", "/upload/drive/v3/files?uploadType=multipart&fields=$fields", body, "multipart/related; boundary=$mark",
        )
        val file = json.decodeFromString<DriveFile>(answer.decodeToString())
        if (file.md5Checksum != digest("MD5", content)) {
            delete(file.id)
            throw IOException("La copia llegó incompleta")
        }
        return file.toCopy()
    }

    private suspend fun call(method: String, path: String, body: ByteArray? = null, type: String? = null): ByteArray {
        val token = access.token()
        return try {
            request(method, path, body, type, token)
        } catch (_: ExpiredException) {
            access.expired(token)
            try {
                request(method, path, body, type, access.token())
            } catch (_: ExpiredException) {
                throw AccountException(CopyProblem.SIGN_IN)
            }
        }
    }

    private suspend fun request(method: String, path: String, body: ByteArray?, type: String?, token: String): ByteArray =
        withContext(Dispatchers.IO) {
            val connection = URL(base + path).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", type)
                    connection.setFixedLengthStreamingMode(body.size)
                    connection.outputStream.use { it.write(body) }
                }
                val code = connection.responseCode
                if (code in 200..299) return@withContext connection.inputStream?.use { it.readBytes() } ?: ByteArray(0)
                val error = connection.errorStream?.use { it.readBytes().decodeToString() }.orEmpty()
                throw when {
                    code == 401 -> ExpiredException()
                    "storageQuotaExceeded" in error -> AccountException(CopyProblem.FULL)
                    "accessNotConfigured" in error || "SERVICE_DISABLED" in error -> AccountException(CopyProblem.SETUP)
                    code == 403 && "insufficient" in error.lowercase() -> AccountException(CopyProblem.SIGN_IN)
                    // Límites de uso y fallos del servidor: se reintenta más tarde.
                    code == 403 || code == 429 || code >= 500 -> IOException("HTTP $code")
                    else -> AccountException(CopyProblem.OTHER)
                }
            } finally {
                connection.disconnect()
            }
        }

    private class ExpiredException : Exception()

    @Serializable private data class About(val user: User)
    @Serializable private data class User(val emailAddress: String)
    @Serializable private data class Files(val files: List<DriveFile> = emptyList())
    @Serializable private data class NewFile(val name: String, val parents: List<String>, val appProperties: Map<String, String>)
    @Serializable private data class DriveFile(
        val id: String, val createdTime: String, val md5Checksum: String = "", val appProperties: Map<String, String> = emptyMap(),
    ) {
        fun toCopy() = RemoteCopy(
            id, createdTime, appProperties["day"] ?: createdTime.take(10),
            appProperties["session"].orEmpty(), appProperties["hash"].orEmpty(),
        )
    }

    companion object {
        const val GOOGLE = "https://www.googleapis.com"
        private const val FIELDS = "id,createdTime,md5Checksum,appProperties"
        private const val TIMEOUT_MS = 20_000
        private val json = Json { ignoreUnknownKeys = true }

        fun digest(algorithm: String, content: ByteArray): String =
            MessageDigest.getInstance(algorithm).digest(content).joinToString("") { "%02x".format(it) }
    }
}
