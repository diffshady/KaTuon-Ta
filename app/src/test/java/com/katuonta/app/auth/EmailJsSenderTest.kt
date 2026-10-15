package com.katuonta.app.auth

import com.katuonta.app.data.auth.emailJsBody
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class EmailJsSenderTest {
    @Test
    fun emailJsBody_contains_all_params() {
        val body = emailJsBody("svc", "tpl", "pub", "a@gmail.com", "Hi \"there\"", "Line1\nCode 123456")
        val root = Json.parseToJsonElement(body).jsonObject
        assertEquals("svc", root["service_id"]!!.jsonPrimitive.content)
        assertEquals("tpl", root["template_id"]!!.jsonPrimitive.content)
        assertEquals("pub", root["user_id"]!!.jsonPrimitive.content)
        val params = root["template_params"]!!.jsonObject
        assertEquals("a@gmail.com", params["to_email"]!!.jsonPrimitive.content)
        assertEquals("Hi \"there\"", params["subject"]!!.jsonPrimitive.content)
        assertEquals("Line1\nCode 123456", params["message"]!!.jsonPrimitive.content)
    }
}
