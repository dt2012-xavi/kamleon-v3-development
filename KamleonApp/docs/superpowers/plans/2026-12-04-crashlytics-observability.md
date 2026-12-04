# Observabilidad con Crashlytics — Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** que cada fallo que hoy se pierde en silencio llegue a Crashlytics con su operación, su causa y el rastro previo, sin Google Analytics y sin datos personales; y corregir los errores encontrados al revisarlos.

**Architecture:** un único punto de entrada, `diagnostics/Diagnostics`, delante de Crashlytics. Todas las llamadas remotas ya pasan por `NetworkGate`, así que basta con exigirle el nombre de la operación para cubrirlas; los fallos que no pasan por ahí se instrumentan uno a uno. El rastro de acciones sustituye a los *breadcrumbs* de Analytics con `log()`.

**Tech Stack:** Kotlin, Firebase Crashlytics 20.1.1 (BoM 34.19.0), Hilt, Compose, JUnit.

**Spec:** peticiones del usuario (2026-12-04): rastro propio, errores controlados y claves de contexto; desenmascarar los fallos silenciosos (incluida la revisión de los `try/catch`) y dar a soporte la máxima información, prescindiendo de Google Analytics; corregir los errores encontrados y los que aparezcan.

## Global Constraints

- Sin Firebase Analytics ni `play-services-measurement`; `NoUsageTrackingByGoogleTest` debe seguir pasando.
- Nunca salen de la app: contraseñas, PIN o hashes, tokens, FID, email, nombre, UID, IDs de unidad, sesión, invitación, organización, centro o equipo, URL o contenido de un QR o enlace, payload de push, medidas, fechas de nacimiento **ni el mensaje de ninguna excepción capturada**.
- Sin `setUserId`.
- Solo errores, rastro, claves y las correcciones. Sin interruptores, pantallas, consentimientos ni identificadores nuevos: quedan para un encargo posterior.
- `FirebaseCrashlytics` solo se usa dentro de `diagnostics/`.
- `Diagnostics` se puede llamar antes de `init` y nunca lanza.
- Los nombres de operación, problema y clave son un contrato compartido con iOS: no se renombran ni se reutilizan.
- Las tareas 1–6 no cambian ningún comportamiento visible (salvo la corrección J, en la tarea 3). Las tareas 7–11 corrigen errores y cambian solo lo que describen.
- Room: subir versión con migración; nada destructivo. Conservar los esquemas de `app/schemas`.
- Sin dependencias nuevas. Textos visibles nuevos: ninguno (la tarea 11 reutiliza `pwd_error_generic`).
- Trabajar en el worktree `codex/gradle-modernization`. Commits terminados en `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. Sin push ni merge sin que el usuario lo pida. No tocar `.idea/`, `google-services.json` ni `local.properties`.
- Verificación base: `./gradlew :app:assembleDevelopmentDebug :app:testDevelopmentDebugUnitTest :app:lintDevelopmentDebug`. Interfaz: `ANDROID_SERIAL=emulator-5556`, `installDevelopmentDebug`, `installDevelopmentDebugAndroidTest` y `am instrument`.

## Review Focus

- Un fallo repetido (sin red, reintentos, una lista con 200 documentos rotos): Crashlytics solo guarda los 8 errores controlados más recientes; cada firma se registra una vez por proceso. → Task 1.
- Una excepción cuyo mensaje contiene un email o una ruta `users/<uid>`: no aparece en el mensaje, la causa, las claves ni el rastro. → Task 1.
- Crashlytics lanza o `Diagnostics` se llama antes de `init`: la app sigue igual. → Task 1.
- Una corrutina cancelada (pantalla cerrada, comprobación sustituida): no se registra como fallo. → Task 2.
- Cuenta `@devices.kamleon.com`: sus acciones no se copian al rastro. → Task 5.
- Volver a pedir muestras antiguas: no se duplican y Home sigue mostrando la más reciente. → Task 7.
- Base de medias diarias ya instalada: la migración conserva todas las filas. → Task 8.
- Cerrar sesión con una carga en curso: nada del usuario anterior queda en el móvil. → Task 10.

## Inventario de fallos silenciosos

| # | Dónde | Qué pasa hoy | Tarea |
|---|---|---|---|
| 1 | Las llamadas por `NetworkGate` (Auth, Firestore, Realtime, Functions, Storage) | Solo un `Timber.w` en debug; en release, nada | 2 |
| 2 | Salidas «User not logged in» o `userId == null` antes del gate | `Failure` sin ninguna traza | 2 |
| 3 | `MainViewModel.getUserData`, `updateUserToken`, muestras y medias | La respuesta fallida se ignora | 2 |
| 4 | `averagesResult`: fallan algunos días o meses | Se devuelve éxito y faltan datos | 3 |
| 5 | `InvitationsDataSource`: documento ilegible, nombre no leído, marcar leídas | Se omite sin avisar | 3 |
| 6 | `InvitationsDataSource.accept`: limpiar otros roles y reconstruir `member` | **Datos incoherentes en el servidor** sin rastro | 3 |
| 7 | `getUserRoles`: organización, centro o equipo que no existe | La fila desaparece | 3 |
| 8 | Foto: no se puede leer, miniatura no subida, fichero no borrado | `getOrNull` o log de debug | 3 |
| 9 | `PushDevices.save` en `NotificationService.onRegistered` | Sin listener de fallo: el móvil deja de recibir avisos | 3 |
| 10 | Logout: borrar el dispositivo agota 3 s; refrescar el token falla | Nada | 3 |
| 11 | `PasswordPolicy`: el servicio de brechas no responde | Se acepta la contraseña sin comprobar | 3 |
| 12 | `UserRepository.changePwd` sin `currentUser` | `?.` devuelve éxito sin cambiar nada | 3 y 11 |
| 13 | `QrCodeAnalyzer`: ML Kit falla | El escáner «no lee» y nadie lo sabe | 4 |
| 14 | `TabFragment`: la cámara no arranca; la linterna falla | Log de debug | 4 |
| 15 | Avatar que no carga (Coil) | Se queda como estaba | 4 |
| 16 | Arranque, login rechazado y sesión terminada | Solo la clave `error_code`, sin evento | 4 |
| 17 | Sin navegador o sin app de correo; foto de cámara cancelada o fallida; avisos o cámara sin permiso | Sin rastro | 4 y 6 |

Los fallos no capturados (incluidos Room y los de las corrutinas) ya llegan como *crash*; ganan el rastro y las claves.

## Errores que este plan corrige

Detectados leyendo el código, sin reproducirlos; cada tarea empieza por un test que lo demuestra.

| | Error | Efecto | Tarea |
|---|---|---|---|
| A | Un documento de muestra mal formado hace fallar la tanda entera (`toObjects`), y la marca no avanza | No llega ninguna muestra nueva, en ningún intento | 7 |
| B | Las muestras se guardan antes de pedir las medias; lo pendiente solo vive en memoria (`newMeasuresFS`) | Medias diarias o mensuales perdidas para siempre | 9 |
| C | `changePwd` sin `currentUser` usa `?.` | Dice que cambió la contraseña sin cambiarla | 11 |
| D | **Nuevo.** El ID de la media diaria es `año+mes+día` sin ceros: el 11 de enero y el 1 de noviembre son `2026111` | Una media sobrescribe a la otra | 8 |
| E | **Nuevo.** `DecimalFormat("00")` usa el idioma del móvil | Con dígitos no latinos (p. ej. árabe) la ruta de Realtime es errónea y no hay medias | 8 |
| F | **Nuevo.** Un día sin nodo de media acaba en `NumberFormatException` | Se trata como fallo de formato | 8 |
| G | **Nuevo.** Una carga de muestras en curso puede guardar después del borrado del logout | Datos de salud de un usuario visibles para el siguiente en ese móvil | 10 |
| H | **Nuevo.** `currentImageUri` es `lateinit` y no se guarda: si Android cierra la app con la cámara abierta | *Crash* o foto perdida al volver | 11 |
| I | **Nuevo.** La hoja de contraseña muestra `exception.message` | Mensaje técnico en inglés a la persona | 11 |
| J | **Nuevo.** `writeJpeg` ignora el resultado de `compress` | Se podría subir una foto vacía o rota | 3 |

### Pendiente de confirmar (se informa, no se cambia)

- Un valor inesperado en el documento del usuario (por ejemplo un `userStatus` o `gender` nuevo escrito por la web) hace que **todo el perfil** sea ilegible y no se pueda entrar. Llegará como `profile.read`; para corregirlo hay que confirmar con la web los valores posibles.
- Limpiar otros roles y reconstruir `member` tras aceptar una invitación puede quedarse a medias (fila 6). Corregirlo pide un reintento o una Cloud Function.

### `try/catch` revisados

| Sitio | Veredicto |
|---|---|
| `NetworkGate`, `guardedStartup`, `startCamera`, `PasswordPolicy`, miniatura y borrado de foto, `ProfilePhoto`, `InvitationsDataSource` (5 `runCatching`) | Instrumentados (tareas 2–4) |
| `ScanLink` (URI y decodificación), `enum.fromString`, `SupportLinks` | Casos esperados; `SupportLinks` deja rastro |
| `AuthViewModel` y `KamleonInputBox`/`SettingMenuItemView` (`try/finally`), `PasswordBreachChecker`, `CoalescedLoad` | Correctos: no ocultan nada |
| `hideSoftInput` en `BaseActivity` y `BaseFragment` | Inocuos; sin cambios |
| `Analytics.init` (`runCatching` del email restaurado) | Inocuo; sin cambios |

---

### Task 1: Núcleo de diagnóstico

**Files:**
- Create: `app/src/main/java/com/dynatech2012/kamleonuserapp/diagnostics/Operation.kt`, `Diagnostics.kt`, `FailureReporting.kt`, `CrashlyticsBackend.kt`
- Modify: `application/MyApplication.kt`
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/diagnostics/DiagnosticsTest.kt`, `FailureReportingTest.kt`

**Interfaces — Produces:**

```kotlin
enum class Operation(val id: String)   // AuthSignIn("auth.sign_in"), …
enum class Problem { NOT_SIGNED_IN, DOCUMENT_SKIPPED, PARTIAL_RESULT, NOT_CONFIRMED, UNAVAILABLE }
enum class Detail(val id: String) { FAILED("failed"), TOTAL("total"), SOURCE("source"), CODE("code") }

interface CrashBackend {
    fun log(line: String)
    fun setKey(name: String, value: String)
    fun record(error: Throwable, keys: Map<String, String>)
}

object Diagnostics {
    fun init(backend: CrashBackend, isOnline: () -> Boolean)
    fun trail(event: String, props: Map<String, Any> = emptyMap())
    fun call(operation: Operation, millis: Long)                       // llamada remota que fue bien
    fun failure(operation: Operation, error: Throwable, detail: Map<Detail, Any> = emptyMap())
    fun problem(operation: Operation, problem: Problem, detail: Map<Detail, Any> = emptyMap())
    fun key(key: DiagKey, value: Any)
    internal fun resetForTest()
}
enum class DiagKey(val id: String) // Environment("environment"), Network("network"), SignedIn("signed_in"),
                                   // EmailVerified("email_verified"), Language("language"), Screen("screen"),
                                   // Notifications("notifications"), CameraPermission("camera_permission"),
                                   // ErrorCode("error_code"), LastFailure("last_failure"), Failures("failures"),
                                   // PackageName("package_name"), VersionCode("version_code"),
                                   // VersionName("version_name"), AppVersion("app_version")

enum class Reporting { RECORD, TRAIL_ONLY, IGNORE }
internal fun reportingOf(operation: Operation, error: Throwable, online: Boolean): Reporting
internal fun failureCodeOf(error: Throwable): String
internal class HandledFailure(message: String, cause: Throwable?) : Exception(message, cause)
internal fun sanitized(operation: Operation, error: Throwable): HandledFailure
```

Valores de `Operation` (todos): `auth.sign_in`, `auth.sign_up`, `auth.reload`, `auth.change_password`, `auth.token_refresh`, `auth.breach_check`, `email.password_reset`, `email.verification`, `profile.create`, `profile.complete_signup`, `profile.update`, `profile.read`, `profile.roles`, `profile.legal`, `photo.prepare`, `photo.upload`, `photo.thumbnail`, `photo.remove`, `photo.delete_file`, `photo.load`, `measures.fetch`, `measures.daily_averages`, `measures.monthly_averages`, `push.register`, `push.save_device`, `push.remove`, `qr.link`, `qr.read`, `camera.start`, `camera.torch`, `invitations.load`, `invitations.accept`, `invitations.decline`, `invitations.dismiss`, `invitations.mark_read`, `invitations.clean_roles`, `invitations.rebuild_member`, `invitations.parse`, `invitations.name`, `session.startup`, `session.ended`, `session.logout`.

Reglas de `reportingOf`, en este orden:
1. `CancellationException` → `IGNORE`.
2. `NetworkUnavailableException`, o `error.isConnectionProblem()` con `online == false` → `TRAIL_ONLY`.
3. `FirebaseAuthInvalidCredentialsException`, `FirebaseAuthUserCollisionException`, `FirebaseAuthWeakPasswordException`, `FirebaseTooManyRequestsException` → `TRAIL_ONLY`.
4. `FirebaseAuthInvalidUserException` en `AuthSignIn` → `TRAIL_ONLY`.
5. `InvitationException` con `reason.noLongerValid` → `TRAIL_ONLY`.
6. Todo lo demás → `RECORD`.

`failureCodeOf`: código de Firestore o Functions (`PERMISSION_DENIED`), `errorCode` de Auth, `errorCode` numérico de Storage, `reason.name` de `InvitationException`, o `none`.

`sanitized`: mensaje `"<operation.id> <ClaseSimple> <código>"`; la traza es un marco sintético `StackTraceElement("kamleon.<operation.id>", <código>, "Operation.kt", 1)` seguido de la traza original, para que Crashlytics agrupe por operación y causa; las causas se copian igual (solo clase y traza, hasta 3 niveles).

- [ ] **Step 1: Escribir los tests que fallan** (con un `FakeBackend` que guarda listas)

```kotlin
@Test fun aCapturedMessageNeverLeaves() {
    val e = IllegalStateException("no profile for ana@example.com", RuntimeException("users/AbC123"))
    Diagnostics.failure(Operation.ProfileRead, e)
    val sent = fake.everythingAsText()          // mensajes, causas, claves y rastro
    assertFalse(sent.contains("ana@example.com")); assertFalse(sent.contains("AbC123"))
    assertEquals("profile.read IllegalStateException none", fake.records.single().message)
    assertEquals("kamleon.profile.read", fake.records.single().stackTrace[0].className)
}

@Test fun theSameFailureIsRecordedOnce() {
    repeat(20) { Diagnostics.failure(Operation.MeasuresFetch, IllegalStateException()) }
    assertEquals(1, fake.records.size)
    assertEquals("20", fake.keys["failures"])
}

@Test fun offlineFailuresOnlyLeaveATrail() {
    online = false
    Diagnostics.failure(Operation.ProfileRead, IOException())
    assertTrue(fake.records.isEmpty()); assertTrue(fake.lines.any { it.contains("profile.read") })
}

@Test fun aDetailThatIsNotANumberBooleanOrEnumIsRedacted() {
    Diagnostics.problem(Operation.InvitationsParse, Problem.DOCUMENT_SKIPPED, mapOf(Detail.SOURCE to "ana@example.com", Detail.FAILED to 2))
    assertFalse(fake.everythingAsText().contains("ana@example.com")); assertTrue(fake.everythingAsText().contains("failed=2"))
}

@Test fun nothingThrowsBeforeInitOrWhenTheBackendFails() {
    Diagnostics.resetForTest(); Diagnostics.trail("x")
    Diagnostics.init(ThrowingBackend, { true })
    Diagnostics.failure(Operation.QrLink, IllegalStateException())
}

@Test fun cancellationIsNotAFailure() {
    Diagnostics.failure(Operation.QrLink, CancellationException())
    assertTrue(fake.records.isEmpty()); assertTrue(fake.lines.isEmpty())
}
```

En `FailureReportingTest`, un caso por cada regla 2–6, usando las excepciones de Firebase que se puedan construir en JVM; para las que no, parametrizar el clasificador como hace `failureKindOf`.

- [ ] **Step 2: Ejecutar y ver que fallan**: `./gradlew :app:testDevelopmentDebugUnitTest --tests '*diagnostics*'` → error de compilación por símbolos inexistentes.
- [ ] **Step 3: Implementar** los cuatro ficheros. `CrashlyticsBackend` traduce a `log`, `setCustomKey` y `recordException(error, CustomKeysAndValues)`. En `MyApplication.onCreate`, llamar a `Diagnostics.init(CrashlyticsBackend(), …)` justo después de `FirebaseApp.initializeApp`, antes de `Analytics.init`. `isOnline` sale del `NetworkMonitor` inyectado.
- [ ] **Step 4: Ejecutar** el mismo comando → PASS.
- [ ] **Step 5: Commit** `Add a diagnostics entry point in front of Crashlytics`.

### Task 2: Toda llamada remota informa de su fallo

**Files:**
- Modify: `network/NetworkGate.kt`, `repositories/{CloudFunctions,FirestoreDataSource,RealtimeDataSource,InvitationsDataSource,UserRepository}.kt`, `di/AppModule.kt`
- Test: `app/src/test/java/com/kamleonapp/NetworkGateTest.kt`

**Interfaces:**
- Consumes: `Diagnostics.call/failure/problem`, `Operation`.
- Produces: `safeCall(operation: Operation, kind: CallKind, trustMonitor = true, timeoutMs = …, block)` y `safeCallNullable` igual; `NetworkGate(monitor, onSessionEnded, endsSession, onCallFailed: (Operation, Exception) -> Unit, onCallDone: (Operation, Long) -> Unit)` con `Diagnostics` por defecto.

- [ ] **Step 1: Tests** en `NetworkGateTest`: `aFailedCallIsReportedWithItsOperation` (assert lista == `[Operation.QrLink to e]`), `aSkippedCallWithoutNetworkIsReportedToo` (la excepción es `NetworkUnavailableException`), `aTimedOutCallIsReported` (`NetworkTimeoutException`), `aCancelledCallIsNotReported` (lista vacía), `aCallThatWorksIsNotReportedAsAFailure` (`onCallDone` una vez).
- [ ] **Step 2: Ejecutar** `./gradlew :app:testDevelopmentDebugUnitTest --tests '*NetworkGateTest'` → no compila.
- [ ] **Step 3: Implementar.** `operation` sin valor por defecto, para que el compilador obligue en todos los sitios. `callEmailFunction` recibe la `Operation`. En cada salida anterior al gate por falta de sesión o de `userId`, `Diagnostics.problem(<operación>, Problem.NOT_SIGNED_IN)` con un helper privado `notSignedIn(operation)` que devuelve el `Response.Failure` actual. `createUserStep2` informa además `profile.complete_signup` si la relectura falla.
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Report every failed remote call with its operation`.

### Task 3: Fallos ocultos de la capa de datos

**Files:**
- Modify: `repositories/{RealtimeDataSource,InvitationsDataSource,FirestoreDataSource,UserRepository,SessionCleaner}.kt`, `service/{PushDevices,NotificationService}.kt`, `utils/ProfilePhoto.kt`, `viewmodels/MainViewModel.kt`, `security/PasswordPolicy.kt`
- Test: `app/src/test/java/com/kamleonapp/AveragesResultTest.kt`, `app/src/test/java/com/dynatech2012/kamleonuserapp/diagnostics/SilentFailuresTest.kt`

**Interfaces:**
- Produces: `averagesResult(operation: Operation, results: List<Result<T>>)`; `internal fun <A, B : Any> parseReporting(operation: Operation, items: List<A>, parse: (A) -> B): List<B>` en `diagnostics/FailureReporting.kt`; `ProfilePhoto.prepare(context, source, onError: (Throwable) -> Unit)`.

| Fila | Qué informar | Cómo |
|---|---|---|
| 4 | `PARTIAL_RESULT` con `FAILED` y `TOTAL`, más `failure` de la primera causa | en `averagesResult` |
| 5 | `invitations.parse` `DOCUMENT_SKIPPED` (`FAILED`, `TOTAL`); `invitations.name` y `invitations.mark_read` `failure` | `parseReporting` y `onFailure` |
| 6 | `invitations.clean_roles`, `invitations.rebuild_member` `failure` | `onFailure`; el resultado de `accept` no cambia |
| 7 | `profile.roles` `DOCUMENT_SKIPPED` (`FAILED`, `TOTAL`) | en `roleEntities` |
| 8 | `photo.prepare`, `photo.thumbnail`, `photo.delete_file` (no para «objeto no encontrado») | `onError` y `catch`; además `writeJpeg` lanza si `compress` devuelve false (error J) |
| 9 | `push.save_device` `failure` | `addOnFailureListener` en `PushDevices.save` (cubre los dos llamantes) |
| 10 | `push.remove` `NOT_CONFIRMED` si `withTimeoutOrNull` devuelve null; `auth.token_refresh` si la tarea falla | `SessionCleaner`, `UserRepository.logout` |
| 11 | `auth.breach_check` `UNAVAILABLE` (la política sigue aceptando) | `PasswordPolicy` recibe `onBreachCheckFailed: (Throwable) -> Unit` con `Diagnostics` por defecto |
| 12 | `auth.change_password` `NOT_SIGNED_IN` si `currentUser` es null dentro del gate | sin cambiar el resultado |

- [ ] **Step 1: Tests**: `writingAPhotoThatCannotBeCompressedFails` (en `ProfilePhotoTest`, con la comprobación extraída a `requireCompressed(false)` → lanza `IOException`); en `AveragesResultTest`, `somePartialFailuresAreReported` (2 aciertos y 1 fallo → `Success` con 2, un `PARTIAL_RESULT` `failed=1 total=3`) y `allSucceedingReportsNothing`; en `SilentFailuresTest`, `skippedDocumentsAreCounted` (`parseReporting` con 1 de 3 que lanza → 2 elementos y un registro `failed=1 total=3`) y `anUnavailableBreachCheckIsReportedAndStillAccepts` (`PasswordPolicyResult.Valid` y el callback llamado).
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar** la tabla.
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Report the data failures the app used to swallow`.

### Task 4: Cámara, imágenes, sistema y sesión

**Files:**
- Modify: `camera/QrCodeAnalyzer.kt`, `viewmodels/{QrViewModel,AuthViewModel}.kt`, `fragments/TabFragment.kt`, `views/ProfileImage.kt`, `views/settings/SupportLinks.kt`, `activities/MainActivity.kt`, `network/SessionWatcher.kt`
- Test: `diagnostics/SessionReportingTest.kt`

**Interfaces:**
- Produces: `QrCodeAnalyzer(onCode, onError: (Exception) -> Unit)`; `SessionWatcher(onEnded: (Exception) -> Unit = { Diagnostics.failure(Operation.SessionEnded, it) })`.

- `qr.read`: `addOnFailureListener` (la deduplicación evita una avalancha por fotograma).
- `camera.start`: en el `catch` de `startCamera`; `camera.torch`: listener del `ListenableFuture` de `enableTorch`.
- `photo.load`: en `onError` de Coil, solo el error, nunca la URL.
- Rastro: `link.no_browser`, `link.no_mail`, `photo.camera_result` (`success`), `permission.camera` y `permission.notifications` (`granted`).
- Sesión: `AuthViewModel.report` llama a `Diagnostics.key(DiagKey.ErrorCode, code.label)` y `Diagnostics.failure(Operation.SessionStartup, e)`; desaparece su uso directo de `FirebaseCrashlytics`.

- [ ] **Step 1: Tests**: `theEndedSessionIsReportedOnce` (dos `report` → una llamada) y `afterResetItIsReportedAgain`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** y tests de interfaz en el emulador → PASS.
- [ ] **Step 5: Commit** `Report camera, image, permission and session failures`.

### Task 5: Rastro de lo que pasó antes (punto 1)

**Files:**
- Create: `diagnostics/Trail.kt`
- Modify: `analytics/Analytics.kt`, `views/KamleonSheet.kt`, `activities/{InitActivity,MainActivity}.kt`, `application/MyApplication.kt`, `service/NotificationService.kt`
- Test: `diagnostics/TrailTest.kt`

**Interfaces:**
- Produces: `internal fun trailPropsOf(props: Map<String, Any>): Map<String, Any>`; en `Analytics`, `internal var trail: (String, Map<String, Any>) -> Unit`, que por defecto llama a `Diagnostics.trail(name, trailPropsOf(props))`.

Propiedades que pasan al rastro (lista cerrada): `flow`, `step`, `outcome`, `exitType`, `entry`, `errorCode`, `section`, `view`, `metric`, `drawer`, `context`, `skipped`, `pendingSession`.

Qué se anota: cada evento de `Analytics.track` (después de comprobar `excluded` y antes de `sender`, para que funcione también en `internal`); cada destino de los grafos de navegación (nombre del recurso); cada hoja mostrada y su resultado (`requestKey`, `SheetResult`); app en primer y segundo plano (`registerActivityLifecycleCallbacks`); push recibido (`withAlert`); push borrados por el servidor (`onDeletedMessages`); enlace `/scan` recibido (`valid`, `signedIn`); las llamadas remotas que van bien (`operation`, `ms`).

- [ ] **Step 1: Tests**: `identifiersNeverReachTheTrail` (`trailPropsOf(mapOf("invitationID" to "x", "organizationID" to "y", "flowInstanceId" to "z", "flow" to "signin")) == mapOf("flow" to "signin")`); `eventsAreCopiedWithoutAMixpanelToken`; `anExcludedAccountLeavesNoTrail` (`Analytics.accountEntered("a@devices.kamleon.com")` y `track` → lista vacía).
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** y tests de interfaz → PASS.
- [ ] **Step 5: Commit** `Keep a trail of what happened before a failure`.

### Task 6: Claves de contexto (punto 3) y guardarraíl

**Files:**
- Create: `diagnostics/ContextKeys.kt`
- Modify: `application/MyApplication.kt`, `analytics/Analytics.kt` (`screen`), `activities/MainActivity.kt`, `fragments/TabFragment.kt`
- Test: `diagnostics/ContextKeysTest.kt`, `diagnostics/CrashlyticsBoundaryTest.kt`

**Interfaces:**
- Produces: `internal fun contextKeys(signedIn: Boolean, emailVerified: Boolean, online: Boolean, language: String, notifications: Boolean, camera: Boolean): Map<DiagKey, String>`; `fun refreshContext(context: Context)`.

`environment` = `BuildConfig.ANALYTICS_ENVIRONMENT`; `language` = `R.string.analytics_app_language`; `screen` se actualiza en `Analytics.screen` y en cada destino de navegación; `signed_in` se publica como `"true"`/`"false"` y `network` como `"online"`/`"offline"`. `network` se actualiza al cambiar `NetworkMonitor.status`; sesión con `FirebaseAuth.addAuthStateListener`; idioma en `onConfigurationChanged`; permisos al volver a primer plano. Se conservan `package_name`, `version_code`, `version_name` y `app_version`, ahora a través de `Diagnostics`.

- [ ] **Step 1: Tests**: `contextSaysTheStateWithoutSayingWho` (conjunto exacto de claves; `signed_in=true`, `network=offline`) y `onlyTheDiagnosticsPackageTalksToCrashlytics` (recorre `src/main/java`; `FirebaseCrashlytics` solo en `diagnostics/`, y `setUserId` en ningún sitio).
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base**, `:app:assembleProdRelease`, tests de interfaz (incluido `NoUsageTrackingByGoogleTest`) → PASS.
- [ ] **Step 5: Commit** `Say what state the app was in when it failed`.

### Task 7: Una muestra mal formada no bloquea las demás (error A)

**Files:**
- Create: `repositories/MeasureSync.kt`
- Modify: `repositories/{FirestoreDataSource,MeasuresRepository}.kt`, `viewmodels/MainViewModel.kt`, `constants/PreferenceConstants.kt`, `utils/SharedPrefUtil.kt`
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/MeasureSyncTest.kt`

**Interfaces — Produces:**

```kotlin
data class FetchedMeasures(val measures: List<MeasureData>, val oldestSkipped: Long?)
internal fun fetchAfter(newestStored: Long, retryFrom: Long?, now: Long): Long
internal fun mergeMeasures(stored: List<MeasureData>, fetched: List<MeasureData>): MergedMeasures
data class MergedMeasures(val all: List<MeasureData>, val fresh: List<MeasureData>)   // all: de la más reciente a la más antigua
```

- Cada documento se convierte por separado con `parseReporting(Operation.MeasuresFetch, …)`. Si **ninguno** se puede leer y había alguno, la respuesta sigue siendo `Failure`, como hoy.
- `oldestSkipped` es el `analysisDate` más antiguo de los omitidos; se guarda en `PREF_MEASURES_RETRY_FROM` y se borra cuando no se omite ninguno. `removeUser()` lo limpia.
- `fetchAfter` devuelve `min(newestStored, retryFrom - 1)`; ignora un `retryFrom` de más de 30 días (`RETRY_WINDOW_MS`).
- `fresh` excluye lo que ya está guardado, comparando `analysisDate` (el `id` es autogenerado: sin esto se duplicarían). Solo `fresh` se inserta.
- `MainViewModel` publica `all` y como última muestra `all.first()`.

- [ ] **Step 1: Tests**: `aBadSampleIsAskedForAgain` (`fetchAfter(500, 300, now) == 299`), `anOldBadSampleIsGivenUp` (`retryFrom` de hace 31 días → `newestStored`), `refetchedSamplesAreNotDuplicated` (guardadas 500 y 200; llegan 500 y 300 → `fresh` = [300]), `theLatestStaysTheNewest` (`all.first().analysisDate == 500`).
- [ ] **Step 2: Ejecutar** `./gradlew :app:testDevelopmentDebugUnitTest --tests '*MeasureSyncTest'` → no compila.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Keep fetching samples when one of them cannot be read`.

### Task 8: Rutas e identificadores de las medias (errores D, E, F)

**Files:**
- Create: `database/AverageKeys.kt`
- Modify: `database/{AverageDailyMeasureData,AverageDailyMeasureDatabase}.kt`, `repositories/RealtimeDataSource.kt`, `di/AppModule.kt`, `app/schemas/…AverageDailyMeasureDatabase/3.json` (generado)
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/AverageKeysTest.kt`, `app/src/androidTest/java/com/dynatech2012/kamleonuserapp/AverageDailyMigrationTest.kt`

**Interfaces — Produces:** `internal fun dailyAverageId(year: Int, month: Int, day: Int): String` (`"%04d%02d%02d"`, `Locale.ROOT`); `internal fun twoDigits(value: Int): String`; `val AVERAGE_DAILY_MIGRATION_2_3: Migration`; `class MissingAverageException : Exception`.

- La migración ejecuta `UPDATE AverageDailyMeasureData SET id = printf('%04d%02d%02d', year, month, day)`. El ID mensual ya es único: no se toca.
- Un `DataSnapshot` que no existe lanza `MissingAverageException`; en `averagesResult` no cuenta como fallo (si todos faltan, `Success` vacío) y solo deja rastro.
- Las filas ya sobrescritas se recuperan con la tarea 9.

- [ ] **Step 1: Tests**: `theEleventhOfJanuaryIsNotTheFirstOfNovember` (`assertNotEquals(dailyAverageId(2026,1,11), dailyAverageId(2026,11,1))`), `pathsUseLatinDigitsInAnyLanguage` (con `Locale.setDefault(Locale.forLanguageTag("ar-EG"))`, `twoDigits(3) == "03"`; restaurar el locale), `missingDaysAreNotAFailure` (en `AveragesResultTest`), y `theMigrationKeepsEveryRowWithItsNewId` (crea la base v2 con el SQL de `2.json`, inserta dos filas, abre con Room y la migración, lee 2 filas con IDs `20260111` y `20261102`).
- [ ] **Step 2: Ejecutar** unitarios e instrumentado → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** e instrumentados en `emulator-5556` → PASS.
- [ ] **Step 5: Commit** `Give every daily average its own id and path`.

### Task 9: Las medias pendientes no se pierden (error B)

**Files:**
- Create: `repositories/PendingAverages.kt`
- Modify: `repositories/MeasuresRepository.kt`, `utils/SharedPrefUtil.kt`, `constants/PreferenceConstants.kt`
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/PendingAveragesTest.kt`

**Interfaces:**
- Consumes: `MergedMeasures.fresh`, `dailyAverageId`, `MissingAverageException`.
- Produces: `interface PendingAverages { fun days(): Set<LocalDate>; fun add(days: Set<LocalDate>); fun remove(days: Set<LocalDate>) }` (y lo mismo para meses con `YearMonth`); `internal fun <T : Comparable<T>> periodsToFetch(pending: Set<T>, measured: Set<T>, stored: Set<T>, limit: Int = 90): List<T>`.

- `periodsToFetch` = `pending ∪ (measured − stored)`, los más recientes primero, hasta 90 por carga. Así se recupera también lo perdido antes de esta versión.
- Los días y meses de `fresh` se anotan como pendientes **antes** de guardar las muestras, y se quitan solo cuando su media llega.
- Se guardan en preferencias; `removeUser()` las limpia. Desaparece `newMeasuresFS`.

- [ ] **Step 1: Tests**: `aDayWhoseAverageFailedIsAskedAgainAfterARestart` (pendiente persiste en un `FakePendingAverages` y vuelve a pedirse), `daysWithSamplesAndNoAverageAreRecovered`, `aNewSampleRefreshesAnExistingAverage`, `atMostNinetyPeriodsPerLoadNewestFirst`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Remember the averages still to be fetched`.

### Task 10: Nada del usuario anterior tras cerrar sesión (error G)

**Files:**
- Create: `repositories/SessionData.kt`
- Modify: `repositories/{MeasuresRepository,SessionCleaner}.kt`, `di/AppModule.kt`
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/SessionDataTest.kt`

**Interfaces — Produces:** `@Singleton class SessionData @Inject constructor()` con `fun epoch(): Int`, `suspend fun clear(block: suspend () -> Unit)` (cambia de época y borra bajo un `Mutex`) y `suspend fun write(epoch: Int, block: suspend () -> Unit): Boolean` (no ejecuta y devuelve false si la época cambió).

Cada carga toma la época al empezar; todas sus escrituras (muestras, medias, pendientes, marca de reintento) pasan por `write`. `SessionCleaner` borra base y preferencias dentro de `clear`. Una escritura descartada deja rastro `session.logout`.

- [ ] **Step 1: Tests**: `aWriteFromBeforeTheLogoutIsDropped`, `aWriteOfTheCurrentSessionHappens`, `aWriteCannotSlipInWhileClearing` (`runTest` con `clear` suspendido: la escritura espera y no se ejecuta).
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Drop what a finished session was still loading`.

### Task 11: Contraseña sin sesión y foto de cámara (errores C, H, I)

**Files:**
- Create: `utils/PendingPhoto.kt`
- Modify: `repositories/UserRepository.kt`, `views/settings/PasswordSheet.kt`, `activities/MainActivity.kt`
- Test: `app/src/test/java/com/dynatech2012/kamleonuserapp/SignedInActionTest.kt`, `app/src/androidTest/java/com/dynatech2012/kamleonuserapp/PendingPhotoTest.kt`

**Interfaces — Produces:** `class NoSignedInUserException : Exception`; `internal suspend fun <U : Any> asSignedIn(user: U?, action: suspend (U) -> Unit)`; `class PendingPhoto { var uri: Uri?; fun save(out: Bundle); fun restore(saved: Bundle?) }`.

- `changePwd` usa `asSignedIn` dentro del gate: sin usuario devuelve `Failure`.
- `PasswordSheet` muestra `pwd_error_generic` (o el aviso de conexión) en lugar de `errorMessage`.
- `MainActivity` guarda y restaura la URI; si el resultado llega sin ella, `problem(photo.prepare, UNAVAILABLE)` y no hace nada.

- [ ] **Step 1: Tests**: `withoutAUserNothingIsDoneAndItFails` (`assertThrows(NoSignedInUserException)`, acción no ejecutada) y `thePhotoAddressSurvivesTheActivity` (`save` en un `Bundle`, `restore` en otro `PendingPhoto`, misma URI).
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** e interfaz → PASS.
- [ ] **Step 5: Commit** `Fail a password change without a session and keep the camera photo`.

### Task 12: Documentación y comprobación real

**Files:**
- Create: `docs/runbooks/crash-reporting.md`
- Modify: `docs/runbooks/android-logging.md`, `docs/runbooks/error-codes.md`, `AGENTS.md`

El runbook contiene: qué se envía y qué no; tabla de operaciones, problemas y claves (contrato con iOS); reglas de `reportingOf`; cómo leer un informe (clave `last_failure`, rastro, agrupación por el marco `kamleon.<operación>`); límites (64 claves, 64 kB de rastro, 8 errores controlados, envío al siguiente arranque); qué revisar en la consola (alertas por correo de incidencias nuevas y regresiones, Android Vitals) y que sin Analytics no hay *breadcrumbs* automáticos.

- [ ] **Step 1: Escribir** la documentación; en `android-logging.md`, sustituir «No añadir un árbol de producción…» por la referencia al runbook (el árbol sigue sin existir).
- [ ] **Step 2: Comprobación real en release.** Con cambios temporales que no se commitean (firma de depuración para `developmentRelease` y un disparador que provoca un `Diagnostics.failure` y después un *crash*): instalar en `emulator-5556`, disparar, reabrir la app, y revertir (`git status` limpio salvo `.idea/`).
- [ ] **Step 3: Pedir al usuario** que mire en la consola de `kamleon-development`: la incidencia no fatal agrupada como `kamleon.<operación>`, el *crash* con líneas legibles (mapping subido), el rastro y las claves, y si siguen apareciendo «usuarios sin fallos» y alertas de velocidad sin Analytics. Anotar el resultado en el runbook.
- [ ] **Step 4: Commit** `Document crash reporting for support`.

## Fuera de alcance

Los dos puntos «pendientes de confirmar», NDK (`firebase-crashlytics-ndk`), exportación a BigQuery, códigos de error 3xx visibles para el usuario (tabla compartida con web e iOS) y la réplica en iOS, que debe usar los mismos nombres.
