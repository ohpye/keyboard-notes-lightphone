package app.clicksnotes

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EmailSettings(
    val address: String = "",      // your email, also used as the login
    val password: String = "",     // an app password, not your normal password
    val sendTo: String = "",       // where notes go
    val server: String = "",
    val port: Int = 465,
) {
    val isComplete: Boolean
        get() = address.contains("@") && password.isNotBlank() && sendTo.contains("@") &&
            server.isNotBlank() && port > 0
}

/** Email settings live in the tool's private storage, readable only by this tool. */
object EmailSettingsStore {
    private val json = Json { ignoreUnknownKeys = true }
    private var file: File? = null

    @Synchronized
    fun init(filesDir: File) {
        if (file == null) file = File(filesDir, "email.json")
    }

    @Synchronized
    fun load(): EmailSettings {
        val f = file ?: return EmailSettings()
        return runCatching {
            if (f.exists()) json.decodeFromString(EmailSettings.serializer(), f.readText())
            else EmailSettings()
        }.getOrDefault(EmailSettings())
    }

    @Synchronized
    fun save(settings: EmailSettings) {
        file?.writeText(json.encodeToString(EmailSettings.serializer(), settings))
    }

    /** Fills in the outgoing server for common providers. */
    fun guessServer(address: String): Pair<String, Int>? =
        when (address.substringAfter("@", "").lowercase().trim()) {
            "gmail.com", "googlemail.com" -> "smtp.gmail.com" to 465
            "icloud.com", "me.com", "mac.com" -> "smtp.mail.me.com" to 587
            "yahoo.com" -> "smtp.mail.yahoo.com" to 465
            "outlook.com", "hotmail.com", "live.com" -> "smtp-mail.outlook.com" to 587
            "fastmail.com" -> "smtp.fastmail.com" to 465
            else -> null
        }
}

class MailException(message: String) : Exception(message)

/**
 * A small SMTP client: implicit TLS on port 465, STARTTLS on any other port, AUTH LOGIN.
 * The server's certificate and hostname are always checked.
 */
object Mailer {
    private const val TIMEOUT_MS = 20_000

    suspend fun send(s: EmailSettings, subject: String, body: String) = withContext(Dispatchers.IO) {
        val tls = SSLSocketFactory.getDefault() as SSLSocketFactory
        var socket: Socket = if (s.port == 465) {
            (tls.createSocket() as SSLSocket).also {
                it.connect(InetSocketAddress(s.server, s.port), TIMEOUT_MS)
                secure(it)
            }
        } else {
            Socket().also { it.connect(InetSocketAddress(s.server, s.port), TIMEOUT_MS) }
        }
        socket.soTimeout = TIMEOUT_MS

        try {
            var conn = Conn(socket)
            conn.expect(220)
            conn.cmd("EHLO lightphone", 250)

            if (socket !is SSLSocket) {
                conn.cmd("STARTTLS", 220)
                val upgraded = tls.createSocket(socket, s.server, s.port, true) as SSLSocket
                secure(upgraded)
                socket = upgraded
                conn = Conn(socket)
                conn.cmd("EHLO lightphone", 250)
            }

            conn.cmd("AUTH LOGIN", 334)
            conn.cmd(b64(s.address), 334)
            conn.cmd(b64(s.password), 235, hideFromErrors = true)
            conn.cmd("MAIL FROM:<${s.address.trim()}>", 250)
            conn.cmd("RCPT TO:<${s.sendTo.trim()}>", 250, 251)
            conn.cmd("DATA", 354)
            conn.raw(message(s, subject, body))
            conn.cmd(".", 250)
            runCatching { conn.cmd("QUIT", 221) }
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun secure(socket: SSLSocket) {
        // turn on hostname checking, which raw SSL sockets don't do by default
        socket.sslParameters = socket.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
        socket.startHandshake()
    }

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.trim().toByteArray(Charsets.UTF_8))

    private fun message(s: EmailSettings, subject: String, body: String): String {
        val date = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(Date())
        val domain = s.address.substringAfter("@").trim()
        // base64 body: safe for any character, and no line can be a lone "."
        val encodedBody = Base64.getMimeEncoder(76, "\r\n".toByteArray())
            .encodeToString(body.replace("\r\n", "\n").replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
        return buildString {
            append("From: <${s.address.trim()}>\r\n")
            append("To: <${s.sendTo.trim()}>\r\n")
            append("Subject: =?UTF-8?B?${b64(subject)}?=\r\n")
            append("Date: $date\r\n")
            append("Message-ID: <${UUID.randomUUID()}@$domain>\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(encodedBody)
            append("\r\n")
        }
    }

    private class Conn(socket: Socket) {
        private val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        private val out: OutputStream = socket.getOutputStream()

        fun raw(text: String) {
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
        }

        /** Reads one (possibly multi-line) reply. */
        private fun reply(): Pair<Int, String> {
            val lines = mutableListOf<String>()
            while (true) {
                val line = reader.readLine() ?: throw MailException("The mail server closed the connection.")
                lines += line
                if (line.length < 4 || line[3] != '-') break
            }
            val code = lines.last().take(3).toIntOrNull() ?: 0
            return code to lines.joinToString(" ") { it.drop(4) }
        }

        fun expect(vararg ok: Int) {
            val (code, text) = reply()
            if (code !in ok) throw MailException(explain(code, text))
        }

        fun cmd(line: String, vararg ok: Int, hideFromErrors: Boolean = false) {
            raw("$line\r\n")
            val (code, text) = reply()
            if (code !in ok) throw MailException(explain(code, if (hideFromErrors) "" else text))
        }

        private fun explain(code: Int, text: String) = when (code) {
            535, 534 -> "The email or app password was rejected."
            else -> "Mail server said $code ${text.take(120)}".trim()
        }
    }
}
