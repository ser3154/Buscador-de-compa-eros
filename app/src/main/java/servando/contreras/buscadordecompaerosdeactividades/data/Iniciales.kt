package servando.contreras.buscadordecompaerosdeactividades.data

fun initialsOf(name: String) = name.split(" ").filter { it.isNotBlank() }.take(2)
    .joinToString("") { it.first().uppercase() }
