package com.katuonta.app.auth

import com.katuonta.app.data.auth.OtpManager
import com.katuonta.app.data.auth.OtpResult
import org.junit.Assert.*
import org.junit.Test

class OtpManagerTest {
    private var time = 1_000_000L
    private fun manager(code: Int = 123456) = OtpManager(now = { time }, nextCode = { code })

    @Test fun issue_pads_code_to_six_digits() {
        val (code, _) = manager(42).issue("u1")
        assertEquals("000042", code)
    }

    @Test fun record_stores_hash_not_code() {
        val (code, record) = manager().issue("u1")
        assertNotEquals(code, record.hash)
        assertFalse(record.hash.contains(code))
    }

    @Test fun verify_correct_code_is_Ok() {
        val m = manager()
        val (code, record) = m.issue("u1")
        assertEquals(OtpResult.Ok, m.verify("u1", record, code))
    }

    @Test fun verify_after_10_minutes_is_Expired() {
        val m = manager()
        val (code, record) = m.issue("u1")
        time += 10 * 60_000L + 1
        assertEquals(OtpResult.Expired, m.verify("u1", record, code))
    }

    @Test fun fifth_wrong_attempt_locks() {
        val m = manager()
        var (code, record) = m.issue("u1")
        val left = mutableListOf<Int>()
        repeat(4) {
            val r = m.verify("u1", record, "000000") as OtpResult.Wrong
            left += r.attemptsLeft
            record = r.record
        }
        assertEquals(listOf(4, 3, 2, 1), left)
        val fifth = m.verify("u1", record, "000000") as OtpResult.Wrong
        record = fifth.record
        assertEquals(OtpResult.Locked, m.verify("u1", record, "000000"))
        assertEquals(OtpResult.Locked, m.verify("u1", record, code))
    }

    @Test fun canResend_false_within_60s_true_after() {
        val m = manager()
        val (_, record) = m.issue("u1")
        assertFalse(m.canResend(record))
        time += 60_000L
        assertTrue(m.canResend(record))
    }

    @Test fun canResend_true_when_record_null() {
        assertTrue(manager().canResend(null))
    }
}
