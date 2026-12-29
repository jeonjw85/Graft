package kr.jjw.graft.ui.main

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FilePresentationTest {
    @Test
    fun `the badge uses the extension`() {
        assertEquals("PDF", FilesScreenRules.badgeFor("design-spec.pdf"))
        assertEquals("JPG", FilesScreenRules.badgeFor("photo.JPG"))
        assertEquals("BIN", FilesScreenRules.badgeFor("sample.bin"))
        assertEquals("JPEG", FilesScreenRules.badgeFor("photo.jpeg"))
    }

    @Test
    fun `a file without an extension gets no badge`() {
        assertNull(FilesScreenRules.badgeFor("README"))
        assertEquals("TAR", FilesScreenRules.badgeFor("archive.tar"))
        // Five characters does not fit the tile.
        assertNull(FilesScreenRules.badgeFor("name.with.a.long.extension"))
        assertNull(FilesScreenRules.badgeFor(""))
    }

    @Test
    fun `image extensions are recognised for thumbnails`() {
        assertTrue(FilesScreenRules.isImage("photo.JPG"))
        assertTrue(FilesScreenRules.isImage("screenshot.png"))
        assertTrue(FilesScreenRules.isImage("clip.heic"))
        assertTrue(FilesScreenRules.isImage("anim.webp"))
        assertFalse(FilesScreenRules.isImage("design-spec.pdf"))
        assertFalse(FilesScreenRules.isImage("README"))
        assertFalse(FilesScreenRules.isImage(""))
    }

    @Test
    fun `relative time reads naturally`() {
        val now = 1_762_752_000_000L
        assertEquals(RelativeTime.JustNow, FilesScreenRules.relativeTime(now, now - 10_000))
        assertEquals(RelativeTime.Minutes(2), FilesScreenRules.relativeTime(now, now - 120_000))
        assertEquals(RelativeTime.Hours(3), FilesScreenRules.relativeTime(now, now - 3 * 3_600_000))
        assertEquals(RelativeTime.Days(2), FilesScreenRules.relativeTime(now, now - 2 * 86_400_000L))
    }

    @Test
    fun `relative time switches units at the boundary`() {
        val now = 1_762_752_000_000L
        assertEquals(RelativeTime.JustNow, FilesScreenRules.relativeTime(now, now - 59_999))
        assertEquals(RelativeTime.Minutes(1), FilesScreenRules.relativeTime(now, now - 60_000))
        assertEquals(RelativeTime.Minutes(59), FilesScreenRules.relativeTime(now, now - 59 * 60_000))
        assertEquals(RelativeTime.Hours(1), FilesScreenRules.relativeTime(now, now - 60 * 60_000))
        assertEquals(RelativeTime.Hours(23), FilesScreenRules.relativeTime(now, now - (24 * 3_600_000 - 1)))
        assertEquals(RelativeTime.Days(1), FilesScreenRules.relativeTime(now, now - 24 * 3_600_000L))
    }

    @Test
    fun `a clock that moved backwards reads as just now`() {
        val now = 1_762_752_000_000L
        assertEquals(RelativeTime.JustNow, FilesScreenRules.relativeTime(now, now + 5_000))
    }
}
