package com.katuonta.app.auth

import com.katuonta.app.data.auth.PasswordRules
import org.junit.Assert.*
import org.junit.Test

class PasswordRulesTest {
    @Test fun short_password_mentions_minimum() {
        assertTrue(PasswordRules.problem("abc1234", "old")!!.contains("8"))
    }

    @Test fun same_as_old_is_rejected() {
        assertTrue(PasswordRules.problem("password99", "password99")!!.contains("different"))
    }

    @Test fun valid_password_is_null() {
        assertNull(PasswordRules.problem("newpass99", "old"))
    }
}
