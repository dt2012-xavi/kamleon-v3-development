# Informes de errores (Crashlytics)

La app usa Firebase Crashlytics **sin Google Analytics**. Todo pasa por `diagnostics/Diagnostics`; ningún otro código llama a Crashlytics (lo comprueba `CrashlyticsBoundaryTest`). Los nombres de este documento son un contrato compartido con iOS: no se renombran ni se reutilizan.

## Qué llega

| Qué | Cómo |
|---|---|
| Fallos no capturados y ANR | Automáticos. Su mensaje es el original de la excepción |
| Errores capturados (no fatales) | `Diagnostics.failure(operación, excepción)` |
| Anomalías sin excepción | `Diagnostics.problem(operación, problema)` |
| Rastro previo | `Diagnostics.trail(...)`, en lugar de los *breadcrumbs* de Analytics |
| Estado de la app | Claves (`DiagKey`) |

## Qué no se envía nunca

Contraseñas, PIN o hashes, tokens, FID, email, nombre, UID, IDs de unidad, sesión, invitación, organización, centro o equipo, URL o contenido de un QR o enlace, payload de push, medidas, fechas de nacimiento ni **el mensaje de ninguna excepción capturada**. No se usa `setUserId`. Como detalle solo viajan números, booleanos y enums.

## Cómo leer un informe

1. **Agrupación:** los errores capturados se agrupan por un primer marco sintético, `com.dynatech2012.kamleonuserapp.op.<operación>` (con `_` en lugar de `.`, p. ej. `qr_link`), con el código del servicio (o el problema) como método. Tiene que estar en el paquete de la app: Crashlytics atribuye la incidencia al primer marco de ese paquete.
2. **Título:** `<operación> <clase> <código>` o `<operación> <PROBLEMA>`.
3. **Claves:** `last_failure` y `failures` dicen qué falló antes y cuántas veces; `error_code` es el código `KL-AND-xxx` que ve la persona ([error-codes.md](error-codes.md)). Los errores de `profile.read` y `session.ended` ya lo llevan puesto.
4. **Registros:** el rastro, en orden. `repeat N …` es la enésima vez que pasa en esta ejecución; solo se anota al doblarse (2, 4, 8…).

## Operaciones

| Prefijo | Operaciones |
|---|---|
| `auth.` | `sign_in`, `sign_up`, `reload`, `change_password`, `token_refresh`, `breach_check` |
| `email.` | `password_reset`, `verification` |
| `profile.` | `create`, `complete_signup`, `update`, `read`, `roles`, `legal` |
| `photo.` | `prepare`, `upload`, `thumbnail`, `remove`, `delete_file`, `load` |
| `measures.` | `fetch`, `daily_averages`, `monthly_averages` |
| `push.` | `register`, `save_device`, `remove` |
| `qr.` · `camera.` | `qr.link`, `qr.read`, `camera.start`, `camera.torch` |
| `invitations.` | `load`, `accept`, `decline`, `dismiss`, `mark_read`, `clean_roles`, `rebuild_member`, `parse`, `name` |
| `session.` | `startup`, `ended`, `logout` |

Una sesión que el servidor da por terminada se registra una vez, como `session.ended`, con la operación que la detectó en el detalle `source`.

Problemas: `NOT_SIGNED_IN`, `DOCUMENT_SKIPPED`, `PARTIAL_RESULT`, `NOT_CONFIRMED`, `UNAVAILABLE`. Detalles: `failed`, `total`, `source`, `code`.

## Claves

`environment`, `network` (`online`/`offline`), `signed_in`, `email_verified`, `language` (`en`/`es`/`cat`), `screen`, `notifications`, `camera_permission`, `error_code`, `last_failure`, `failures`, `package_name`, `version_code`, `version_name`, `app_version`.

## Nombres de pantalla

Los usan el rastro (`screen <nombre>`) y la clave `screen`: `startup/splash`, `access/login`, `access/register`, `access/onboarding`, `access/privacy`, `access/forgot-password`, `home`, `my-data/overview`, `my-data/metric-detail`, `qr-scan`, `account/profile`, `tutorial`.

## Rastro

Pantallas (`screen <nombre>`), hojas (`sheet <clave> shown|resultado`), eventos de analítica (nombre y solo `flow`, `step`, `outcome`, `exitType`, `entry`, `errorCode`, `section`, `view`, `metric`, `drawer`, `context`, `skipped`, `pendingSession`), llamadas remotas (`call <operación> ok <ms>`), `app foreground|background`, pushes, enlaces `/scan`, permisos, foto de cámara y falta de navegador o de correo. Los eventos se copian aunque Mixpanel esté apagado; las cuentas `@devices.kamleon.com` no dejan eventos.

## Qué se registra y qué solo deja rastro

Solo rastro: sin red, credenciales erróneas, email ya registrado, contraseña débil, demasiados intentos, usuario inexistente al entrar, invitación ya respondida o caducada. Una corrutina cancelada o un día o mes sin media no son nada; las medias dejan una línea por tanda (`averages daily asked=… read=… missing=…`). Todo lo demás se registra, **una vez por firma y ejecución**.

Un paso opcional (`bestEffort`) registra como error recuperable cualquier fallo, incluidos los graves como una clase que falta; solo siguen hacia arriba la cancelación y los fallos de la máquina virtual (`VirtualMachineError`, como quedarse sin memoria).

## Límites de Crashlytics

64 claves, 64 kB de rastro y los 8 errores capturados más recientes, que se envían en el siguiente arranque. Los ANR llegan desde Android 11.

## En la consola

- Activar las alertas por correo de incidencias nuevas y regresiones.
- Complementar con Android Vitals en Play Console.
- Sin Analytics no hay *breadcrumbs* automáticos.
- Confirmado en la consola de `kamleon-development` (2026-12-04): líneas legibles en un release (el *mapping* se sube), claves y rastro completos, y «usuarios sin bloqueos» y «sesiones sin fallas» disponibles sin Analytics. Las alertas de velocidad siguen sin confirmar.
- Los errores capturados están en el filtro «Errores recuperables».

## Comprobar un build release

R8 ofusca; el plugin de Crashlytics sube el *mapping* al compilar. Para probarlo, firmar temporalmente un release con la clave de depuración, provocar un `Diagnostics.failure` y un fallo, reabrir la app (los envía entonces) y revertir los cambios sin commitearlos.
