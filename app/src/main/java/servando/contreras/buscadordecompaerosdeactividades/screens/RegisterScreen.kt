package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.componenets.ProfileAvatar
import servando.contreras.buscadordecompaerosdeactividades.componenets.rememberProfilePhoto
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.utils.copyToInternalStorage
import servando.contreras.buscadordecompaerosdeactividades.utils.createCameraUri
import android.net.Uri
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import servando.contreras.buscadordecompaerosdeactividades.componenets.BackButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.CategoryChip
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideTextField
import servando.contreras.buscadordecompaerosdeactividades.componenets.InfoBanner
import servando.contreras.buscadordecompaerosdeactividades.componenets.PrimaryButton
import servando.contreras.buscadordecompaerosdeactividades.data.CoincidePickerField
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBackground
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideDark
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import servando.contreras.buscadordecompaerosdeactividades.utils.canUseBiometrics
import servando.contreras.buscadordecompaerosdeactividades.utils.showBiometricPrompt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val birthFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
private val genderOptions = listOf("Mujer · ella", "Hombre · él", "No binario · elle", "Prefiero no decirlo")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    registerError: String? = null,
    onRegister: (
        name: String, nickname: String, gender: String, email: String,
        birth: String, password: String, photoUri: String?, biometric: Boolean
    ) -> Unit
){
    val context = LocalContext.current
    val biometricAvailable = remember { canUseBiometrics(context) }

    var name by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var birthEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var password by remember { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showPhotoOptions by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val photo = rememberProfilePhoto(photoPath)
    var useBiometric by remember { mutableStateOf(biometricAvailable) }
    var biometricError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            photoPath = withContext(Dispatchers.IO) { copyToInternalStorage(context, uri) }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = pendingCameraUri
        if (taken && uri != null) scope.launch {
            photoPath = withContext(Dispatchers.IO) { copyToInternalStorage(context, uri) }
        }
    }

    val birthDate = birthEpochDay?.let { LocalDate.ofEpochDay(it) }
    val validEmail = email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    val photoError = if (submitted && photoPath == null) "Añade una fotografía para continuar." else null
    val nameError = if (submitted && name.isBlank()) "Escribe tu nombre." else null
    val nicknameError = if (submitted && nickname.isBlank()) "Escribe un nickname." else null
    val genderError = if (submitted && gender.isBlank()) "Elige una opción." else null
    val emailError = when {
        !submitted -> null
        email.isBlank() -> "Escribe tu correo electrónico."
        !validEmail -> "Introduce un correo electrónico válido."
        else -> null
    }
    val birthError = if (submitted && birthDate == null) "Indica tu fecha de nacimiento." else null
    val passwordError = if (submitted && password.isBlank()) "Crea una contraseña." else null

    fun submit(biometric: Boolean) {
        onRegister(
            name.trim(), nickname.trim(), gender, email.trim(),
            birthDate?.format(birthFormatter).orEmpty(), password, photoPath, biometric
        )
    }

    if (showPhotoOptions) {
        AlertDialog(
            onDismissRequest = { showPhotoOptions = false },
            title = { Text("Foto de perfil") },
            text = { Text("¿Cómo quieres añadir tu foto?") },
            confirmButton = {
                TextButton(onClick = {
                    showPhotoOptions = false
                    val uri = createCameraUri(context)
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                }) { Text("Tomar foto") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPhotoOptions = false
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Galería") }
            }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = birthDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = 1930..LocalDate.now().year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis()
                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        birthEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("Registro de usuario", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        }

        Spacer(Modifier.height(20.dp))
        Text("Empieza por ser tú.", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        Text(
            "Cuéntanos un poco de ti. El próximo buen plan empieza aquí.",
            fontSize = 12.sp, color = CoincideHint
        )
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProfileAvatar(initialsOf(name).ifEmpty { "?" }, photo, 72.dp)
            Box(Modifier.weight(1f)) {
                InfoBanner(
                    title = "Ponle cara a tu perfil",
                    subtitle = if (photoPath == null) "Fotografía obligatoria · Añadir foto"
                    else "Foto seleccionada · Toca para cambiarla",
                    onClick = { showPhotoOptions = true }
                )
            }
        }
        if (photoError != null) ValidationError(photoError)

        Spacer(Modifier.height(20.dp))
        Text("Un poco sobre ti", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(4.dp))
        Text("Los campos son obligatorios, salvo donde se indique.", fontSize = 11.sp, color = CoincideHint)
        Spacer(Modifier.height(14.dp))

        CoincideTextField("Nombre", name, { name = it }, "Lucía Martín")
        if (nameError != null) ValidationError(nameError)
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Nickname", nickname, { nickname = it }, "@lucia.en.movimiento",
            helper = "Así te verá la comunidad."
        )
        if (nicknameError != null) ValidationError(nicknameError)

        Spacer(Modifier.height(12.dp))
        Text("Género / pronombres", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            genderOptions.forEach { option ->
                CategoryChip(text = option, selected = gender == option, onClick = { gender = option })
            }
        }
        if (genderError != null) ValidationError(genderError)

        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Correo electrónico", email, { email = it }, "lucia.martin@email.com",
            keyboardType = KeyboardType.Email
        )
        if (emailError != null) ValidationError(emailError)

        Spacer(Modifier.height(12.dp))
        CoincidePickerField(
            label = "Fecha de nacimiento",
            value = birthDate?.format(birthFormatter).orEmpty(),
            placeholder = "Elige tu fecha de nacimiento",
            onClick = { showDatePicker = true }
        )
        if (birthError != null) ValidationError(birthError)

        Spacer(Modifier.height(12.dp))
        CoincideTextField("Contraseña", password, { password = it }, "Crea una contraseña", isPassword = true)
        if (passwordError != null) ValidationError(passwordError)

        if (biometricAvailable) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = useBiometric, role = Role.Switch, onValueChange = { useBiometric = it })
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Entrar con huella o rostro", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
                    Text("Podrás iniciar sesión sin escribir tu contraseña.", fontSize = 11.sp, color = CoincideHint)
                }
                Switch(checked = useBiometric, onCheckedChange = null)
            }
        }
        if (biometricError != null) ValidationError(biometricError!!)
        if (registerError != null) ValidationError(registerError)

        Spacer(Modifier.height(20.dp))
        PrimaryButton("Crear cuenta", onClick = {
            submitted = true
            biometricError = null
            val valid = photoPath != null && name.isNotBlank() && nickname.isNotBlank() &&
                    gender.isNotBlank() && validEmail && birthDate != null && password.isNotBlank()
            if (valid) {
                val activity = context as? FragmentActivity
                if (useBiometric && activity != null) {
                    showBiometricPrompt(
                        activity,
                        onSuccess = { submit(true) },
                        onError = { biometricError = it },
                        title = "Activar biometría",
                        negativeText = "Ahora no",
                        onNegative = { submit(false) }
                    )
                } else {
                    submit(false)
                }
            }
        })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ValidationError(message: String) {
    Spacer(Modifier.height(4.dp))
    Text(message, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
}