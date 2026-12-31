package io.github.viicslen.permafrost.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineParsingTest {
    private val prefix = "12-31 11:21:33.119  1875  1934 I "

    @Test
    fun `reads a process start`() {
        val line = prefix + "am_proc_start: [0,21061,10590,com.rebtel.android,bound-service," +
            "{com.rebtel.android/androidx.work.impl.background.systemjob.SystemJobService}]"
        assertEquals(
            ProcessStart(0, 10590, "bound-service", "com.rebtel.android/androidx.work.impl.background.systemjob.SystemJobService"),
            parseProcessStart(line),
        )
    }

    @Test
    fun `reads a cause that contains a space and a process with a suffix`() {
        val start = parseProcessStart(prefix + "am_proc_start: [10,21640,1010343,a.b:projection,content provider,{a.b/a.b.Provider}]")
        assertEquals(ProcessStart(10, 1010343, "content provider", "a.b/a.b.Provider"), start)
    }

    @Test
    fun `ignores unrelated lines`() {
        assertNull(parseProcessStart("--------- beginning of events"))
        assertNull(parseScreenToggle(prefix + "power_screen_state: [1,0,0,0,137]"))
    }

    @Test
    fun `reads screen changes`() {
        assertEquals(true, parseScreenToggle(prefix + "screen_toggled: 1"))
        assertEquals(false, parseScreenToggle(prefix + "screen_toggled: 0"))
    }

    @Test
    fun `notices a saved package list but not other config files`() {
        assertTrue(isPackageListSaved(prefix + "commit_sys_config_file: [package,78]"))
        assertFalse(isPackageListSaved(prefix + "commit_sys_config_file: [package-user-0,92]"))
    }

    @Test
    fun `lists each app that paused a package once`() {
        val dump = """
            suspendingPackage=<0>root dialogInfo=null quarantined=false
            suspendingPackage=<0>com.sameerasw.essentials dialogInfo=SuspendDialogInfo: {mNeutralButtonAction = 1}
            suspendingPackage=com.sameerasw.essentials dialogInfo=null
        """.trimIndent()
        assertEquals(listOf("root", "com.sameerasw.essentials"), parseSuspenders(dump))
    }

    @Test
    fun `treats every background mode except allow as limited`() {
        assertFalse(parseBackgroundLimited("No operations.\nDefault mode: allow"))
        assertFalse(parseBackgroundLimited("RUN_ANY_IN_BACKGROUND: allow"))
        assertTrue(parseBackgroundLimited("RUN_ANY_IN_BACKGROUND: ignore; rejectTime=+3m ago"))
        assertTrue(parseBackgroundLimited("RUN_ANY_IN_BACKGROUND: default"))
    }

    @Test
    fun `gives up after the limit until the window passes`() {
        val budget = StopBudget(limit = 2, windowMillis = 100)
        assertTrue(budget.tryStop("a", 0))
        assertTrue(budget.tryStop("a", 50))
        assertFalse(budget.tryStop("a", 60))
        assertTrue(budget.tryStop("b", 60))
        assertTrue(budget.tryStop("a", 101))
    }
}
