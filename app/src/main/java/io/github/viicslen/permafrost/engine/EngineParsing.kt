package io.github.viicslen.permafrost.engine

data class ProcessStart(val userId: Int, val uid: Int, val cause: String, val component: String)

private val processStart = Regex("""am_proc_start\s*: \[(\d+),\d+,(\d+),[^,]*,([^,]*),(.*)]\s*$""")
private val screenToggle = Regex("""screen_toggled\s*: \[?(\d)]?\s*$""")
private val packageListSaved = Regex("""commit_sys_config_file\s*: \[package,""")
private val suspender = Regex("""suspendingPackage=(?:<\d+>)?(\S+)""")
private val backgroundMode = Regex("""^(?:RUN_ANY_IN_BACKGROUND|Default mode): (\w+)""", RegexOption.MULTILINE)

fun parseProcessStart(line: String): ProcessStart? {
    val (user, uid, cause, component) = processStart.find(line)?.destructured ?: return null
    return ProcessStart(user.toInt(), uid.toInt(), cause, component.removeSurrounding("{", "}"))
}

/** True when the screen turned on, false when it turned off, null for any other line. */
fun parseScreenToggle(line: String): Boolean? = screenToggle.find(line)?.let { it.groupValues[1] != "0" }

/** Android saves its package list after every install, update and removal. */
fun isPackageListSaved(line: String): Boolean = packageListSaved.containsMatchIn(line)

fun parseSuspenders(dump: String): List<String> =
    suspender.findAll(dump).map { it.groupValues[1] }.distinct().toList()

/** Android restricts an app in every mode except "allow", including an explicitly stored "default". */
fun parseBackgroundLimited(output: String): Boolean = backgroundMode.find(output)?.groupValues?.get(1).let { it != null && it != "allow" }

/** Stops the watcher from fighting something that keeps restarting an app. */
class StopBudget(private val limit: Int = 3, private val windowMillis: Long = 10 * 60_000L) {
    private val stops = mutableMapOf<String, List<Long>>()

    fun tryStop(packageName: String, now: Long): Boolean {
        val recent = stops[packageName].orEmpty().filter { now - it < windowMillis }
        val allowed = recent.size < limit
        stops[packageName] = if (allowed) recent + now else recent
        return allowed
    }
}
