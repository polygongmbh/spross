package net.spross.server

import jakarta.mail.Message
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.MimeMessage
import java.util.Properties
import io.ktor.util.logging.Logger

/** Sends the one mail the server sends: a sign-in code. Blocking; throws where the mail did not go out. */
fun interface Mailer {
    fun send(to: String, subject: String, text: String)

    companion object {
        /**
         * SMTP where `SMTP_HOST` is set (`SMTP_PORT` default 587 with STARTTLS, 465 for TLS throughout;
         * `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM`), otherwise the dev mode: every mail goes to [log].
         */
        fun fromEnv(env: Map<String, String>, log: Logger): Mailer {
            val host = env["SMTP_HOST"]?.takeIf { it.isNotBlank() }
                ?: return Mailer { to, subject, _ -> log.warn("dev mode, no SMTP_HOST — mail to $to: $subject") }
                    .also { log.warn("no SMTP_HOST: sign-in codes are written to this log, not mailed") }
            return SmtpMailer(
                host = host,
                port = env["SMTP_PORT"]?.toIntOrNull() ?: 587,
                user = env["SMTP_USER"],
                password = env["SMTP_PASSWORD"],
                sender = env["SMTP_FROM"] ?: env["SMTP_USER"] ?: error("SMTP_FROM is needed with SMTP_HOST"),
            )
        }
    }
}

class SmtpMailer(host: String, port: Int, private val user: String?, private val password: String?, private val sender: String) : Mailer {
    private val session: Session = Session.getInstance(
        Properties().apply {
            put("mail.smtp.host", host)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.auth", (user != null).toString())
            put("mail.smtp.connectiontimeout", "10000")
            put("mail.smtp.timeout", "10000")
            put("mail.smtp.writetimeout", "10000")
            if (port == 465) put("mail.smtp.ssl.enable", "true")
            else put("mail.smtp.starttls.required", "true")
        },
    )

    override fun send(to: String, subject: String, text: String) {
        val message = MimeMessage(session).apply {
            setFrom(sender)
            setRecipients(Message.RecipientType.TO, to)
            setSubject(subject, "UTF-8")
            setText(text, "UTF-8")
        }
        if (user != null) Transport.send(message, user, password) else Transport.send(message)
    }
}

/** The sign-in mail's words: German where the app asked in German, English otherwise. */
object SignInMail {
    fun subject(code: String, language: String?): String =
        if (language == "de") "Dein Spross-Anmeldecode: $code" else "Your Spross sign-in code: $code"

    fun text(code: String, language: String?, minutes: Long): String = if (language == "de") {
        """
        |$code ist dein Code, um dich in Spross anzumelden. Er gilt $minutes Minuten.
        |
        |Wenn du keinen Code angefordert hast, kannst du diese Mail einfach löschen.
        """.trimMargin()
    } else {
        """
        |$code is your code to sign in to Spross. It works for $minutes minutes.
        |
        |If you did not ask for a code, you can simply delete this mail.
        """.trimMargin()
    }
}
