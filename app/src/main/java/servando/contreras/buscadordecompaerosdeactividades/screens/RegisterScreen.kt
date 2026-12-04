package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.BackButton
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideTextField
import servando.contreras.buscadordecompaerosdeactividades.componenets.InfoBanner
import servando.contreras.buscadordecompaerosdeactividades.componenets.PrimaryButton
import servando.contreras.buscadordecompaerosdeactividades.data.NuevaCuenta
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideBackground
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideDark
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.CoincideHint
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.MascaraDigitos
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar

@Composable
fun RegisterScreen(
    error: String?,
    cargando: Boolean,
    onBack: () -> Unit,
    onRegister: (NuevaCuenta) -> Unit,
    onClearError: () -> Unit
){
    var name by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var birthDigits by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val nameError = Validar.nombre(name)
    val nicknameError = Validar.usuario(nickname)
    val emailError = Validar.correo(email)
    val birthError = Validar.fechaNacimiento(birthDigits)
    val passwordError = Validar.contrasenaNueva(password)
    val allValid = listOf(nameError, nicknameError, emailError, birthError, passwordError).all { it == null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("Registro de usuario", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        }

        Spacer(Modifier.height(20.dp))
        Text("Empieza por ser tú.", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        Text(
            "Cuéntanos un poco de ti. El próximo buen plan empieza aquí.",
            fontSize = 15.sp, color = CoincideHint
        )
        Spacer(Modifier.height(16.dp))

        InfoBanner(
            title = "Ponle cara a tu perfil",
            subtitle = "Podrás añadir tu foto en Configuración",
            onClick = {}
        )

        Spacer(Modifier.height(20.dp))
        Text("Un poco sobre ti", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(4.dp))
        Text("Los campos son obligatorios, salvo donde se indique.", fontSize = 14.sp, color = CoincideHint)
        Spacer(Modifier.height(14.dp))

        CoincideTextField(
            "Nombre", name, { name = Filtro.nombre(it) }, "Lucía Martín",
            isError = showErrors && nameError != null,
            helper = if (showErrors) nameError else null
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Nickname", nickname, { nickname = Filtro.usuario(it); onClearError() }, "lucia.en.movimiento",
            isError = showErrors && nicknameError != null,
            helper = if (showErrors && nicknameError != null) nicknameError
            else "Así te verá la comunidad. Minúsculas, números, punto y guion bajo."
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Género / pronombres (opcional)", gender, { gender = Filtro.pronombres(it) }, "Mujer · ella",
            helper = "Elige cómo quieres que nos dirijamos a ti."
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Correo electrónico", email, { email = Filtro.correo(it); onClearError() }, "lucia.martin@email.com",
            keyboardType = KeyboardType.Email,
            isError = showErrors && emailError != null,
            helper = if (showErrors) emailError else null
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Fecha de nacimiento", birthDigits, { birthDigits = Filtro.soloDigitos(it, 8) }, "DD / MM / AAAA",
            keyboardType = KeyboardType.Number,
            visualTransformation = MascaraDigitos.FECHA,
            isError = showErrors && birthError != null,
            helper = if (showErrors && birthError != null) birthError else "Debes tener al menos ${Validar.EDAD_MINIMA} años."
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            "Contraseña", password, { password = Filtro.contrasena(it) }, "Crea una contraseña",
            isPassword = true,
            isError = showErrors && passwordError != null,
            helper = if (showErrors && passwordError != null) passwordError else "Mínimo 8 caracteres, con letras y números."
        )

        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (cargando) "Creando cuenta…" else "Crear cuenta", onClick = {
            showErrors = true
            val birth = Validar.fechaDe(birthDigits)
            if (!cargando && allValid && birth != null) {
                onRegister(NuevaCuenta(name.trim(), nickname, gender.trim(), email, birth, password))
            }
        })
        Spacer(Modifier.height(16.dp))
    }
}
