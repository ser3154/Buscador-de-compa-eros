package servando.contreras.buscadordecompaerosdeactividades.data

import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import java.time.LocalDate

data class NuevaCuenta(
    val nombreCompleto: String,
    val usuario: String,
    val genero: String,
    val correo: String,
    val fechaNacimiento: LocalDate,
    val contrasena: String
)

object CuentaDemo {
    const val CORREO = "lucia.martin@correo.com"
    const val CONTRASENA = "Coincide2026"

    val cuenta = NuevaCuenta(
        nombreCompleto = UserProfile.Sample.fullName,
        usuario = UserProfile.Sample.username,
        genero = "Mujer · ella",
        correo = CORREO,
        fechaNacimiento = LocalDate.of(2002, 5, 24),
        contrasena = CONTRASENA
    )
}
