package com.rudnam.app.feature.wakeping.email

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class GmailSmtpSender {

    suspend fun sendSelfEmail(
        gmailAddress: String,
        appPassword: String,
        subject: String,
        body: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanAddress = gmailAddress.trim()
            val cleanPassword = appPassword.replace("\\s+".toRegex(), "")
            require(cleanAddress.isNotBlank()) { "Gmail address is required." }
            require(cleanPassword.isNotBlank()) { "Gmail App Password is required." }

            val props = Properties().apply {
                put("mail.smtp.host", SMTP_HOST)
                put("mail.smtp.port", SMTP_PORT)
                put("mail.smtp.auth", "true")
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "true")
                put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3")
                put("mail.smtp.connectiontimeout", TIMEOUT_MS)
                put("mail.smtp.timeout", TIMEOUT_MS)
                put("mail.smtp.writetimeout", TIMEOUT_MS)
            }

            val session = Session.getInstance(
                props,
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(cleanAddress, cleanPassword)
                    }
                }
            )

            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(cleanAddress))
                setRecipient(Message.RecipientType.TO, InternetAddress(cleanAddress))
                setSubject(subject)
                setText(body)
            }

            Transport.send(message)
        }
    }

    companion object {
        private const val SMTP_HOST = "smtp.gmail.com"
        private const val SMTP_PORT = "587"
        private const val TIMEOUT_MS = "15000"
    }
}
