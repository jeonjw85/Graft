package kr.jjw.graft.ui.main

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AdaptiveLayoutTest {
    @Test
    fun `phones use the bottom navigation bar`() {
        assertEquals(LayoutMode.Compact, AdaptiveLayout.modeFor(360))
        assertEquals(LayoutMode.Compact, AdaptiveLayout.modeFor(839))
    }

    @Test
    fun `tablets and large foldables use the navigation rail`() {
        assertEquals(LayoutMode.Expanded, AdaptiveLayout.modeFor(840))
        assertEquals(LayoutMode.Expanded, AdaptiveLayout.modeFor(1280))
    }
}
