package com.studyflow.app.domain.manager

import java.security.MessageDigest

fun accountScope(uid: String?): String {
    if (uid == null) return "guest"
    require(uid.isNotBlank())
    return "user_" + MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        .joinToString("") { "%02x".format(it) }
}
