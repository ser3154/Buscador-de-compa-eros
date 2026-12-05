package servando.contreras.buscadordecompaerosdeactividades.domain.model

data class AuthUser(
    val id: Int,
    val fullName: String,
    val nickname: String,
    val gender: String,
    val email: String,
    val birthDate: String,
    val photoUri: String?
)

data class AuthRegistration(
    val fullName: String,
    val nickname: String,
    val gender: String,
    val email: String,
    val birthDate: String,
    val password: String,
    val photoUri: String?
)

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val message: String) : AuthResult<Nothing>
}