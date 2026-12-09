package kr.jjw.graft.ui.main

import kr.jjw.graft.core.TransferDirection
import kr.jjw.graft.files.TransferFailureKind
import kr.jjw.graft.files.TransferProgress
import kr.jjw.graft.service.TransferHistory
import kr.jjw.graft.service.TransferOutcome
import kr.jjw.graft.service.TransferRecord
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FilesScreenStateTest {
    private fun progress(id: UInt, name: String = "f$id") = TransferProgress(
        name = name,
        confirmed = 0,
        total = 10,
        direction = TransferDirection.receive,
    )

    private fun record(
        id: UInt,
        name: String = "f$id",
        destination: String? = "content://downloads/$id",
        reason: TransferFailureKind? = null,
    ) = TransferRecord(
        id = id,
        name = name,
        bytes = 1_024,
        direction = TransferDirection.receive,
        outcome = if (reason == null) TransferOutcome.Completed else TransferOutcome.Failed,
        reason = TransferHistory.messageFor(reason),
        destination = destination,
        finishedAtMillis = 1_000,
    )

    @Test
    fun `active transfers are ordered by id`() {
        val state = FilesScreenRules.from(
            transfers = mapOf(3u to progress(3u), 1u to progress(1u)),
            history = emptyList(),
        )

        assertEquals(listOf("f1", "f3"), state.active.map { it.progress.name })
        assertEquals(listOf(1u, 3u), state.active.map { it.id })
    }

    @Test
    fun `two transfers of the same name keep distinct identities`() {
        val state = FilesScreenRules.from(
            transfers = mapOf(4u to progress(4u, "photo.jpg"), 9u to progress(9u, "photo.jpg")),
            history = emptyList(),
        )

        assertEquals(2, state.active.size)
        assertEquals(2, state.active.map { it.id }.distinct().size)
    }

    @Test
    fun `a finished transfer leaves the in progress list`() {
        val state = FilesScreenRules.from(
            transfers = mapOf(1u to progress(1u), 2u to progress(2u)),
            history = listOf(record(1u)),
        )

        assertEquals(listOf(2u), state.active.map { it.id })
    }

    @Test
    fun `an old row with the same id does not hide a new transfer`() {
        // Mac transfer ids restart at 1 with every session.
        val state = FilesScreenRules.from(
            transfers = mapOf(1u to progress(1u, "today.pdf")),
            history = listOf(record(1u, name = "yesterday.jpg")),
        )

        assertEquals(1, state.active.size)
        assertEquals("today.pdf", state.active.single().progress.name)
    }

    @Test
    fun `a finished transfer of the same file leaves the list`() {
        val state = FilesScreenRules.from(
            transfers = mapOf(1u to progress(1u, "photo.jpg")),
            history = listOf(record(1u, name = "photo.jpg")),
        )

        assertEquals(0, state.active.size)
    }

    @Test
    fun `percent never exceeds one hundred`() {
        val over = progress(1u).copy(confirmed = 40, total = 10)

        assertEquals(100, FilesScreenRules.percent(over))
    }

    @Test
    fun `an empty file reads one hundred percent when done`() {
        val empty = progress(1u).copy(confirmed = 0, total = 0)

        assertEquals(100, FilesScreenRules.percent(empty))
    }

    @Test
    fun `percent rounds down inside the range`() {
        val partial = progress(1u).copy(confirmed = 7, total = 10)

        assertEquals(70, FilesScreenRules.percent(partial))
    }

    @Test
    fun `recent keeps at most fifty rows`() {
        val history = (1..60).map { record(it.toUInt()) }

        val state = FilesScreenRules.from(emptyMap(), history)

        assertEquals(50, state.recent.size)
        assertEquals(1u, state.recent.first().id)
    }

    @Test
    fun `recent rows have unique list keys when a session reuses an id`() {
        // A restart restarts transfer ids, so two different files can share one.
        val history = listOf(
            record(1u, name = "today.pdf"),
            record(1u, name = "yesterday.jpg"),
            record(2u, name = "today.pdf"),
        )

        val state = FilesScreenRules.from(emptyMap(), history)
        val keys = state.recent.map { it.identity.listKey }

        assertEquals(state.recent.size, keys.distinct().size)
    }

    @Test
    fun `a retry of the same file is one row, not two`() {
        val history = TransferHistory(clock = { 1_000 })
        history.record(1u, "photo.jpg", 10, TransferDirection.receive, null, "content://downloads/1")
        history.record(1u, "photo.jpg", 10, TransferDirection.receive, null, "content://downloads/2")

        assertEquals(1, history.list.size)
    }

    @Test
    fun `the same id for another file keeps both rows`() {
        val history = TransferHistory(clock = { 1_000 })
        history.record(1u, "today.pdf", 10, TransferDirection.receive, null, "content://downloads/1")
        history.record(1u, "yesterday.jpg", 20, TransferDirection.receive, null, "content://downloads/2")

        assertEquals(listOf("yesterday.jpg", "today.pdf"), history.list.map { it.name })
    }

    @Test
    fun `sizes use binary units`() {
        assertEquals("0 B", FilesScreenRules.formatSize(0))
        assertEquals("999 B", FilesScreenRules.formatSize(999))
        assertEquals("1.0 KiB", FilesScreenRules.formatSize(1024))
        assertEquals("5.0 MiB", FilesScreenRules.formatSize(5L * 1024 * 1024))
        assertEquals("1.5 GiB", FilesScreenRules.formatSize((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun `a received file with a content uri is openable`() {
        assertTrue(FilesScreenRules.canOpen("content://downloads/1"))
    }

    @Test
    fun `a directory fallback cannot be opened by another app`() {
        assertFalse(FilesScreenRules.canOpen("/data/user/0/kr.jjw.graft/files/received/a.txt"))
        assertFalse(FilesScreenRules.canOpen(null))
    }

    @Test
    fun `an app storage row says so`() {
        val row = record(1u, destination = "/data/a.txt")
        assertEquals(
            "Received  ·  1.0 KiB  ·  just now  ·  Saved to app storage",
            FilesScreenRules.detail(row, nowMillis = row.finishedAtMillis),
        )
    }

    @Test
    fun `a downloads row names the direction and size`() {
        val row = record(1u)
        assertEquals(
            "Received  ·  1.0 KiB  ·  just now",
            FilesScreenRules.detail(row, nowMillis = row.finishedAtMillis),
        )
    }

    @Test
    fun `a failed row leads with the reason`() {
        val row = record(1u, reason = TransferFailureKind.HASH_MISMATCH)
        assertEquals(
            "Hash mismatch  ·  Received  ·  1.0 KiB  ·  just now",
            FilesScreenRules.detail(row, nowMillis = row.finishedAtMillis),
        )
    }

    @Test
    fun `speed tracker computes throughput and ETA`() {
        val tracker = TransferSpeedTracker()
        val total = 20L * 1024 * 1024
        val start = listOf(ActiveTransfer(1u, TransferProgress("video.mp4", 0, total, TransferDirection.send)))
        assertTrue(tracker.update(start, nowMillis = 1_000L).isEmpty())

        val moved = listOf(ActiveTransfer(1u, TransferProgress("video.mp4", 4L * 1024 * 1024, total, TransferDirection.send)))
        val metric = tracker.update(moved, nowMillis = 3_000L)[1u]

        assertEquals("2.0 MiB/s  ·  8s left", metric?.label)
        assertEquals("< 1s left", TransferMetrics.formatEta(0.4))
        assertEquals("2m 5s left", TransferMetrics.formatEta(125.0))
    }
}
