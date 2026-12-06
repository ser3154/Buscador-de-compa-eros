package servando.contreras.buscadordecompaerosdeactividades.utilities

import java.security.MessageDigest

object PasswordHasher {
    fun hash(password: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray())
            .joinToString("") { "%02x".format(it) }
}