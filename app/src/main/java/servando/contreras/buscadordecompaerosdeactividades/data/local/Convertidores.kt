package servando.contreras.buscadordecompaerosdeactividades.data.local

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class Convertidores {

    @TypeConverter
    fun fechaANumero(fecha: LocalDate): Long = fecha.toEpochDay()

    @TypeConverter
    fun numeroAFecha(dia: Long): LocalDate = LocalDate.ofEpochDay(dia)

    @TypeConverter
    fun fechaHoraANumero(fechaHora: LocalDateTime): Long = fechaHora.toEpochSecond(ZoneOffset.UTC)

    @TypeConverter
    fun numeroAFechaHora(segundos: Long): LocalDateTime = LocalDateTime.ofEpochSecond(segundos, 0, ZoneOffset.UTC)

    @TypeConverter
    fun listaATexto(lista: List<String>): String = lista.joinToString(SEPARADOR)

    @TypeConverter
    fun textoALista(texto: String): List<String> =
        if (texto.isEmpty()) emptyList() else texto.split(SEPARADOR)

    private companion object {
        const val SEPARADOR = "|"
    }
}
