package com.dynatech2012.kamleonuserapp.diagnostics

/** Where reports go; [CrashlyticsBackend] in the app. */
interface CrashBackend {
    fun log(line: String)
    fun setKey(name: String, value: String)
    fun record(error: Throwable, keys: Map<String, String>)
}

/**
 * The only way to Crashlytics: the trail of what happened, the failures the app handles and the state
 * it was in. Nothing that identifies a person, and no exception message, goes through here.
 *
 * [init] it once, in the Application. Every call is safe before that, and none ever throws: reporting
 * a failure must not cause another.
 */
object Diagnostics {
    private var backend: CrashBackend? = null
    private var isOnline: () -> Boolean = { true }

    /** How often each kind of failure happened in this process, and which were already recorded. */
    private val seen = HashMap<String, Int>()
    private val recorded = HashSet<String>()
    private var failures = 0

    @Synchronized
    fun init(backend: CrashBackend, isOnline: () -> Boolean) {
        this.backend = backend
        this.isOnline = isOnline
    }

    /** One line of what happened before a failure. */
    fun trail(event: String, props: Map<String, Any> = emptyMap()) = safely {
        it.log(line(event, props.map { (name, value) -> "$name=$value" }))
    }

    /** A remote call that worked. The averages are read one by one, so they note each batch instead. */
    fun call(operation: Operation, millis: Long) {
        if (operation != Operation.MeasuresDaily && operation != Operation.MeasuresMonthly) {
            trail("call ${operation.id} ok ${millis}ms")
        }
    }

    /** An exception the app handled. */
    fun failure(operation: Operation, error: Throwable, detail: Map<Detail, Any> = emptyMap()) = safely {
        val reporting = reportingOf(operation, error, isOnline())
        if (reporting == Reporting.IGNORE) return@safely
        val description = describe(operation, error)
        val details = detailsOf(detail)
        note(it, "fail", description, details)
        if (reporting == Reporting.RECORD) {
            // Set before recording: the keys are kept as they stand at that moment.
            errorCodeFor(operation, error)?.let { code -> it.setKey(DiagKey.ErrorCode.id, code) }
            record(it, description, details, operation) { sanitized(operation, error) }
        }
    }

    /** Something that went wrong without an exception. */
    fun problem(operation: Operation, problem: Problem, detail: Map<Detail, Any> = emptyMap()) = safely {
        val description = "${operation.id} ${problem.name}"
        val details = detailsOf(detail)
        note(it, "problem", description, details)
        record(it, description, details, operation) {
            val here = Throwable().stackTrace
            HandledFailure(description, null).also { failure ->
                failure.stackTrace = arrayOf(operationFrame(operation, problem.name)) + here
            }
        }
    }

    /** The state of the app, kept with every later report. */
    fun key(key: DiagKey, value: Any) = safely { it.setKey(key.id, value.toString()) }

    @Synchronized
    internal fun resetForTest() {
        backend = null
        isOnline = { true }
        seen.clear()
        recorded.clear()
        failures = 0
    }

    /**
     * The first time with its details; repeats only as they double. The trail holds 64 kB, and a
     * failure on every camera frame would push out everything that led to it.
     */
    private fun note(backend: CrashBackend, kind: String, description: String, details: Map<String, String>) {
        val times = (seen[description] ?: 0) + 1
        seen[description] = times
        if (times == 1) backend.log(line("$kind $description", details.map { (name, value) -> "$name=$value" }))
        else if (times and (times - 1) == 0) backend.log("repeat $times $description")
    }

    private fun record(
        backend: CrashBackend,
        description: String,
        details: Map<String, String>,
        operation: Operation,
        error: () -> Throwable
    ) {
        failures++
        backend.setKey(DiagKey.Failures.id, failures.toString())
        backend.setKey(DiagKey.LastFailure.id, description)
        // Crashlytics keeps only the latest few: a failure that repeats must not push out the rest.
        if (recorded.add(description)) backend.record(error(), mapOf("operation" to operation.id) + details)
    }

    private fun detailsOf(detail: Map<Detail, Any>): Map<String, String> = detail.entries.associate { (key, value) ->
        key.id to when (value) {
            is Number, is Boolean -> value.toString()
            is Enum<*> -> value.name
            else -> "redacted"
        }
    }

    private fun line(head: String, rest: List<String>) = (listOf(head) + rest).joinToString(" ")

    @Synchronized
    private fun safely(block: (CrashBackend) -> Unit) {
        val target = backend ?: return
        try {
            block(target)
        } catch (_: Throwable) {
            // Reporting is best effort.
        }
    }
}
