package com.katuonta.app.data

/** What a study hub owner fills in to register. Checked field by field so the form can point at each problem. */
data class OwnerApplication(
    val ownerName: String = "",
    val email: String = "",
    val mobile: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val placeName: String = "",
    val type: String = "",
    val address: String = "",
    val neighborhood: String = "",
    /** Map pin dropped by the owner; required so approved places show on the map. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    val permitNumber: String = "",
    val permitPhoto: String? = null,
    val agreed: Boolean = false
) {
    enum class Field { OWNER, EMAIL, MOBILE, PASSWORD, CONFIRM, PLACE, TYPE, ADDRESS, LOCATION, PERMIT, PERMIT_PHOTO, AGREE }

    /** Problems with the account step. */
    fun accountProblems(takenEmails: List<String> = emptyList()): List<Pair<Field, String>> = buildList {
        if (ownerName.trim().length < 2) add(Field.OWNER to "Enter the owner's full name.")
        (EmailRules.problem(email) ?: if (takenEmails.any { it.equals(EmailRules.normalize(email), true) }) "An account with this email already exists." else null)
            ?.let { add(Field.EMAIL to it) }
        if (!MOBILE.matches(mobile)) add(Field.MOBILE to "Use an 11-digit mobile number starting with 09.")
        passwordProblem(password)?.let { add(Field.PASSWORD to it) }
        if (confirmPassword != password) add(Field.CONFIRM to "Passwords don't match.")
    }

    /** Problems with the business step. */
    fun businessProblems(): List<Pair<Field, String>> = buildList {
        if (placeName.trim().length < 3) add(Field.PLACE to "Enter your study hub's name.")
        if (type.isBlank()) add(Field.TYPE to "Pick what kind of place it is.")
        if (address.trim().length < 8) add(Field.ADDRESS to "Enter the full street address.")
        if (latitude == null || longitude == null) add(Field.LOCATION to "Drop a pin on your study hub's location.")
        else if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) add(Field.LOCATION to "That map location isn't valid. Set it again.")
    }

    /** Problems with the verification step. */
    fun verificationProblems(): List<Pair<Field, String>> = buildList {
        permitProblem(permitNumber)?.let { add(Field.PERMIT to it) }
        if (permitPhoto == null) add(Field.PERMIT_PHOTO to "Add a photo of your business permit.")
        if (!agreed) add(Field.AGREE to "Agree to the listing terms to continue.")
    }

    /** Every problem, in form order. [takenEmails] are emails that already have accounts. */
    fun problems(takenEmails: List<String> = emptyList()) =
        accountProblems(takenEmails) + businessProblems() + verificationProblems().filter { it.first != Field.AGREE }

    companion object {
        private val MOBILE = Regex("09\\d{9}")
        private val PERMIT = Regex("[A-Za-z0-9][A-Za-z0-9-/ ]{4,29}")

        /** Owner passwords: at least 8 characters with a letter and a number. */
        fun passwordProblem(password: String): String? = when {
            password.length < 8 -> "Use at least 8 characters."
            password.none(Char::isDigit) || password.none(Char::isLetter) -> "Use letters and at least one number."
            else -> null
        }

        /** Mayor's/business permit or DTI/SEC number: 5–30 letters, digits, dashes or slashes. */
        fun permitProblem(permit: String): String? =
            if (PERMIT.matches(permit.trim())) null else "Enter your business permit or DTI/SEC number (at least 5 characters)."
    }
}
