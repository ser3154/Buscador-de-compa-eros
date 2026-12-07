package servando.contreras.buscadordecompaerosdeactividades.data

import java.time.LocalDate

data class NuevaCuenta(
    val nombreCompleto: String,
    val usuario: String,
    val genero: String,
    val correo: String,
    val fechaNacimiento: LocalDate,
    val contrasena: String
)