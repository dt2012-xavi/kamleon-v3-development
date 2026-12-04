# Deferred Minors Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close the five minors deferred from the crash-reporting follow-ups.

**Architecture:** The fixes stay inside `MeasuresRepository` and its helpers (session-tagged cache, injected clock, two rules for averages), one query operator in `FirestoreDataSource`, and `bestEffort`.

**Tech Stack:** Kotlin, coroutines, Firestore, Room, SharedPreferences, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-04-deferred-minors-design.md`

## Global Constraints

- Work in the worktree of branch `codex/gradle-modernization` (from `51174d3`). Both this plan and the spec are copied there; the untracked copies in the main checkout are removed before any merge.
- Stage only `app/src` and `docs`. Never `.idea`. Commits end with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. No merge, no push.
- Averages settle after 10 minutes (`AVERAGE_SETTLE_MS`); "recent" is the last 7 days (`AVERAGE_WAIT_DAYS`), both measured with the repository's `now()`.
- Never log identifiers or medical values; the trail keeps one line per batch.
- Paths below are relative to `app/src/main/java/com/dynatech2012/kamleonuserapp/`; unit tests live in `app/src/test/java/com/dynatech2012/kamleonuserapp/`.
- Unit tests: `./gradlew :app:testDevelopmentDebugUnitTest`.

## Review Focus

- A logout and a new login while a load is running: the new user never sees, nor loses, samples.
- A first install with a long history: only the last 7 days are read a second time.
- A server whose `num` excludes samples: re-reads happen only when a sample arrives, never on every load.
- A phone whose time zone changed: day and month grouping stays consistent between samples and averages.
- Preferences written by the current build (no "seen" entries): pending periods settle as before.

---

### Task 1: Cache of one session, one clock

**Files:** Modify `repositories/MeasuresRepository.kt`; Test `MeasuresRepositoryTest.kt`

**Interfaces:**
- Produces: private `fun cached(): List<MeasureData>` (empty unless saved by `session.epoch()`), private `fun keep(epoch: Int, samples: List<MeasureData>)` (synchronized; ignored when `epoch` is older than the saved one). `stored` and `lastDateLong` fields disappear. `recentDay()` derives from `now()`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun aStaleLoadDoesNotEmptyTheNewSessionsCache() = runTest {
    server.server = listOf(millisOf(longAgo))
    val answer = CompletableDeferred<Unit>()
    server.beforeAnswer = { answer.await() }
    val repository = repository()
    val old = repository.sessionEpoch()
    launch { repository.load(old) }
    runCurrent()
    session.clear { database.measures.rows.clear() }
    server.beforeAnswer = {}
    repository.load()
    answer.complete(Unit)
    advanceUntilIdle()
    server.server = emptyList()
    val kept = repository.getUserMeasuresFromFS("user", repository.sessionEpoch())
    assertEquals(1, kept.dataValue!!.all.size)
}

@Test fun theNextSessionDoesNotSeeThePreviousSamples() = runTest {
    server.server = listOf(millisOf(longAgo))
    val repository = repository()
    repository.load()
    session.clear { database.measures.rows.clear() }
    server.server = emptyList()
    val answer = repository.getUserMeasuresFromFS("user", repository.sessionEpoch())
    assertTrue(answer.dataValue!!.all.isEmpty())
}

@Test fun theRetryWindowFollowsTheRepositorysClock() = runTest {
    clock = 1_000_000_000L
    database.measures.rows += sampleAt(900_000_000L)
    mark.retryFrom = 500_000_000L
    server.server = listOf(600_000_000L)
    repository().load()
    assertTrue(database.measures.rows.any { it.analysisDate == 600_000_000L })
}
```

- [ ] **Step 2: Run the tests.** Expected: the three FAIL (new session's cache empty; previous sample present; skipped sample not fetched).
- [ ] **Step 3: Implement.** Tag the cache with the epoch read *before* the database or server call; a rejected write leaves the cache alone; pass `now()` to `fetchAfter`.
- [ ] **Step 4: Run the tests.** Expected: PASS, whole suite green.
- [ ] **Step 5: Commit** `Keep the sample cache to its session`

### Task 2: Do not read the newest sample again

**Files:** Modify `repositories/MeasureSync.kt`, `repositories/FirestoreDataSource.kt`; Test `MeasureSyncTest.kt`

**Interfaces:**
- Produces: `internal fun queryStart(lastDate: Long?): Date`, replacing `queryAfter`; the query uses `whereGreaterThanOrEqualTo`.

- [ ] **Step 1: Replace the `queryAfter` test**

```kotlin
/** Samples are told apart by the millisecond: asking from the next one loses none and repeats none. */
@Test fun theQueryStartsAtTheMillisecondAfterTheNewest() = assertEquals(1001L, queryStart(1000).time)
@Test fun withNothingStoredItStartsAtTheBeginning() = assertEquals(0L, queryStart(null).time)
```

- [ ] **Step 2: Run.** Expected: compilation FAIL, `queryStart` unresolved.
- [ ] **Step 3: Implement** both changes; `null` and `0` both give `Date(0)`.
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `Stop reading the newest sample on every load`

### Task 3: A sample that arrives late

**Files:** Modify `repositories/PendingAverages.kt`, `repositories/PrefsPendingAverages.kt`, `constants/PreferenceConstants.kt`, `repositories/MeasuresRepository.kt`; Test `PendingAveragesTest.kt`, `MeasuresRepositoryTest.kt`

**Interfaces:**
- Produces on `PendingAverages`: `daysSeen(): Map<LocalDate, Long>`, `markDaysSeen(days: Set<LocalDate>, at: Long)`, `monthsSeen(): Map<YearMonth, Long>`, `markMonthsSeen(months: Set<YearMonth>, at: Long)`; `removeDays`/`removeMonths` also drop the seen time.
- Produces: `encodeSeen(seen: Map<Any, Long>): String` (`period=millis`, comma separated), `decodeSeen(text: String?, parse: (CharSequence) -> T): Map<T, Long>` dropping unreadable entries. Keys `PREF_SEEN_AVERAGE_DAYS = "seenAverageDays"`, `PREF_SEEN_AVERAGE_MONTHS = "seenAverageMonths"`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// MeasuresRepositoryTest
@Test fun aSampleThatArrivesLateIsReadAgainAfterTheWait() = runTest {
    val day = today.minusDays(2)
    server.server = listOf(millisOf(day))
    averages.known = setOf(day)
    val repository = repository()
    repository.load()
    repository.getUserDailyAverages("user", repository.sessionEpoch())
    assertEquals(setOf(day), pending.days())
    clock += 11 * 60 * 1000
    repository.getUserDailyAverages("user", repository.sessionEpoch())
    assertTrue(pending.days().isEmpty())
}

@Test fun anOldSampleThatArrivesIsNotNotedAsSeen() = runTest {
    server.server = listOf(millisOf(longAgo))
    repository().load()
    assertTrue(pending.daysSeen().isEmpty())
}

// PendingAveragesTest
@Test fun seenTimesSurviveEncodingAndBadOnesAreDropped() =
    assertEquals(
        mapOf(monday to 5L),
        decodeSeen(encodeSeen(mapOf(monday to 5L)) + ",junk,2026-12-01=x", LocalDate::parse)
    )
```

Update `anAverageOfASettledSampleIsNot`: add `clock += 11 * 60 * 1000` between `load()` and the average read (the sample is now also waited for from the moment it was seen).

- [ ] **Step 2: Run.** Expected: compilation FAIL on the new members.
- [ ] **Step 3: Implement.** When fresh samples are saved, mark seen (at `now()`) the days and months of those with `analysisDate` in the recent window. A period settles when `isSettled(max(newest sample, seen), now())`. `FakePendingAverages` gets the four members.
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `Wait for the average of a sample that arrives late`

### Task 4: Look for what is missing when a sample arrives

**Files:** Modify `repositories/PendingAverages.kt`, `repositories/MeasuresRepository.kt`; Test `PendingAveragesTest.kt`, `MeasuresRepositoryTest.kt`

**Interfaces:**
- Produces: `internal fun <T> lacking(samples: Map<T, Int>, averaged: Map<T, Int>): Set<T>`: the periods whose average counts fewer samples than the phone has, or is missing.

- [ ] **Step 1: Write the failing tests**

```kotlin
// PendingAveragesTest
@Test fun anAverageThatCountsFewerSamplesIsLacking() =
    assertEquals(setOf(monday, tuesday), lacking(mapOf(monday to 2, tuesday to 1), mapOf(monday to 1)))

@Test fun anAverageThatCountsThemAllIsNot() =
    assertTrue(lacking(mapOf(monday to 2), mapOf(monday to 3)).isEmpty())

// MeasuresRepositoryTest
private suspend fun storeDay(day: LocalDate, samples: Int, counted: Int) {
    repeat(samples) { database.measures.rows += sampleAt(millisOf(day) + it) }
    database.source.saveAverageDailyMeasures(arrayListOf(
        AverageDailyMeasureData(70.0, 1f, 80, 60, 10.0, counted, 1.01f, 200.0, day.year, day.monthValue, day.dayOfMonth, millisOf(day))
    ))
}

@Test fun aNewSampleBringsBackARecentAverageThatFellShort() = runTest {
    val short = today.minusDays(3)
    storeDay(short, samples = 2, counted = 1)
    server.server = listOf(noon)
    repository().load()
    assertTrue(short in pending.days())
    assertTrue(YearMonth.from(short) in pending.months())
}

@Test fun aRecentDayMarkedAbsentIsAskedForAgain() = runTest {
    val absent = today.minusDays(3)
    database.measures.rows += sampleAt(millisOf(absent))
    pending.markAbsentDays(setOf(absent))
    server.server = listOf(noon)
    repository().load()
    assertTrue(absent in pending.days())
    assertTrue(absent !in pending.absentDays())
}

@Test fun anOldShortAverageIsLeftAlone() = runTest {
    storeDay(longAgo, samples = 2, counted = 1)
    server.server = listOf(noon)
    repository().load()
    assertTrue(longAgo !in pending.days())
}

@Test fun withNoNewSampleNothingIsReviewed() = runTest {
    storeDay(today.minusDays(3), samples = 2, counted = 1)
    repository().load()
    assertTrue(pending.days().isEmpty())
}
```

- [ ] **Step 2: Run.** Expected: `lacking` unresolved; after adding the signature, the repository tests for the short and absent days FAIL.
- [ ] **Step 3: Implement.** Inside the same `session.write`, only when there are fresh samples: days from the recent window, and the months containing those days (counting all the phone's samples of each month); stored averages give `num`; add the lacking periods to pending and forget them as absent. These periods are not marked seen.
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `Review the recent averages when a sample arrives`

### Task 5: Optional steps absorb serious errors too

**Files:** Modify `diagnostics/BestEffort.kt`; Test `diagnostics/CancellationTest.kt`

**Interfaces:**
- Consumes: `Diagnostics.failure(operation, error: Throwable)`.
- Produces: unchanged signature of `bestEffort`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun anOptionalStepAbsorbsAMissingClass() = runTest {
    bestEffort(Operation.InvitationsName) { throw NoClassDefFoundError("gone") }
}

@Test fun aFailureOfTheMachineItselfStillGoesUp() = runTest {
    val thrown = runCatching { bestEffort(Operation.InvitationsName) { throw OutOfMemoryError() } }.exceptionOrNull()
    assertTrue(thrown is OutOfMemoryError)
}
```

The first also asserts the failure was recorded, as the existing `error("down")` test of this file does.

- [ ] **Step 2: Run.** Expected: the first FAILS with `NoClassDefFoundError`.
- [ ] **Step 3: Implement.** Rethrow `CancellationException` and `VirtualMachineError`; report any other `Throwable`. Update the KDoc.
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `Let optional steps survive a serious error`

### Task 6: Runbook and verification

**Files:** Modify `docs/runbooks/crash-reporting.md`

- [ ] **Step 1:** Next to the line about averages, say that optional steps record any error but cancellations and `VirtualMachineError` as non-fatal.
- [ ] **Step 2:** `./gradlew :app:assembleDevelopmentDebug :app:testDevelopmentDebugUnitTest` then, on its own, `./gradlew :app:lintDevelopmentDebug`, then `./gradlew :app:assembleProdRelease`. Expected: BUILD SUCCESSFUL, 0 test failures.
- [ ] **Step 3:** Instrumented suite on `emulator-5556`. Expected: all OK.
- [ ] **Step 4:** On `emulator-5554` (the user's session; temporary `versionCode = 2033`, restored afterwards): open, leave and return. Expected: the second load logs `got measures from FS size: 0`, no errors. This is the only check of the real query.
- [ ] **Step 5: Commit** `Record how optional steps report`
