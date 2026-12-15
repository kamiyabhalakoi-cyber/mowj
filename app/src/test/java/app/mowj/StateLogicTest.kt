package app.mowj

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests for the pure helpers that drive the UI.
 * These run with `./gradlew :app:testDebugUnitTest` and in CI.
 */
class StateLogicTest {

    @Test
    fun `vpn state defaults to offline`() {
        val s = app.mowj.ui.UiState()
        assertEquals(app.mowj.ui.VpnState.OFFLINE, s.state)
    }

    @Test
    fun `selected server resolves from id`() {
        val nodes = app.mowj.ui.MowjViewModel.DEFAULT_SERVERS
        val s = app.mowj.ui.UiState(servers = nodes, selectedServerId = nodes[1].id)
        assertEquals("nl-ams-1", s.selectedServer?.id)
    }

    @Test
    fun `selected server is null for unknown id`() {
        val s = app.mowj.ui.UiState(
            servers = app.mowj.ui.MowjViewModel.DEFAULT_SERVERS,
            selectedServerId = "nope"
        )
        assertTrue(s.selectedServer == null)
    }

    @Test
    fun `accent palette shifts primary hue away from teal`() {
        val teal = app.mowj.ui.theme.paletteFor(dark = false, accent = app.mowj.ui.theme.Accent.TEAL)
        val mango = app.mowj.ui.theme.paletteFor(dark = false, accent = app.mowj.ui.theme.Accent.MANGO)
        assertTrue(teal.primary != mango.primary)
        // background tokens must not move with the accent
        assertEquals(teal.bgA, mango.bgA)
    }

    @Test
    fun `dark palette inverts ink against background`() {
        val light = app.mowj.ui.theme.paletteFor(dark = false, accent = app.mowj.ui.theme.Accent.TEAL)
        val dark = app.mowj.ui.theme.paletteFor(dark = true, accent = app.mowj.ui.theme.Accent.TEAL)
        assertTrue(light.isDark.not())
        assertTrue(dark.isDark)
        assertTrue(light.ink != dark.ink)
    }
}
