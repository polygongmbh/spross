package net.spross.kern.sync

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/**
 * [SyncTransport] over `HttpURLConnection`, which Android and the JVM both carry:
 * the Android app's transport, and the one the server's tests and the live check drive.
 */
class UrlConnectionTransport(private val timeoutMillis: Int = 15_000) : SyncTransport {
    override fun send(request: SyncRequest): SyncResponse? = try {
        val connection = URI(request.url).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = request.method
        connection.connectTimeout = timeoutMillis
        connection.readTimeout = timeoutMillis
        connection.useCaches = false
        request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        request.body?.let { body ->
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
        }
        val status = connection.responseCode
        val stream = if (status >= 400) connection.errorStream else connection.inputStream
        val body = stream?.use { it.readBytes() } ?: ByteArray(0)
        SyncResponse(status, connection.getHeaderField("ETag"), body).also { connection.disconnect() }
    } catch (e: IOException) {
        null
    }
}
