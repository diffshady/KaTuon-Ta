package com.katuonta.app.data.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/** Sends emails through EmailJS's free REST API. */
class EmailJsSender(
    private val serviceId: String,
    private val templateId: String,
    private val publicKey: String
) : EmailSender {

    override suspend fun send(to: String, subject: String, body: String): Result<Unit> {
        if (serviceId.isBlank() || templateId.isBlank() || publicKey.isBlank()) {
            return Result.failure(IllegalStateException("Email isn't set up yet (missing EmailJS keys)."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                connection.outputStream.use {
                    it.write(emailJsBody(serviceId, templateId, publicKey, to, subject, body).toByteArray())
                }
                if (connection.responseCode != 200) {
                    val reason = connection.errorStream?.bufferedReader()?.readText().orEmpty()
                    error("EmailJS ${connection.responseCode}: $reason")
                }
                connection.disconnect()
            }
        }
    }

    private companion object {
        const val ENDPOINT = "https://api.emailjs.com/api/v1.0/email/send"
    }
}

internal fun emailJsBody(
    serviceId: String,
    templateId: String,
    publicKey: String,
    to: String,
    subject: String,
    message: String
): String = buildJsonObject {
    put("service_id", serviceId)
    put("template_id", templateId)
    put("user_id", publicKey)
    put("template_params", buildJsonObject {
        put("to_email", to)
        put("subject", subject)
        put("message", message)
    })
}.toString()
