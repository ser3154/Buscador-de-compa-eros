package servando.contreras.buscadordecompaerosdeactividades.data.local

import androidx.room.withTransaction
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro

/**
 * Amigos de prueba locales (Neri y Damián) que se agregan como amigos aceptados a todos los perfiles.
 */
object AmigosDePrueba {

    val lista: List<PersonaEncontrada> = listOf(
        PersonaEncontrada(
            nombre = "Neri",
            usuario = "neri",
            correo = "neri.prueba@coincide.app",
            ciudad = "Ciudad de México"
        ),
        PersonaEncontrada(
            nombre = "Damián",
            usuario = "damian",
            correo = "damian.prueba@coincide.app",
            ciudad = "Guadalajara"
        )
    )

    private val correosDePrueba: Set<String> = lista.map { it.correo.lowercase() }.toSet()

    fun esCorreoDePrueba(correo: String?): Boolean =
        correo != null && correo.trim().lowercase() in correosDePrueba

    fun buscarPorUsuario(texto: String): PersonaEncontrada? {
        val usuario = Filtro.usuario(texto)
        return lista.firstOrNull { it.usuario.equals(usuario, ignoreCase = true) }
    }

    suspend fun asegurarParaUsuario(db: AppDatabase, userId: Int, usuarioActual: String = "") = db.withTransaction {
        val userDao = db.userDao()
        val amistadDao = db.amistadDao()
        val yo = userDao.findById(userId) ?: return@withTransaction
        if (esCorreoDePrueba(yo.email)) return@withTransaction

        val miUsuario = usuarioActual.ifBlank { yo.nickname.ifBlank { yo.email.substringBefore("@") } }
        val ahora = System.currentTimeMillis()
        for (amigo in lista) {
            val amigoId = asegurarUsuarioPrueba(db, amigo)
            if (amigoId == userId) continue
            if (amistadDao.entre(userId, amigoId) == null) {
                amistadDao.insertar(
                    AmistadEntity(
                        deUsuarioId = amigoId,
                        paraUsuarioId = userId,
                        deUsuario = amigo.usuario,
                        paraUsuario = miUsuario,
                        estado = EstadoAmistad.ACEPTADA.name,
                        creadaMillis = ahora,
                        actualizadaMillis = ahora
                    )
                )
            }
        }
    }

    suspend fun asegurarParaTodosLosPerfiles(db: AppDatabase) = db.withTransaction {
        val userDao = db.userDao()
        val usuarioDao = db.usuarioDao()
        val cuentas = userDao.all().filterNot { esCorreoDePrueba(it.email) }
        for (cuenta in cuentas) {
            val alias = usuarioDao.buscarPorCorreo(cuenta.email.trim().lowercase())?.usuario.orEmpty()
            asegurarParaUsuario(db, cuenta.id, alias)
        }
    }

    private suspend fun asegurarUsuarioPrueba(db: AppDatabase, persona: PersonaEncontrada): Int {
        val userDao = db.userDao()
        return userDao.findByEmail(persona.correo)?.id ?: userDao.insert(
            UserEntity(
                fullName = persona.nombre,
                nickname = persona.usuario,
                gender = "",
                email = persona.correo,
                birthDate = "",
                passwordHash = "",
                photoUri = null
            )
        ).toInt()
    }
}
