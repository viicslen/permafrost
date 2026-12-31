package io.github.viicslen.permafrost

import io.github.viicslen.permafrost.data.ManagedApp
import io.github.viicslen.permafrost.data.NewApps
import io.github.viicslen.permafrost.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test
    fun `engine watches every listed app but only freezes the automatic ones`() {
        val config = Settings(apps = listOf(ManagedApp("a"), ManagedApp("b", autoFreeze = false))).engineConfig()
        assertEquals(listOf("a", "b"), config.packages)
        assertEquals(listOf("a"), config.autoFreezePackages)
    }

    @Test
    fun `engine only restores what Permafrost changed`() {
        val config = Settings(
            apps = listOf(
                ManagedApp("untouched"),
                ManagedApp("limited by us", limitBackground = true, disabledListeners = listOf("a/.Listener")),
                ManagedApp("limited before", limitBackground = true, limitedBefore = true),
                ManagedApp("lifted by us", limitedBefore = true),
            ),
        ).engineConfig()
        assertEquals(mapOf("limited by us" to false, "lifted by us" to true), config.limitsBefore)
        assertEquals(listOf("a/.Listener"), config.disabledListeners)
    }

    @Test
    fun `engine reports new apps unless they are skipped`() {
        assertTrue(Settings(newApps = NewApps.ADD).engineConfig().reportNewApps)
        assertTrue(Settings(newApps = NewApps.ASK).engineConfig().reportNewApps)
        assertFalse(Settings(newApps = NewApps.SKIP).engineConfig().reportNewApps)
    }
}
