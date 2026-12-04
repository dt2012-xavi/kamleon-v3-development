package com.dynatech2012.kamleonuserapp.diagnostics

class FakeBackend : CrashBackend {
    val lines = mutableListOf<String>()
    val keys = mutableMapOf<String, String>()
    val records = mutableListOf<Throwable>()
    val recordKeys = mutableListOf<Map<String, String>>()
    /** The keys as they stood when each failure was recorded: what Crashlytics keeps with it. */
    val keysAtRecord = mutableListOf<Map<String, String>>()

    override fun log(line: String) { lines += line }
    override fun setKey(name: String, value: String) { keys[name] = value }
    override fun record(error: Throwable, keys: Map<String, String>) {
        records += error
        keysAtRecord += this.keys.toMap()
        recordKeys += keys
    }

    /** Everything that would leave the phone, as one text. */
    fun everythingAsText(): String = buildString {
        lines.forEach { appendLine(it) }
        appendLine(keys.toString())
        recordKeys.forEach { appendLine(it.toString()) }
        records.forEach { appendLine(it.stackTraceToString()) }
    }
}
