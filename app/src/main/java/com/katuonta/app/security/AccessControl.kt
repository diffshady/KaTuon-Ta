package com.katuonta.app.security

import com.katuonta.app.data.ForbiddenActionException
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole

object AccessControl {
    fun requireEnabled(actor: UserAccount) {
        if (!actor.enabled) {
            throw ForbiddenActionException("This account has been disabled.")
        }
    }

    fun requireSuperAdmin(actor: UserAccount) {
        requireEnabled(actor)
        if (actor.role != UserRole.SUPER_ADMIN) {
            throw ForbiddenActionException("Only the Super Admin can perform this action.")
        }
    }

    fun requireShopScope(actor: UserAccount, studyPlaceId: String) {
        requireEnabled(actor)
        when (actor.role) {
            UserRole.SUPER_ADMIN -> Unit
            UserRole.SHOP_ADMIN -> {
                val boundId = actor.studyPlaceId
                if (boundId.isNullOrBlank() || boundId != studyPlaceId) {
                    throw ForbiddenActionException(
                        "Shop Admin accounts can only manage their own study place."
                    )
                }
            }
            UserRole.STUDENT -> {
                throw ForbiddenActionException("Students cannot manage study places.")
            }
        }
    }

    fun canViewPlaceAsStudent(statusApproved: Boolean): Boolean = statusApproved
}
