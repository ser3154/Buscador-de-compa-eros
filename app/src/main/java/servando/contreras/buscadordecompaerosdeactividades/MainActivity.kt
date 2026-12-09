package servando.contreras.buscadordecompaerosdeactividades

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.CompositionLocalProvider
import servando.contreras.buscadordecompaerosdeactividades.components.LocalFotosPorNombre
import androidx.fragment.app.FragmentActivity
import servando.contreras.buscadordecompaerosdeactividades.navigation.AppNavigation
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AjustesViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ajustesViewModel: AjustesViewModel = viewModel(factory = AjustesViewModel.Factory)
            val ajustes by ajustesViewModel.ajustes.collectAsStateWithLifecycle()
            val darkTheme = ajustes?.modoOscuro ?: isSystemInDarkTheme()
            val app = application as CoincideApp
            val fotos by app.fotosPorNombre.collectAsStateWithLifecycle(initialValue = emptyMap())

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme }
                )
                onDispose {}
            }

            BuscadorDeCompañerosDeActividadesTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalFotosPorNombre provides fotos) {
                    AppNavigation()
                }
            }
        }
    }
}

private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
