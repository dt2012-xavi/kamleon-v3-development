# Informes de errores, segunda tanda — Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** cerrar los detalles aplazados de la primera tanda y los cuatro problemas anteriores, y que Crashlytics agrupe los errores capturados por operación.

**Architecture:** sin piezas nuevas salvo dos interfaces que permiten probar `MeasuresRepository` sin Firebase. El resto son correcciones dentro de `diagnostics/`, `repositories/` y dos pantallas.

**Tech Stack:** Kotlin, Firebase Crashlytics 20.1.1, Room, Hilt, JUnit.

**Spec:** respuestas del usuario (2026-12-04) a las preguntas sobre los detalles aplazados: cuentas devices, ignorarlas; clave `screen` con la clasificación de la web; incluir los cuatro problemas anteriores; hacer todo antes de fusionar. Y captura de la consola: el error de prueba se agrupa como `MyApplication.onCreate$lambda$1`, no como `kamleon.qr.link`. Base: [plan de la primera tanda](2026-12-04-crashlytics-observability.md) y `docs/runbooks/crash-reporting.md`.

## Global Constraints

- Las restricciones de la primera tanda siguen valiendo: nada identificativo ni mensajes de excepciones capturadas, sin `setUserId`, sin Google Analytics, sin dependencias nuevas, sin textos visibles nuevos, Crashlytics solo dentro de `diagnostics/`.
- Sin interruptores, consentimientos ni identificadores.
- Trabajar en el worktree `codex/gradle-modernization`. Sin merge ni push sin que el usuario lo pida. No tocar `.idea/`, `google-services.json` ni `local.properties`.
- Verificación base: `./gradlew :app:assembleDevelopmentDebug :app:testDevelopmentDebugUnitTest :app:lintDevelopmentDebug`. Interfaz en `ANDROID_SERIAL=emulator-5556`.

## Fuera de este plan

- Cuentas `@devices.kamleon.com`: nunca inician sesión; se quedan como están (sin eventos en el rastro).
- Perfil con un valor desconocido (necesita que la web confirme los valores) e invitación aceptada a medias (probablemente cambio en el servidor).

## Review Focus

- Dos cargas de muestras a la vez: ninguna muestra queda duplicada. → Task 3.
- Cierre de sesión con una carga a medias: no quedan avisos falsos `NOT_SIGNED_IN` de medias. → Task 3.
- El servidor tarda en recalcular una media: se vuelve a pedir en la carga siguiente. → Task 4.
- Aceptar una invitación mientras se cierra la hoja: la cancelación no se convierte en fallo. → Task 5.
- Crashlytics no se puede crear: la app arranca igual. → Task 7.

---

### Task 1: Agrupar por operación en la consola

**Files:**
- Modify: `diagnostics/FailureReporting.kt`, `diagnostics/Diagnostics.kt`, `docs/runbooks/crash-reporting.md`
- Test: `diagnostics/DiagnosticsTest.kt`

**Interfaces — Produces:** `internal fun operationFrame(operation: Operation, code: String): StackTraceElement`: clase `com.dynatech2012.kamleonuserapp.op.<operation.id con . cambiado por _>`, método `<code>`, fichero `Operation.kt`, línea 1. Lo usan `sanitized` y `Diagnostics.problem`.

Crashlytics atribuye cada incidencia al primer marco **del paquete de la app** y salta el marco `kamleon.*`.

- [ ] **Step 1: Test** `theFirstFrameIsInTheAppPackageAndNamesTheOperation`: tras `failure(Operation.QrLink, IllegalStateException())`, `stackTrace[0].className == "com.dynatech2012.kamleonuserapp.op.qr_link"`; lo mismo para `problem`. Actualizar la aserción de `aCapturedMessageNeverLeaves`.
- [ ] **Step 2: Ejecutar** `./gradlew :app:testDevelopmentDebugUnitTest --tests '*DiagnosticsTest'` → FAIL.
- [ ] **Step 3: Implementar** y actualizar «Cómo leer un informe».
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Group handled failures by what the app was doing`.

### Task 2: `MeasuresRepository` bajo test

**Files:**
- Create: `repositories/MeasureSources.kt`; test `app/src/test/java/com/dynatech2012/kamleonuserapp/MeasuresRepositoryTest.kt` y `FakeMeasureSources.kt`
- Modify: `repositories/{MeasuresRepository,FirestoreDataSource,RealtimeDataSource}.kt`, `di/AppModule.kt`

**Interfaces — Produces:**

```kotlin
interface MeasureSource { suspend fun getUserMeasuresNoPag(userId: String?, lastDate: Long?): Response<FetchedMeasures> }
interface AverageSource {
    suspend fun getDaysAverages(userId: String?, dayArray: List<LocalDate>, onMissing: (LocalDate) -> Unit = {}): Response<ArrayList<AverageDailyMeasureData>>
    suspend fun getMonthsAverages(userId: String?, monthArray: List<LocalDate>, onMissing: (LocalDate) -> Unit = {}): Response<ArrayList<AverageMonthlyMeasureData>>
}
```

Sin cambios de comportamiento. Las bases se falsean con sus tres DAO.

- [ ] **Step 1: Tests** que fijan lo actual: `newSamplesAreSavedAndTheirAveragesOwed`, `aDroppedLoadSavesNothing` (época anterior a `SessionData.clear` → base y pendientes vacíos), `aSkippedSampleLeavesTheRetryMark`, `anAverageThatArrivesIsNoLongerOwed`, `anOldMissingAverageIsGivenUp`.
- [ ] **Step 2: Ejecutar** → no compila.
- [ ] **Step 3: Implementar** las interfaces.
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Put the measure sync under test`.

### Task 3: Muestras sin duplicados, sin huecos y sin restos de la sesión anterior

**Files:**
- Modify: `repositories/{MeasuresRepository,MeasureSync,FirestoreDataSource}.kt`
- Test: `MeasuresRepositoryTest.kt`, `MeasureSyncTest.kt`

- Dentro de `session.write`, antes de insertar, se vuelve a leer la base y se descartan las muestras cuyo `analysisDate` ya esté: dos cargas a la vez no duplican.
- La consulta deja de sumar 1 ms (`> lastDate`), y `fetchAfter` devuelve `retryFrom - 1`. La más reciente puede volver a llegar; ya se filtra.
- Si la época ya no es la actual, las tres funciones de carga devuelven éxito vacío sin llamar al servidor, y una escritura descartada vacía `stored` y `lastDateLong`.

- [ ] **Step 1: Tests**: `twoLoadsAtOnceDoNotDuplicateASample` (dos repositorios sobre la misma base falsa leen antes de que ninguno guarde → una fila), `aFinishedSessionAsksForNoAverages` (cero llamadas a `AverageSource`), `aSampleOneMillisecondLaterIsFetched` (la fuente falsa filtra `> lastDate`), y actualizar `aBadSampleIsAskedForAgain` a `now - 701`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Keep the sample sync free of duplicates, gaps and old sessions`.

### Task 4: No dar por buena una media recién cambiada

**Files:**
- Modify: `repositories/{MeasuresRepository,PendingAverages}.kt`
- Test: `MeasuresRepositoryTest.kt`

**Interfaces — Produces:** `internal fun isSettled(newestSample: Long, now: Long): Boolean` con `AVERAGE_SETTLE_MS = 10 * 60 * 1000L`; `MeasuresRepository` recibe `now: () -> Long = System::currentTimeMillis`.

Una media recibida se guarda siempre, pero su día o mes solo deja de estar pendiente si la muestra más reciente de ese periodo tiene al menos 10 minutos. Los 10 minutos son una estimación del tiempo que tarda el servidor.

- [ ] **Step 1: Tests**: `anAverageOfASampleJustTakenIsAskedForAgain`, `anAverageOfASettledSampleIsNot`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Ask again for an average the server may still be computing`.

### Task 5: Las cancelaciones no son fallos

**Files:**
- Create: `diagnostics/BestEffort.kt`
- Modify: `diagnostics/FailureReporting.kt`, `repositories/InvitationsDataSource.kt`
- Test: `diagnostics/CancellationTest.kt`

**Interfaces — Produces:** `internal suspend fun bestEffort(operation: Operation, block: suspend () -> Unit)`: deja pasar `CancellationException`; cualquier otra excepción va a `Diagnostics.failure`.

- `reportingOf` devuelve `IGNORE` para `CameraControl.OperationCanceledException`, sola o como causa de una `ExecutionException` (la linterna).
- Los cuatro `runCatching` de `InvitationsDataSource` (`markRead`, limpiar roles, reconstruir `member`, nombre) usan `bestEffort`.

- [ ] **Step 1: Tests**: `aReplacedTorchRequestIsNotAFailure`, `aCancellationGoesThrough`, `aFailedStepIsReportedAndSwallowed`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Tell a cancellation from a failure`.

### Task 6: Una sesión terminada, un registro

**Files:**
- Modify: `network/{NetworkGate,SessionWatcher}.kt`, `di/AppModule.kt`, `viewmodels/AuthViewModel.kt`
- Test: `app/src/test/java/com/kamleonapp/NetworkGateTest.kt`, `app/src/androidTest/…/SessionReportingTest.kt`

**Interfaces — Produces:** `NetworkGate(onSessionEnded: (Operation, Exception) -> Unit)`; `SessionWatcher.report(operation: Operation, failure: Exception)`, que registra `session.ended` con `Detail.SOURCE to operation`.

- Si el fallo termina la sesión, el gate no llama a `onCallFailed`: solo avisa al vigilante.
- `AuthViewModel.report(code, e)` deja de registrar: fija la clave `error_code` y anota `session code` en el rastro. Solo la excepción inesperada de `guardedStartup` sigue registrándose como `session.startup`.

- [ ] **Step 1: Tests**: `aFailureThatEndsTheSessionIsReportedOnlyAsThat` (lista de fallos vacía, un aviso con su operación) y adaptar `SessionReportingTest`.
- [ ] **Step 2: Ejecutar** → FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** y tests de interfaz → PASS.
- [ ] **Step 5: Commit** `Record an ended session once`.

### Task 7: La app arranca aunque Crashlytics falle

**Files:**
- Modify: `diagnostics/CrashlyticsBackend.kt`
- Test: `diagnostics/CrashlyticsBackendTest.kt`

**Interfaces — Produces:** `class CrashlyticsBackend(create: () -> FirebaseCrashlytics = FirebaseCrashlytics::getInstance)`, que no llama a `create` hasta el primer uso (ya protegido por `Diagnostics`).

- [ ] **Step 1: Test** `aCrashlyticsThatCannotBeCreatedStopsNothing`: construir con `{ error("down") }`, `init`, `trail`, `failure` sin excepción.
- [ ] **Step 2: Ejecutar** → no compila.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Start even when Crashlytics cannot`.

### Task 8: Un solo nombre para cada pantalla

**Files:**
- Create: `diagnostics/ScreenNames.kt`
- Modify: `diagnostics/Trail.kt`, `analytics/Analytics.kt`, `docs/runbooks/crash-reporting.md`
- Test: `diagnostics/ScreenNamesTest.kt`

**Interfaces — Produces:** `internal fun screenNameOf(section: String, view: String?): String` (`section/view`, o `section`) y `internal fun screenNameOfDestination(destination: String): String?`.

| Destino | Nombre |
|---|---|
| `splashFragment` | `startup/splash` |
| `loginFragment` | `access/login` |
| `registerFragment` | `access/register` |
| `onboardingFragment` | `access/onboarding` |
| `privacyFragment` | `access/privacy` |
| `forgotPwdFragment` | `access/forgot-password` |
| `homeFragment` | `home` |
| `analyticFragment` | `my-data/overview` |
| `graphicsFragment` | `my-data/metric-detail` |
| `settingFragment` | `account/profile` |
| `tutorialFragment` | `tutorial` |
| `tabFragment` | ninguno: lo dicen sus pestañas |

El escáner es `qr-scan`, como en la analítica. Un destino que no esté en la tabla conserva su nombre. Rastro (`screen <nombre>`) y clave `screen` usan lo mismo.

- [ ] **Step 1: Tests**: `everyDestinationOfTheGraphsHasAName` (lee los XML de `src/main/res/navigation` y comprueba que cada `fragment` está en la tabla), `analyticsAndNavigationAgree` (para Home, resumen, detalle y ajustes).
- [ ] **Step 2: Ejecutar** → no compila.
- [ ] **Step 3: Implementar** y documentar la tabla en el runbook.
- [ ] **Step 4: Verificación base** → PASS.
- [ ] **Step 5: Commit** `Name each screen the same way everywhere`.

### Task 9: Comprobación final antes de fusionar

**Files:**
- Modify: `docs/runbooks/crash-reporting.md`

- [ ] **Step 1:** `:app:assembleProdRelease`, `:datepicker:testDebugUnitTest`, verificación base y todos los tests de interfaz → PASS.
- [ ] **Step 2: Release de prueba** como en la primera tanda (cambios temporales sin commit): provocar un `Diagnostics.failure` en `emulator-5556` y comprobar la subida (código 200).
- [ ] **Step 3: Con la sesión del usuario** en `emulator-5554` (instalar `developmentDebug` con `versionCode` 2033 temporal, sin commit): abrir, volver dos veces a la app y comprobar en Logcat que las muestras y medias cargan sin fallos, que la segunda carga no vuelve a pedir lo mismo y que las gráficas muestran datos. Solo lectura de la cuenta.
- [ ] **Step 4: Pedir al usuario** que confirme en la consola, filtrando por «Errores recuperables», que el error nuevo aparece como `qr_link`.
- [ ] **Step 5:** Anotar en el runbook lo confirmado: líneas legibles, claves, rastro y «usuarios sin bloqueos» disponibles sin Analytics (2026-12-04). Las alertas de velocidad siguen sin confirmar.
- [ ] **Step 6: Commit** `Record what the console shows`. Merge y push solo cuando el usuario lo pida.
