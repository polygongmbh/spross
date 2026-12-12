package net.spross.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File
import org.slf4j.LoggerFactory

/**
 * `DATA_DIR` holds the accounts (default `/data`), `PORT` is where it listens (default 8080);
 * the mail settings are [Mailer.fromEnv]'s.
 */
fun main() {
    val store = AccountStore(File(System.getenv("DATA_DIR") ?: "/data"))
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val mailer = Mailer.fromEnv(System.getenv(), LoggerFactory.getLogger("net.spross.server.Mailer"))
    embeddedServer(CIO, port = port) { syncServer(store, Limits(), mailer) }.start(wait = true)
}
