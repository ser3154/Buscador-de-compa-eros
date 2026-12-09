package servando.contreras.buscadordecompaerosdeactividades.components

import androidx.compose.runtime.compositionLocalOf

val LocalFotosPorNombre = compositionLocalOf<Map<String, String>> { emptyMap() }