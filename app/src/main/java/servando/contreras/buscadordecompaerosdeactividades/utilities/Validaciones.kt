package servando.contreras.buscadordecompaerosdeactividades.utilities

import android.util.Patterns
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period

object Filtro {
    fun nombre(texto: String) = texto.filter { it.isLetter() || it == ' ' || it in "-'." }.take(50)

    fun usuario(texto: String) = texto.lowercase()
        .filter { it in 'a'..'z' || it in '0'..'9' || it in "._" }
        .take(30)

    fun correo(texto: String) = texto.filterNot { it.isWhitespace() }.take(60)

    fun contrasena(texto: String) = texto.filterNot { it.isWhitespace() }.take(64)

    fun lugar(texto: String, maximo: Int = 60) =
        texto.filter { it.isLetterOrDigit() || it == ' ' || it in ",.-'#" }.take(maximo)

    fun pronombres(texto: String) = texto.filter { it.isLetter() || it == ' ' || it in "·/-" }.take(30)

    fun soloDigitos(texto: String, maximo: Int) = texto.filter { it.isDigit() }.take(maximo)

    fun textoLibre(texto: String, maximo: Int) = texto.take(maximo)
}

object Validar {
    const val EDAD_MINIMA = 18

    fun requerido(texto: String, campo: String) = if (texto.isBlank()) "Escribe $campo." else null

    fun nombre(texto: String) = when {
        texto.isBlank() -> "Escribe tu nombre."
        texto.trim().length < 2 -> "El nombre es demasiado corto."
        else -> null
    }

    fun usuario(texto: String) = when {
        texto.isBlank() -> "Escribe un nombre de usuario."
        texto.length < 3 -> "Usa al menos 3 caracteres."
        else -> null
    }

    fun correo(texto: String) = when {
        texto.isBlank() -> "Escribe tu correo."
        !Patterns.EMAIL_ADDRESS.matcher(texto).matches() -> "Escribe un correo válido, como nombre@correo.com."
        else -> null
    }

    fun contrasenaNueva(texto: String) = when {
        texto.length < 8 -> "Usa al menos 8 caracteres."
        texto.none { it.isLetter() } || texto.none { it.isDigit() } -> "Combina letras y números."
        else -> null
    }

    fun fechaNacimiento(digitos: String): String? {
        val fecha = fechaDe(digitos) ?: return "Escribe una fecha real (DD / MM / AAAA)."
        val edad = Period.between(fecha, LocalDate.now()).years
        return when {
            fecha.isAfter(LocalDate.now()) -> "La fecha no puede ser futura."
            edad < EDAD_MINIMA -> "Debes tener al menos $EDAD_MINIMA años."
            edad > 120 -> "Revisa el año de nacimiento."
            else -> null
        }
    }

    fun fechaHoraFutura(digitos: String): String? {
        val fechaHora = fechaHoraDe(digitos) ?: return "Escribe fecha y hora reales (DD / MM / AAAA · HH:MM)."
        return if (fechaHora.isBefore(LocalDateTime.now())) "Elige una fecha y hora que todavía no pasen." else null
    }

    fun fechaDe(digitos: String): LocalDate? {
        if (digitos.length != 8) return null
        return runCatching {
            LocalDate.of(digitos.substring(4, 8).toInt(), digitos.substring(2, 4).toInt(), digitos.substring(0, 2).toInt())
        }.getOrNull()
    }

    fun fechaHoraDe(digitos: String): LocalDateTime? {
        if (digitos.length != 12) return null
        val fecha = fechaDe(digitos.substring(0, 8)) ?: return null
        val hora = digitos.substring(8, 10).toInt()
        val minuto = digitos.substring(10, 12).toInt()
        if (hora > 23 || minuto > 59) return null
        return fecha.atTime(hora, minuto)
    }
}

class MascaraDigitos(private val separadores: Map<Int, String>) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val resultado = StringBuilder()
        val posicion = IntArray(original.length + 1)
        original.forEachIndexed { indice, caracter ->
            separadores[indice]?.let { resultado.append(it) }
            posicion[indice] = resultado.length
            resultado.append(caracter)
        }
        posicion[original.length] = resultado.length

        val mapeo = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = posicion[offset.coerceIn(0, original.length)]
            override fun transformedToOriginal(offset: Int) = posicion.count { it < offset }.coerceAtMost(original.length)
        }
        return TransformedText(AnnotatedString(resultado.toString()), mapeo)
    }

    companion object {
        val FECHA = MascaraDigitos(mapOf(2 to " / ", 4 to " / "))
        val FECHA_HORA = MascaraDigitos(mapOf(2 to " / ", 4 to " / ", 8 to " · ", 10 to ":"))
    }
}
