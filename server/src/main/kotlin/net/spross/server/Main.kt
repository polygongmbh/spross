package net.spross.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File

/** `DATA_DIR` holds the documents (default `/data`), `PORT` is where it listens (default 8080). */
fun main() {
    val store = DocumentStore(File(System.getenv("DATA_DIR") ?: "/data"))
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(CIO, port = port) { syncServer(store, Limits()) }.start(wait = true)
}
