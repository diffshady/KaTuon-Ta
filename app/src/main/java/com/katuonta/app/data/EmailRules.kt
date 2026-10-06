package com.katuonta.app.data

/**
 * Basic email sanity checks. This can't prove the inbox exists (that needs a confirmation email),
 * but it rejects malformed addresses and obvious typos of popular providers.
 */
object EmailRules {
    private val FORMAT = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,10}$")

    private val PROVIDERS = listOf(
        "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "live.com",
        "icloud.com", "ymail.com", "proton.me", "protonmail.com"
    )

    fun normalize(email: String): String = email.trim().lowercase()

    /** Null when the address looks valid; otherwise a message to show the user. */
    fun problem(email: String): String? {
        val e = normalize(email)
        if (e.isEmpty()) return "Enter your email."
        if (e.count { it == '@' } != 1) return "An email needs exactly one @, like name@gmail.com."
        val (local, domain) = e.split("@")
        if (local.isEmpty()) return "Add your name before the @."
        if (domain in PROVIDERS) return if (FORMAT.matches(e)) null else "That doesn't look like a valid email, e.g. name@gmail.com."
        // Extra letters after a known provider ("gmail.comabc"), checked first so the hint is specific.
        PROVIDERS.firstOrNull { domain.startsWith(it) }?.let { return "Did you mean $local@$it?" }
        if (!FORMAT.matches(e)) return "That doesn't look like a valid email, e.g. name@gmail.com."
        // A near-miss spelling of a popular provider ("gmial.com", "gmail.con").
        PROVIDERS.firstOrNull { isNearMiss(domain, it) }?.let { return "Did you mean $local@$it?" }
        return null
    }

    /** One wrong, missing, extra or swapped letter. */
    private fun isNearMiss(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        return editDistance(a, b) == 1 || (a.length == b.length && isSingleSwap(a, b))
    }

    private fun isSingleSwap(a: String, b: String): Boolean {
        val diff = a.indices.filter { a[it] != b[it] }
        return diff.size == 2 && diff[1] == diff[0] + 1 && a[diff[0]] == b[diff[1]] && a[diff[1]] == b[diff[0]]
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            dp[i][j] = minOf(
                dp[i - 1][j] + 1,
                dp[i][j - 1] + 1,
                dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
            )
        }
        return dp[a.length][b.length]
    }
}
