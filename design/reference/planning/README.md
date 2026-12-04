# Calendario y solicitudes de participación

Pantallas implementadas en Kotlin con Jetpack Compose a partir del diseño del proyecto:

- Calendario, 17 de octubre.
- Solicitudes pendientes.

## Navegación

Entrar → Mis planes → Solicitudes para participar. La flecha superior permite regresar.

`CalendarScreen.kt` permite cambiar de mes y seleccionar fechas. Los planes de ejemplo están en octubre de 2026. `ParticipationRequestsScreen.kt` permite aceptar, rechazar con confirmación y deshacer decisiones; actualiza el contador de participantes. El estado de las decisiones se mantiene en `AppNavigation.kt` al navegar.

## Integración pendiente

Los datos son locales de demostración; no existe conexión con un servidor. «Ver actividad» muestra un resumen en un diálogo hasta conectar la pantalla de detalle del equipo. Mensajes muestra un aviso mientras se integra esa ruta; Perfil ya abre Mi perfil (ver abajo). Se adaptó el regreso de solicitudes al calendario para poder recorrer ambas pantallas.

Los SVG y PNG originales se conservan como referencia del diseño. La barra inferior usa ahora el componente compartido CoincideNavigationBar con los iconos Material del inicio. Las pantallas usan la fuente sans serif del sistema.


## Tema y barra compartida

La barra inferior se define una sola vez en AppNavigation para Explorar, Calendario, Solicitudes, Crear actividad y Mi perfil. Conserva el diseño del inicio: cuatro iconos, etiquetas y un indicador redondeado. Las pantallas de acceso no muestran esta barra.

Theme.kt selecciona automáticamente la paleta clara u oscura con isSystemInDarkTheme(); desde Configuración se puede forzar el modo claro u oscuro. Color.kt y PlanningColors consultan colores semánticos del tema para fondos, superficies, bordes, texto y botones. La paleta mantiene el acento turquesa de la aplicación.


## Mi perfil, Configuración y Mis estadísticas

- `ProfileScreen.kt`: estado «En línea» y biografía, tarjeta con foto o iniciales, nombre e intereses (abre el perfil público), botones redondos Editar perfil · Amigos · Compartir, y pestañas Historial y Próximas. Una cuenta nueva ve «Aún no tienes actividades registradas». El menú ☰ tiene Mis estadísticas, Configuración y Cerrar sesión.
- `SettingsScreen.kt`: edita nombre, usuario, correo, ciudad, biografía, intereses y foto (JPG/PNG de hasta 10 MB); modo claro u oscuro, biometría, cambiar contraseña y cerrar sesión.
- `StatisticsScreen.kt`: filtros por periodo (7 días, 30 días, 3 meses, este año o un rango personalizado) con las actividades de la cuenta activa.

La fecha de referencia de las estadísticas es el 15 de octubre de 2026. Los iconos de estadísticas (`stats_*.xml`) y la foto `profile_cafe_apuntes.jpg` vienen del archivo de Figma.


## Almacenamiento local con Room

La base de datos es el archivo `coincide.db` del teléfono (`model/data/AppDatabase.kt`, versión 3) con cuatro tablas:

- `usuarios`: una fila por cuenta. El correo y el usuario no se repiten. La contraseña se guarda como huella PBKDF2 con sal (`utilities/Contrasenas.kt`), nunca en texto.
- `actividades_pasadas`: historial de cada usuario (columna `usuarioId`).
- `ajustes`: modo oscuro, biometría y `usuarioActivoId` (la cuenta con la sesión abierta).
- `notificaciones`: avisos de cada usuario (solicitudes de amistad, de participación, recordatorios, resumen y bienvenida), con `leida` y el estado de cada solicitud de amistad.

De la versión 2 a la 3 hay una migración (`MIGRACION_2_3`): solo crea la tabla de notificaciones, así que las cuentas que ya existen no se borran.

Flujo: pantalla → ViewModel (`viewmodel/`) → `CoincideRepositorio` → DAO → Room. Crear una cuenta en Registro guarda una fila en `usuarios` y abre la sesión; Mi perfil, Explorar y Mis estadísticas muestran los datos de esa cuenta. Para ver las tablas en vivo: Android Studio → App Inspection → Database Inspector.

**Cuenta de demostración:** se crea sola la primera vez que se abre la app, con el historial de ejemplo. Su correo y contraseña están en `data/CuentaDemo.kt`.

**Formatos de los campos** (`utilities/Validaciones.kt`): cada campo filtra lo que se escribe (por ejemplo, la fecha solo acepta números y se muestra como `DD / MM / AAAA`) y al enviar se revisa el formato completo (correo válido, contraseña de 8 caracteres con letras y números, mayoría de edad, fecha y hora futuras en Nueva actividad).


## Notificaciones

`NotificationsScreen.kt` (pestaña Notificaciones de la barra de abajo, con un globito rojo de no leídas). Muestra las notificaciones de la cuenta activa agrupadas en Hoy, Ayer y Anteriores, con filtro Todas / Sin leer y «Marcar como leídas».

- Solicitud de amistad: Aceptar o Rechazar ahí mismo. Aceptar suma un amigo y las dos opciones bajan el número de «Amigos» en Mi perfil.
- Solicitud para unirse a un plan → Solicitudes para participar. Recordatorio → Mis planes. Resumen → Mis estadísticas. Bienvenida → Configuración.
- Una cuenta nueva recibe la notificación de bienvenida; la cuenta de demostración trae notificaciones de ejemplo.
