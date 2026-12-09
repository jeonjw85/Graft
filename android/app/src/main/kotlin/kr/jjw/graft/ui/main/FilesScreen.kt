package kr.jjw.graft.ui.main

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.jjw.graft.R
import kr.jjw.graft.core.TransferDirection
import kr.jjw.graft.files.TransferProgress
import kr.jjw.graft.service.ConnectionRepository
import kr.jjw.graft.service.ConnectionService
import kr.jjw.graft.service.TRANSFER_HISTORY_LIMIT
import kr.jjw.graft.service.TransferIdentity
import kr.jjw.graft.service.TransferOutcome
import kr.jjw.graft.service.TransferRecord
import kr.jjw.graft.ui.components.EmptyState
import kr.jjw.graft.ui.components.SectionHeader
import kr.jjw.graft.ui.components.SettingsGroup
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftSpacing

/** Live throughput and remaining-time estimate for an active transfer. */
data class TransferMetrics(
    val bytesPerSecond: Double,
    val remainingSeconds: Double?,
) {
    val label: String
        get() {
            val speed = formatSpeed(bytesPerSecond)
            return if (remainingSeconds != null) "$speed  ·  ${formatEta(remainingSeconds)}" else speed
        }

    companion object {
        fun formatSpeed(bytesPerSecond: Double): String {
            val kib = bytesPerSecond / 1024.0
            return if (kib < 1024.0) {
                "%.0f KiB/s".format(kib.coerceAtLeast(1.0))
            } else {
                "%.1f MiB/s".format(kib / 1024.0)
            }
        }

        fun formatEta(seconds: Double): String {
            val rounded = kotlin.math.ceil(seconds).toLong()
            if (rounded <= 1L) return "< 1s left"
            if (rounded < 60L) return "${rounded}s left"
            val minutes = rounded / 60L
            val remSec = rounded % 60L
            if (minutes < 60L) {
                return if (remSec == 0L) "${minutes}m left" else "${minutes}m ${remSec}s left"
            }
            val hours = minutes / 60L
            val remMin = minutes % 60L
            return "${hours}h ${remMin}m left"
        }
    }
}

/** Computes smoothed transfer speed and ETA from progress updates. */
class TransferSpeedTracker {
    private data class Sample(val startMillis: Long, val startBytes: Long)
    private val samples = mutableMapOf<UInt, Sample>()

    fun update(
        active: List<ActiveTransfer>,
        nowMillis: Long = System.currentTimeMillis(),
    ): Map<UInt, TransferMetrics> {
        val activeIds = active.map { it.id }.toSet()
        samples.keys.retainAll(activeIds)

        val result = mutableMapOf<UInt, TransferMetrics>()
        for (item in active) {
            val sample = samples[item.id]
            if (sample == null) {
                samples[item.id] = Sample(nowMillis, item.progress.confirmed)
                continue
            }
            val elapsedSeconds = (nowMillis - sample.startMillis) / 1000.0
            val moved = item.progress.confirmed - sample.startBytes
            if (elapsedSeconds < 0.5 || moved <= 0L) continue
            val rate = moved.toDouble() / elapsedSeconds
            if (rate <= 0.0) continue
            val remaining = if (item.progress.total > item.progress.confirmed) {
                (item.progress.total - item.progress.confirmed).toDouble() / rate
            } else {
                null
            }
            result[item.id] = TransferMetrics(rate, remaining)
        }
        return result
    }
}

/** An in-flight transfer together with the id the protocol assigned it. */
data class ActiveTransfer(val id: UInt, val progress: TransferProgress)

data class FilesScreenState(
    val active: List<ActiveTransfer>,
    val recent: List<TransferRecord>,
)

/** Pure shaping of repository state into what the Files tab draws. */
object FilesScreenRules {
    val MAX_RECENT = TRANSFER_HISTORY_LIMIT

    fun from(
        transfers: Map<UInt, TransferProgress>,
        history: List<TransferRecord>,
    ): FilesScreenState {
        // Match on the whole transfer, not the id: ids are only unique per session.
        val finished = history.map { it.identity }.toSet()
        return FilesScreenState(
            active = transfers.filter { (id, progress) ->
                TransferIdentity(id, progress.name, progress.direction) !in finished
            }
                .entries
                .sortedBy { it.key }
                .map { ActiveTransfer(it.key, it.value) },
            recent = history.take(MAX_RECENT),
        )
    }

    fun percent(progress: TransferProgress): Int {
        if (progress.total == 0L) return 100
        return (progress.fraction.coerceIn(0.0, 1.0) * 100).toInt()
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KiB", "MiB", "GiB", "TiB")
        var value = bytes.toDouble() / 1024
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit += 1
        }
        return "%.1f %s".format(value, units[unit])
    }

    fun canOpen(destination: String?): Boolean =
        destination != null && destination.startsWith("content://")

    /** A short label for the file tile, taken from the extension. */
    fun badgeFor(name: String): String {
        val extension = name.substringAfterLast('.', missingDelimiterValue = "")
        return if (extension.isEmpty() || extension.length > 4) "FILE" else extension.uppercase()
    }

    fun relativeTime(nowMillis: Long, thenMillis: Long): String {
        val delta = (nowMillis - thenMillis).coerceAtLeast(0)
        val minutes = delta / 60_000
        val hours = delta / 3_600_000
        val days = delta / 86_400_000
        return when {
            delta < 60_000 -> "just now"
            minutes < 60 -> "$minutes min ago"
            hours < 24 -> "$hours h ago"
            else -> "$days d ago"
        }
    }

    fun detail(record: TransferRecord, nowMillis: Long = System.currentTimeMillis()): String {
        val parts = mutableListOf<String>()
        if (record.outcome == TransferOutcome.Failed) parts += record.reason
        parts += if (record.direction == TransferDirection.receive) "Received" else "Sent"
        parts += formatSize(record.bytes)
        parts += relativeTime(nowMillis, record.finishedAtMillis)
        val base = parts.joinToString("  ·  ")
        return if (record.destination != null && !canOpen(record.destination)) {
            "$base  ·  Saved to app storage"
        } else {
            base
        }
    }
}

@Composable
fun FilesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by ConnectionRepository.state.collectAsState()
    val screen = FilesScreenRules.from(state.transfers, state.history)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Ages are read from this clock, so a row left on screen does not keep saying "just now".
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMillis = System.currentTimeMillis()
        }
    }

    val speedTracker = remember { TransferSpeedTracker() }
    val metrics = remember(screen.active) { speedTracker.update(screen.active) }

    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> uris.forEach { ConnectionService.sendFile(context, it) } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = GraftSpacing.l),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.m),
            contentPadding = PaddingValues(
                top = GraftSpacing.xl,
                bottom = GraftSpacing.xl,
            ),
        ) {
            item {
                Text(
                    stringResource(R.string.files_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GraftPalette.onSurface,
                )
            }
            item {
                Button(
                    onClick = { pickFiles.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GraftPalette.primary,
                        contentColor = GraftPalette.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = GraftIcons.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(GraftSpacing.s))
                    Text(stringResource(R.string.action_send_file_to_mac))
                }
            }
            state.outgoingError?.let { message ->
                item {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = GraftPalette.error,
                    )
                }
            }

            if (screen.active.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.files_in_progress)) }
                items(screen.active, key = { "active-${it.id}" }) { active ->
                    val transferMetric = metrics[active.id]
                    SettingsGroup {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(GraftSpacing.l),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
                        ) {
                            FileTile(label = FilesScreenRules.badgeFor(active.progress.name))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GraftSpacing.xs),
                            ) {
                                Text(
                                    active.progress.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = GraftPalette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                LinearProgressIndicator(
                                    progress = { active.progress.fraction.toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = GraftPalette.primary,
                                    trackColor = GraftPalette.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                                Text(
                                    if (active.progress.total == 0L) {
                                        stringResource(R.string.files_finishing)
                                    } else {
                                        val base = "${FilesScreenRules.percent(active.progress)}%  ·  " +
                                            FilesScreenRules.formatSize(active.progress.total)
                                        if (transferMetric != null) "$base  ·  ${transferMetric.label}" else base
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GraftPalette.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { ConnectionService.cancelTransfer(active.id) }
                            ) {
                                Icon(
                                    imageVector = GraftIcons.Close,
                                    contentDescription = stringResource(R.string.action_cancel),
                                    tint = GraftPalette.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.files_recent)) }
            if (screen.recent.isEmpty()) {
                item {
                    EmptyState(
                        text = stringResource(R.string.files_empty),
                        icon = GraftIcons.Files,
                    )
                }
            } else {
                items(screen.recent, key = { it.identity.listKey }) { record ->
                    val openable = FilesScreenRules.canOpen(record.destination)
                    val noAppMessage = stringResource(R.string.files_no_app_can_open)
                    SettingsGroup {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(GraftSpacing.l),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
                        ) {
                            FileTile(label = FilesScreenRules.badgeFor(record.name))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    record.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = GraftPalette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    FilesScreenRules.detail(record, nowMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (record.outcome == TransferOutcome.Failed) {
                                        GraftPalette.error
                                    } else {
                                        GraftPalette.onSurfaceVariant
                                    },
                                )
                            }
                            if (openable) {
                                TextButton(
                                    onClick = {
                                        val opened = runCatching {
                                            val uri = android.net.Uri.parse(record.destination)
                                            val extension = record.name.substringAfterLast('.', "").lowercase()
                                            val mime = context.contentResolver.getType(uri)
                                                ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                                                ?: android.webkit.MimeTypeMap.getSingleton()
                                                    .getMimeTypeFromExtension(extension)
                                                ?: "*/*"
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW)
                                                    .setDataAndType(uri, mime)
                                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            )
                                        }
                                        if (opened.isFailure) {
                                            scope.launch {
                                                snackbar.showSnackbar(noAppMessage)
                                            }
                                        }
                                    }
                                ) {
                                    Text(stringResource(R.string.action_open))
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** A coloured tile with the extension, so a list of files is scannable without artwork. */
@Composable
private fun FileTile(label: String) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .background(GraftPalette.surfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, GraftPalette.outline, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = GraftPalette.primary,
        )
    }
}
