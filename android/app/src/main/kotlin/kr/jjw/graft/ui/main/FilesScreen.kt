package kr.jjw.graft.ui.main

import android.content.Intent
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.jjw.graft.R
import kr.jjw.graft.core.TransferDirection
import kr.jjw.graft.files.TransferFailureKind
import kr.jjw.graft.files.TransferProgress
import kr.jjw.graft.service.ConnectionRepository
import kr.jjw.graft.service.ConnectionService
import kr.jjw.graft.service.ConnectionStatus
import kr.jjw.graft.service.TRANSFER_HISTORY_LIMIT
import kr.jjw.graft.service.TransferIdentity
import kr.jjw.graft.service.TransferOutcome
import kr.jjw.graft.service.TransferRecord
import kr.jjw.graft.ui.components.EmptyState
import kr.jjw.graft.ui.components.SectionHeader
import kr.jjw.graft.ui.components.SettingsGroup
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSizes
import kr.jjw.graft.ui.theme.GraftSpacing
import kr.jjw.graft.ui.userMessageText

/** Remaining time, split into parts so each locale can word it. */
sealed interface Eta {
    data object UnderOneSecond : Eta
    data class Seconds(val seconds: Int) : Eta
    data class Minutes(val minutes: Int, val seconds: Int) : Eta
    data class Hours(val hours: Int, val minutes: Int) : Eta
}

/** How long ago a finished transfer happened, shaped for localized wording. */
sealed interface RelativeTime {
    data object JustNow : RelativeTime
    data class Minutes(val value: Int) : RelativeTime
    data class Hours(val value: Int) : RelativeTime
    data class Days(val value: Int) : RelativeTime
}

/** Everything the Files tab needs to word one recent-transfer row. */
data class FileDetail(
    val failure: TransferFailureKind?,
    val direction: TransferDirection,
    val size: String,
    val time: RelativeTime,
    val savedToAppStorage: Boolean,
)

/** Live throughput and remaining-time estimate for an active transfer. */
data class TransferMetrics(
    val bytesPerSecond: Double,
    val remainingSeconds: Double?,
) {
    companion object {
        fun formatSpeed(bytesPerSecond: Double): String {
            val kib = bytesPerSecond / 1024.0
            return if (kib < 1024.0) {
                "%.0f KiB/s".format(kib.coerceAtLeast(1.0))
            } else {
                "%.1f MiB/s".format(kib / 1024.0)
            }
        }

        fun eta(seconds: Double): Eta {
            val rounded = kotlin.math.ceil(seconds).toLong()
            if (rounded <= 1L) return Eta.UnderOneSecond
            if (rounded < 60L) return Eta.Seconds(rounded.toInt())
            val minutes = rounded / 60L
            val remSec = rounded % 60L
            if (minutes < 60L) return Eta.Minutes(minutes.toInt(), remSec.toInt())
            val hours = minutes / 60L
            val remMin = minutes % 60L
            return Eta.Hours(hours.toInt(), remMin.toInt())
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

/** Which recent transfers the Files tab shows. */
enum class FileFilter {
    All,
    Sent,
    Received,
}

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

    private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")

    /** Whether the file is an image the Files tab can preview as a thumbnail. */
    fun isImage(name: String): Boolean =
        name.substringAfterLast('.', missingDelimiterValue = "").lowercase() in imageExtensions

    /** A short label for the file tile, or null when the name has no usable extension. */
    fun badgeFor(name: String): String? {
        val extension = name.substringAfterLast('.', missingDelimiterValue = "")
        return if (extension.isEmpty() || extension.length > 4) null else extension.uppercase()
    }

    fun relativeTime(nowMillis: Long, thenMillis: Long): RelativeTime {
        val delta = (nowMillis - thenMillis).coerceAtLeast(0)
        val minutes = delta / 60_000
        val hours = delta / 3_600_000
        val days = delta / 86_400_000
        return when {
            delta < 60_000 -> RelativeTime.JustNow
            minutes < 60 -> RelativeTime.Minutes(minutes.toInt())
            hours < 24 -> RelativeTime.Hours(hours.toInt())
            else -> RelativeTime.Days(days.toInt())
        }
    }

    fun filter(recent: List<TransferRecord>, filter: FileFilter): List<TransferRecord> = when (filter) {
        FileFilter.All -> recent
        FileFilter.Sent -> recent.filter { it.direction == TransferDirection.send }
        FileFilter.Received -> recent.filter { it.direction == TransferDirection.receive }
    }

    fun detail(record: TransferRecord, nowMillis: Long = System.currentTimeMillis()): FileDetail =
        FileDetail(
            failure = if (record.outcome == TransferOutcome.Failed) record.failureKind else null,
            direction = record.direction,
            size = formatSize(record.bytes),
            time = relativeTime(nowMillis, record.finishedAtMillis),
            savedToAppStorage = record.destination != null && !canOpen(record.destination),
        )
}

@Composable
fun FilesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by ConnectionRepository.state.collectAsStateWithLifecycle()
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
    val connected = state.status is ConnectionStatus.Connected
    var filterName by rememberSaveable { mutableStateOf(FileFilter.All.name) }
    val filter = FileFilter.valueOf(filterName)
    val recent = FilesScreenRules.filter(screen.recent, filter)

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
                    enabled = connected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GraftSizes.buttonMinHeight),
                    shape = GraftShapes.card,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GraftPalette.primary,
                        contentColor = GraftPalette.onPrimary,
                        disabledContainerColor = GraftPalette.surfaceVariant,
                        disabledContentColor = GraftPalette.onSurfaceVariant,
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
            if (!connected) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GraftSpacing.s),
                    ) {
                        Text(
                            stringResource(R.string.files_connect_to_send),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GraftPalette.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { ConnectionService.start(context) }) {
                            Text(stringResource(R.string.action_reconnect))
                        }
                    }
                }
            }
            state.outgoingError?.let { message ->
                item {
                    Surface(
                        color = GraftPalette.error.copy(alpha = 0.12f),
                        shape = GraftShapes.control,
                        border = BorderStroke(1.dp, GraftPalette.error.copy(alpha = 0.35f)),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(GraftSpacing.m),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GraftSpacing.s),
                        ) {
                            Icon(
                                imageVector = GraftIcons.Warning,
                                contentDescription = null,
                                tint = GraftPalette.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                userMessageText(message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GraftPalette.error,
                            )
                        }
                    }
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
                            FileTile(
                                label = FilesScreenRules.badgeFor(active.progress.name)
                                    ?: stringResource(R.string.files_badge_generic)
                            )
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
                                        .clip(GraftShapes.progress),
                                    color = GraftPalette.primary,
                                    trackColor = GraftPalette.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                                Text(
                                    if (active.progress.total == 0L) {
                                        stringResource(R.string.files_finishing)
                                    } else {
                                        val direction = stringResource(
                                            if (active.progress.direction == TransferDirection.receive) {
                                                R.string.files_received
                                            } else {
                                                R.string.files_sent
                                            }
                                        )
                                        val base = listOf(
                                            direction,
                                            "${FilesScreenRules.percent(active.progress)}%",
                                            "${FilesScreenRules.formatSize(active.progress.confirmed)} / " +
                                                FilesScreenRules.formatSize(active.progress.total),
                                        ).joinToString("  ·  ")
                                        if (transferMetric != null) {
                                            val speed = TransferMetrics.formatSpeed(transferMetric.bytesPerSecond)
                                            val metricLabel = transferMetric.remainingSeconds?.let {
                                                "$speed  ·  ${etaText(TransferMetrics.eta(it))}"
                                            } ?: speed
                                            "$base  ·  $metricLabel"
                                        } else {
                                            base
                                        }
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
                                    contentDescription = stringResource(
                                        R.string.action_cancel_transfer,
                                        active.progress.name,
                                    ),
                                    tint = GraftPalette.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.files_recent)) }
            if (screen.recent.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GraftSpacing.s),
                    ) {
                        FileFilter.entries.forEach { entry ->
                            FilterChip(
                                selected = filter == entry,
                                onClick = { filterName = entry.name },
                                label = { Text(stringResource(filterLabelRes(entry))) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GraftPalette.surface,
                                    labelColor = GraftPalette.onSurfaceVariant,
                                    selectedContainerColor = GraftPalette.secondaryContainer,
                                    selectedLabelColor = GraftPalette.onSurface,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = filter == entry,
                                    borderColor = GraftPalette.outline,
                                    selectedBorderColor = GraftPalette.primary.copy(alpha = 0.55f),
                                ),
                            )
                        }
                    }
                }
            }
            if (screen.recent.isEmpty()) {
                item {
                    EmptyState(
                        text = stringResource(R.string.files_empty),
                        icon = GraftIcons.Files,
                    )
                }
            } else if (recent.isEmpty()) {
                item {
                    EmptyState(
                        text = stringResource(R.string.files_filter_empty),
                        icon = GraftIcons.Files,
                    )
                }
            } else {
                items(recent, key = { it.identity.listKey }) { record ->
                    val openable = FilesScreenRules.canOpen(record.destination)
                    val noAppMessage = stringResource(R.string.files_no_app_can_open)
                    val openDescription = stringResource(R.string.action_open_named, record.name)
                    val openFile: () -> Unit = {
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
                            scope.launch { snackbar.showSnackbar(noAppMessage) }
                        }
                    }
                    SettingsGroup {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (openable) Modifier.clickable(onClick = openFile) else Modifier)
                                .padding(GraftSpacing.l),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
                        ) {
                            FileTileForRecord(record)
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
                                    detailText(record, nowMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (record.outcome == TransferOutcome.Failed) {
                                        GraftPalette.error
                                    } else {
                                        GraftPalette.onSurfaceVariant
                                    },
                                )
                            }
                            if (openable) {
                                TextButton(onClick = openFile) {
                                    Text(
                                        stringResource(R.string.action_open),
                                        modifier = Modifier.clearAndSetSemantics {
                                            contentDescription = openDescription
                                        },
                                    )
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

private fun filterLabelRes(filter: FileFilter): Int = when (filter) {
    FileFilter.All -> R.string.files_filter_all
    FileFilter.Sent -> R.string.files_filter_sent
    FileFilter.Received -> R.string.files_filter_received
}

@Composable
private fun etaText(eta: Eta): String = when (eta) {
    Eta.UnderOneSecond -> stringResource(R.string.files_eta_under_second)
    is Eta.Seconds -> stringResource(R.string.files_eta_seconds, eta.seconds)
    is Eta.Minutes -> if (eta.seconds == 0) {
        stringResource(R.string.files_eta_minutes, eta.minutes)
    } else {
        stringResource(R.string.files_eta_minutes_seconds, eta.minutes, eta.seconds)
    }
    is Eta.Hours -> stringResource(R.string.files_eta_hours_minutes, eta.hours, eta.minutes)
}

@Composable
private fun relativeTimeText(time: RelativeTime): String = when (time) {
    RelativeTime.JustNow -> stringResource(R.string.files_time_just_now)
    is RelativeTime.Minutes -> stringResource(R.string.files_time_minutes_ago, time.value)
    is RelativeTime.Hours -> stringResource(R.string.files_time_hours_ago, time.value)
    is RelativeTime.Days -> stringResource(R.string.files_time_days_ago, time.value)
}

@Composable
private fun failureText(kind: TransferFailureKind): String = stringResource(
    when (kind) {
        TransferFailureKind.HASH_MISMATCH -> R.string.files_reason_hash_mismatch
        TransferFailureKind.WRONG_OFFSET -> R.string.files_reason_interrupted
        TransferFailureKind.READ_FAILED -> R.string.files_reason_read_failed
        TransferFailureKind.REJECTED -> R.string.files_reason_rejected
        TransferFailureKind.UNPAIRED_PEER -> R.string.files_reason_unpaired
        TransferFailureKind.DUPLICATE_TRANSFER -> R.string.files_reason_duplicate
        TransferFailureKind.UNSAFE_NAME -> R.string.files_reason_unsafe_name
        TransferFailureKind.STALLED -> R.string.files_reason_stalled
    }
)

@Composable
private fun detailText(record: TransferRecord, nowMillis: Long): String {
    val detail = FilesScreenRules.detail(record, nowMillis)
    val parts = buildList {
        detail.failure?.let { add(failureText(it)) }
        add(
            stringResource(
                if (detail.direction == TransferDirection.receive) {
                    R.string.files_received
                } else {
                    R.string.files_sent
                }
            )
        )
        add(detail.size)
        add(relativeTimeText(detail.time))
        if (detail.savedToAppStorage) add(stringResource(R.string.files_saved_app_storage))
    }
    return parts.joinToString("  ·  ")
}

/** Uses the received image's own thumbnail when available, otherwise the extension tile. */
@Composable
private fun FileTileForRecord(record: TransferRecord) {
    val context = LocalContext.current
    val destination = record.destination
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, destination, record.name) {
        value = null
        if (destination != null &&
            FilesScreenRules.canOpen(destination) &&
            FilesScreenRules.isImage(record.name)
        ) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.loadThumbnail(
                        android.net.Uri.parse(destination),
                        Size(96, 96),
                        null,
                    ).asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val image = thumbnail
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(42.dp)
                .clip(GraftShapes.tile)
                .border(1.dp, GraftPalette.outline, GraftShapes.tile),
        )
    } else {
        FileTile(
            label = FilesScreenRules.badgeFor(record.name)
                ?: stringResource(R.string.files_badge_generic)
        )
    }
}

/** A coloured tile with the extension, so a list of files is scannable without artwork. */
@Composable
private fun FileTile(label: String) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
            .background(GraftPalette.surfaceVariant, GraftShapes.tile)
            .border(1.dp, GraftPalette.outline, GraftShapes.tile)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = GraftPalette.primary,
        )
    }
}
