package servando.contreras.buscadordecompaerosdeactividades.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ConfiguracionViewModel

private const val MAX_PHOTO_BYTES = 10L * 1024 * 1024

/** Conecta el ConfiguracionViewModel con la pantalla. */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onChangePassword: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ConfiguracionViewModel = viewModel(factory = ConfiguracionViewModel.Factory)
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    val actual = estado ?: return
    SettingsScreen(
        profile = actual.perfil,
        darkTheme = actual.modoOscuro ?: isSystemInDarkTheme(),
        biometricEnabled = actual.biometria,
        onDarkThemeChange = viewModel::cambiarModoOscuro,
        onBiometricChange = viewModel::cambiarBiometria,
        onSave = { perfil, avisar ->
            viewModel.guardar(perfil) { error ->
                avisar(error)
                if (error == null) onSaved()
            }
        },
        onChangePassword = onChangePassword,
        onLogout = { viewModel.cerrarSesion(onLoggedOut) },
        onBack = onBack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    darkTheme: Boolean,
    biometricEnabled: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onSave: (UserProfile, (String?) -> Unit) -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(profile.fullName) }
    var username by rememberSaveable { mutableStateOf(profile.username) }
    val email = profile.email
    var city by rememberSaveable { mutableStateOf(profile.city) }
    var bio by rememberSaveable { mutableStateOf(profile.bio) }
    var interests by rememberSaveable { mutableStateOf(profile.interests) }
    var photoUri by rememberSaveable { mutableStateOf(profile.photoUri) }
    var photoError by rememberSaveable { mutableStateOf<String?>(null) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var saveError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }

    val nameError = Validar.nombre(name)
    val usernameError = Validar.usuario(username)
    val cityError = Validar.requerido(city, "tu ciudad")
    val photo = rememberProfilePhoto(photoUri)

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val type = resolver.getType(uri)
        val size = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else null }
        }.getOrNull()
        photoError = when {
            type != null && type !in listOf("image/jpeg", "image/png") -> "Elige una foto JPG o PNG."
            size != null && size > MAX_PHOTO_BYTES -> "La foto pesa más de 10 MB."
            else -> {
                runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                photoUri = uri.toString()
                null
            }
        }
    }

    Scaffold(
        containerColor = PlanningColors.background,
        topBar = { Column(Modifier.statusBarsPadding()) { PlanningHeader("Configuración", onBack) } }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Configuración de la cuenta", fontSize = 26.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            Text("Edita tu perfil y elige cómo se ve Coincide.", fontSize = 16.sp, lineHeight = 22.sp, color = PlanningColors.muted)

            Surface(
                onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cambiar foto de perfil" },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, PlanningColors.border)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileAvatar(initialsOf(name).ifEmpty { "?" }, photo, 64.dp)
                    Text("Foto de perfil", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = PlanningColors.teal, fontWeight = FontWeight.Medium)) { append("Cambiar foto") }
                            append(" · JPG o PNG · máximo 10 MB")
                        },
                        fontSize = 15.sp, color = PlanningColors.muted
                    )
                    photoError?.let { Text(it, fontSize = 15.sp, color = MaterialTheme.colorScheme.error) }
                }
            }

            Text("Tu perfil", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            CoincideTextField(
                "Nombre completo", name, { name = Filtro.nombre(it) },
                isError = showErrors && nameError != null,
                helper = if (showErrors) nameError else null
            )
            CoincideTextField(
                "Nombre de usuario", username, { username = Filtro.usuario(it); saveError = null },
                isError = showErrors && usernameError != null,
                helper = if (showErrors && usernameError != null) usernameError else "Minúsculas, números, punto y guion bajo."
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Correo electrónico", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PlanningColors.ink)
                Text(email, fontSize = 17.sp, color = PlanningColors.ink)
                Text("Es el correo con el que inicias sesión.", fontSize = 14.sp, color = PlanningColors.muted)
            }
            CoincideTextField(
                "Ciudad", city, { city = Filtro.lugar(it, 50) }, "Madrid, España",
                isError = showErrors && cityError != null,
                helper = if (showErrors && cityError != null) cityError else "Esta ciudad se muestra en tu perfil público."
            )
            ProfileCityPicker { city = Filtro.lugar(it, 50) }
            CoincideTextArea(
                "Biografía o descripción", bio, { bio = Filtro.textoLibre(it, 150) },
                helper = "Cuenta qué planes te gustan. ${bio.length}/150"
            )

            Text("Intereses", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PlanningColors.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UserProfile.INTERESES_DISPONIBLES.forEach { interest ->
                    val selected = interest in interests
                    CategoryChip(interest, selected = selected) {
                        interests = if (selected) interests - interest else interests + interest
                    }
                }
            }

            HorizontalDivider(color = PlanningColors.border)
            Text("Apariencia", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            PlanningCard {
                Text(if (darkTheme) "Modo oscuro" else "Modo claro", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
                Text("Cian como color principal", fontSize = 15.sp, color = PlanningColors.muted)
                PlanningAction(if (darkTheme) "Activar modo claro" else "Activar modo oscuro", { onDarkThemeChange(!darkTheme) })
            }

            HorizontalDivider(color = PlanningColors.border)
            Text("Seguridad", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            PlanningAction("Cambiar contraseña", onChangePassword, outlined = true)
            Row(
                Modifier.fillMaxWidth().toggleable(value = biometricEnabled, role = Role.Switch, onValueChange = onBiometricChange),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Inicio de sesión con biometría", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = PlanningColors.ink)
                    Text("Usa tu huella o Face ID al entrar.", fontSize = 15.sp, color = PlanningColors.muted)
                }
                Switch(checked = biometricEnabled, onCheckedChange = null)
            }
            saveError?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error) }
            PlanningAction("Guardar cambios", {
                showErrors = true
                if (nameError == null && usernameError == null && cityError == null) {
                    val updated = profile.copy(
                        fullName = name.trim(),
                        username = username,
                        email = email,
                        city = city.trim(),
                        bio = bio.trim(),
                        interests = interests,
                        photoUri = photoUri
                    )
                    onSave(updated) { error ->
                        saveError = error
                        if (error == null) Toast.makeText(context, "Cambios guardados", Toast.LENGTH_SHORT).show()
                    }
                }
            }, primary = true)
            PlanningAction("Cerrar sesión", { confirmLogout = true }, outlined = true)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Quieres salir de tu cuenta?") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") } }
        )
    }
}

@Preview(showBackground = true, widthDp = 402, heightDp = 1500)
@Composable
private fun SettingsScreenPreview() {
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        SettingsScreen(
            UserProfile("Mario Pérez", "mario.perez", "mario@correo.com", "", ""),
            false, true, {}, {}, { _, _ -> }, {}, {}, {}
        )
    }
}
