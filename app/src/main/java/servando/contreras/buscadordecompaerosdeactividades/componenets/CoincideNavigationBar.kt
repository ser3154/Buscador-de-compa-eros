package servando.contreras.buscadordecompaerosdeactividades.componenets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*
@Composable
fun CoincideNavigationBar(selectedTab: Int, onSelect: (Int) -> Unit, notificationCount: Int = 0) {
    val tabs = listOf(
        "Explorar" to Icons.Default.Place,
        "Mis planes" to Icons.Default.DateRange,
        "Notificaciones" to Icons.Default.Notifications,
        "Perfil" to Icons.Default.Person
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEachIndexed { index, (label, icon) ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = {
                    if (index == 2 && notificationCount > 0) {
                        BadgedBox(badge = { Badge { Text(if (notificationCount > 9) "9+" else "$notificationCount") } }) {
                            Icon(icon, contentDescription = "$notificationCount sin leer")
                        }
                    } else {
                        Icon(icon, contentDescription = null)
                    }
                },
                label = { Text(label, fontSize = 12.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CoincideTeal,
                    selectedTextColor = CoincideTeal,
                    indicatorColor = CoincideSoft,
                    unselectedIconColor = CoincideHint,
                    unselectedTextColor = CoincideHint
                )
            )
        }
    }
}
