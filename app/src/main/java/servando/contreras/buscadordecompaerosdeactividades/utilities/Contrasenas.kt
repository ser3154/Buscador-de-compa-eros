package servando.contreras.buscadordecompaerosdeactividades.utilities

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Contrasenas {
    private const val ITERACIONES = 12_000
    private const val BITS = 256

    fun nuevaSal(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun huella(contrasena: String, sal: String): String {
        val spec = PBEKeySpec(contrasena.toCharArray(), Base64.decode(sal, Base64.NO_WRAP), ITERACIONES, BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun coincide(contrasena: String, sal: String, huellaGuardada: String): Boolean =
        MessageDigest.isEqual(huella(contrasena, sal).toByteArray(), huellaGuardada.toByteArray())
}
