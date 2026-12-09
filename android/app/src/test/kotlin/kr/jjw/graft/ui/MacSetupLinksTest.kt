package kr.jjw.graft.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MacSetupLinksTest {
    @Test
    fun `korean phones read the korean guide`() {
        assertEquals(
            "https://github.com/jeonjw85/Graft/blob/main/docs/mac-setup.ko.md",
            MacSetupLinks.guideUrl("ko"),
        )
        assertEquals(
            "https://github.com/jeonjw85/Graft/blob/main/docs/mac-setup.ko.md",
            MacSetupLinks.guideUrl("ko-KR"),
        )
    }

    @Test
    fun `other languages fall back to the english guide`() {
        assertEquals(
            "https://github.com/jeonjw85/Graft/blob/main/docs/mac-setup.md",
            MacSetupLinks.guideUrl("en-US"),
        )
        assertEquals(
            "https://github.com/jeonjw85/Graft/blob/main/docs/mac-setup.md",
            MacSetupLinks.guideUrl("fr-FR"),
        )
    }

    @Test
    fun `both links stay inside the published repository`() {
        assertEquals(
            "https://github.com/jeonjw85/Graft/releases/latest",
            MacSetupLinks.Releases,
        )
        assertTrue(MacSetupLinks.guideUrl("en").startsWith("https://github.com/jeonjw85/Graft/"))
    }
}
