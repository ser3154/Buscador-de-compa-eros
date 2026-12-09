# Coincide — Arquitectura, Calendario, Solicitudes y Sincronización

Aplicación Android en Kotlin y Jetpack Compose para descubrir actividades, gestionar solicitudes de participación, organizar planes en calendario y conectar con amigos.

## Arquitectura y responsabilidad única

Cada flujo sigue el recorrido:
**Pantalla Compose (`screens/`) → Ruta (`screens/*Routes.kt` + `navigation/AppNavigation.kt`) → ViewModel (`viewmodel/`) → Repositorio (`data/repository/`) → DAO de Room (`data/local/dao/`) y capa Firebase (`data/remote/`)**.

- `CalendarViewModel` observa únicamente las actividades del calendario de la cuenta activa (`Loading`, `Content`, `Error` con reintento).
- `ParticipationRequestsViewModel` administra solicitudes recibidas, enviadas y actividades disponibles, acciones en curso y mensajes de resultado ligados a la cuenta activa.
- `ActivityViewModel` atiende Explorar, Crear, Editar, Eliminar y Detalle.
- `AuthViewModel` y `SesionViewModel` manejan el acceso (Firebase Auth + sesión local) y el usuario activo.
- `AmigosViewModel`, `NotificacionesViewModel`, `EstadisticasViewModel`, `PerfilViewModel` y `ConfiguracionViewModel` gestionan sus respectivos módulos.

## Calendario y Solicitudes de participación

- **`CalendarScreen.kt`**: inicia en el mes y día actuales del dispositivo, actualiza la marca «hoy» al reanudar y al pasar medianoche conservando el día elegido manualmente, muestra actividades que organiza el usuario o en las que fue aceptado, y navega a la ruta real de Detalle (`Routes.ACTIVITY_DETAIL`) con el ID de la actividad.
- **`ParticipationRequestsScreen.kt`**: organiza las solicitudes en **Recibidas** y **Enviadas** + **Actividades disponibles** desde Room. Usa la misma regla de admisión que Detalle: en actividades sin aprobación admite directamente («Unirme»), y en actividades con aprobación crea una solicitud «Pendiente». Soporta confirmar rechazo (cerrando el diálogo si el estado cambia), deshacer liberando el lugar exacto vía `activity_participation`, y filas en estado desconocido (`UNKNOWN` / «En revisión») sin romper la lista. La flecha superior vuelve al origen y el botón «Volver al calendario» abre directamente la pestaña de Calendario.

## Almacenamiento local con Room (versión 10)

La base de datos es `coincide.db` (`data/local/AppDataBase.kt`, `version = 10`) con las tablas:
- `users`: identidad local vinculada por correo con Firebase Auth (incluye hash local para desbloqueo sin conexión).
- `activities`: actividades locales y sincronizadas (con `remoteId`, coordenadas `latitude`/`longitude`, visibilidad `isPublic`, `requiresApproval` y lista de confirmados).
- `participation_requests`: solicitudes con índice único `(activityId, requesterId)` para impedir duplicados.
- `activity_participation`: registro por `(activityId, userId)` que conserva el nombre con el que se aceptó cada participante para liberar el lugar exacto al deshacer aunque cambie su perfil.
- `usuarios`, `ajustes`, `notificaciones` y `amistades`.

Migraciones incluidas: `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_5_6`, `MIGRATION_6_7`, `MIGRATION_7_8`, `MIGRATION_8_9` (coordenadas GPS, idempotente) y `MIGRATION_9_10` (tabla `amistades`).

## Datos compartidos en Firebase vs. preferencias locales

- **Compartidos en Cloud Firestore**: `activities` (públicas o del creador), `requests` (`<actividad>_<correo>`), `friendships` (`<correoA>|<correoB>`), `usernames` (búsqueda exacta por usuario) y `users` (documento propio por UID).
- **Locales en el dispositivo**: tema oscuro/claro (`ajustes`), preferencia de biometría (`session`), avisos leídos (`AvisosLeidos`) y caché de Room (`coincide.db`). Tanto `session.xml` como `coincide.db` están excluidos del respaldo en la nube en `backup_rules.xml` y `data_extraction_rules.xml`.
- **Concurrencia y sincronización**: al aceptar una solicitud o unirse a una actividad libre, `FirestoreSync.sincronizarParticipacion` valida el último lugar en una transacción de Firestore; si el servidor rechaza por cupo lleno, se revierte en Room y se informa al usuario. Si no hay conexión, el cambio queda guardado en Room y se indica que está pendiente de sincronizar. Al cambiar de cuenta, `CoincideApp` cancela los listeners de la sesión anterior y la limpieza de caché solo afecta a las filas de la cuenta activa.

## Configurar Firebase para pruebas

1. Coloca el archivo `google-services.json` del proyecto Firebase de pruebas en `app/google-services.json`.
2. Habilita **Authentication → Email/Password** y **Cloud Firestore** en Firebase Console.
3. Publica las reglas de `firestore.rules` desde Firebase Console → Firestore Database → Reglas.
4. Para verificar en dos dispositivos: inicia sesión con cuenta A y cuenta B en el mismo proyecto de pruebas, publica una actividad desde A, solicita desde B, acepta desde A y comprueba el calendario de B, el cupo y el flujo de amistad.

## Tema, accesibilidad y navegación

- `Theme.kt`, `Color.kt` y `PlanningColors` usan colores semánticos de Material 3 compatibles con modo claro y oscuro.
- Los estados de solicitud siempre muestran etiqueta visible (`Pendiente`, `Aceptada`, `Rechazada`, `En revisión`) además del color.
- Las pantallas de Calendario y Solicitudes usan `LazyColumn` y `FlowRow` para adaptarse a texto grande, pantallas estrechas y listas largas sin recortar controles.
