package servando.contreras.buscadordecompaerosdeactividades.componenets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBorder
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideTeal

private data class NavigationTab(val label: String, val iconRes: Int?)

private val navigationTabs = listOf(
    NavigationTab("Explorar", R.drawable.planning_compass),
    NavigationTab("Mis planes", R.drawable.planning_calendar),
    NavigationTab("Notificaciones", null),
    NavigationTab("Perfil", R.drawable.planning_user)
)

@Composable
fun CoincideNavigationBar(selectedTab: Int, onSelect: (Int) -> Unit, notificationCount: Int = 0) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(color = CoincideBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navigationTabs.forEachIndexed { index, tab ->
                val isSelected = selectedTab == index
                val color = if (isSelected) CoincideTeal else CoincideHint
                val icon: Painter = tab.iconRes?.let { painterResource(it) }
                    ?: rememberVectorPainter(Icons.Outlined.Notifications)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { onSelect(index) }
                        .semantics { selected = isSelected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (index == 2 && notificationCount > 0) {
                        BadgedBox(badge = { Badge { Text(if (notificationCount > 9) "9+" else "$notificationCount") } }) {
                            Icon(
                                painter = icon,
                                contentDescription = "$notificationCount sin leer",
                                modifier = Modifier.size(22.dp),
                                tint = color
                            )
                        }
                    } else {
                        Icon(
                            painter = icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = color
                        )
                    }
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color = color
                    )
                }
            }
        }
    }
}
