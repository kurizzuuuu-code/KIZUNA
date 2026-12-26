package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.KizunaRepository
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    state: PersistedState,
    onOpenReader: (String, String) -> Unit,
    onBrowse: () -> Unit,
    vm: KizunaViewModel
) {
    var confirmClear by remember { mutableStateOf(false) }

    val rows = remember(state.history, state.library) {
        state.history.mapNotNull { entry ->
            val manga = state.library.firstOrNull { it.id == entry.mangaId } ?: return@mapNotNull null
            val chapter = manga.chapters.firstOrNull { it.id == entry.chapterId } ?: return@mapNotNull null
            Triple(manga, chapter, entry.at)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                title = "history",
                subtitle = "${rows.size} recent reads",
                actions = {
                    if (rows.isNotEmpty()) {
                        IconButtonPixel(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = "Clear history",
                            accent = Mist,
                            onClick = { confirmClear = true }
                        )
                    }
                }
            )
        }

        item {
            ReadingStatsDashboard(state = state)
        }

        if (rows.isEmpty()) {
            item {
                EmptyState(
                    title = "nothing here yet",
                    body = "Open a chapter and Kizuna will remember where you left off — page, chapter and all."
                ) {
                    PixelButton("back to shelf", onClick = onBrowse)
                }
            }
        }

        items(rows, key = { "${it.first.id}-${it.second.id}-${it.third}" }) { (manga, chapter, at) ->
            HistoryRow(
                manga = manga,
                chapter = chapter,
                at = at,
                onOpen = { onOpenReader(manga.id, chapter.id) }
            )
        }

        if (rows.isNotEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Sticker("♡ pick up where you left off", rotate = -2f, accent = Mist)
                }
            }
        }
    }

    if (confirmClear) {
        val palette = LocalKizunaPalette.current
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = {
                Text(
                    "clear history?",
                    fontFamily = ChangoFamily,
                    fontSize = 22.sp,
                    color = palette.cardText
                )
            },
            text = {
                Text(
                    "Your reading progress stays saved in each chapter. Only the recent-reads list gets wiped.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        vm.clearHistory()
                    }
                ) {
                    Text("clear", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("keep", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
}

@Composable
private fun HistoryRow(
    manga: Manga,
    chapter: Chapter,
    at: Long,
    onOpen: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardBg)
                .border(2.5.dp, palette.border, RoundedCornerShape(14.dp))
                .clickable(onClick = onOpen)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(46.dp, 62.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(2.dp, palette.border, RoundedCornerShape(8.dp))
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    manga.title,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    chapter.title,
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                PixelProgress(chapter.progress, height = 6.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        val unit = if (manga.isNovel) "para" else "p"
                        if (chapter.pageCount > 0) {
                            append("$unit.${chapter.lastPage + 1}/${chapter.pageCount}")
                        } else {
                            append("$unit.${chapter.lastPage + 1}")
                        }
                        append(" · ")
                        append(relativeTime(at))
                    },
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Lilac
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButtonPixel(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Resume",
                accent = LocalAccent.current,
                size = 34.dp,
                onClick = onOpen
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingStatsDashboard(state: PersistedState) {
    val palette = LocalKizunaPalette.current
    val totalManga = remember(state.library) { state.library.count { !it.isNovel } }
    val totalNovels = remember(state.library) { state.library.count { it.isNovel } }
    val chaptersRead = remember(state.library) { state.library.sumOf { it.readCount } }
    val completedCount = remember(state.library) {
        state.library.count { it.chapters.isNotEmpty() && it.unreadCount == 0 }
    }

    val mergedDaily = remember(state.dailyReadingSeconds, state.history) {
        val map = state.dailyReadingSeconds.toMutableMap()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        state.history.forEach { entry ->
            val key = fmt.format(Date(entry.at))
            if ((map[key] ?: 0L) <= 0L) {
                map[key] = 60L // count days with reading history toward streak
            }
        }
        map
    }
    val currentStreak = remember(mergedDaily) { KizunaRepository.computeCurrentStreakDays(mergedDaily) }
    val bestStreak = maxOf(state.longestStreakDays, currentStreak)
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todaySecs = state.dailyReadingSeconds[todayKey] ?: 0L
    val totalSecs = state.totalReadingSeconds

    val last7Days = remember(state.dailyReadingSeconds) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map {
            val k = fmt.format(cal.time)
            val label = dayFmt.format(cal.time).take(2).lowercase()
            val secs = state.dailyReadingSeconds[k] ?: 0L
            cal.add(Calendar.DAY_OF_YEAR, 1)
            label to secs
        }
    }
    val maxDaySecs = remember(last7Days) { (last7Days.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(60L) }

    val topGenres = remember(state.library) {
        state.library
            .flatMap { it.tags }
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("Light Novel", true) && !it.equals("Original", true) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }

    fun formatDuration(secs: Long): String {
        if (secs < 60L) return "${secs}s"
        val mins = secs / 60L
        val hrs = mins / 60L
        val remMins = mins % 60L
        return if (hrs > 0L) "${hrs}h ${remMins}m" else "${mins}m"
    }

    WindowCard(
        title = "stats.dashboard",
        badge = if (currentStreak > 0) "$currentStreak d streak" else "ready",
        titleIcon = Icons.Default.BarChart,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(
                value = "$currentStreak d",
                label = "streak (best $bestStreak)",
                highlight = currentStreak > 0,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = formatDuration(totalSecs),
                label = "today ${formatDuration(todaySecs)}",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = "$chaptersRead",
                label = "ch read · $completedCount done",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "$totalManga manga · $totalNovels novel${if (totalNovels == 1) "" else "s"} · ${state.library.size} total on shelf",
            fontFamily = SilkscreenFamily,
            fontSize = 7.sp,
            color = palette.cardTextSoft
        )

        Spacer(Modifier.height(10.dp))
        Text(
            "last 7 days reading time",
            fontFamily = SilkscreenFamily,
            fontSize = 7.sp,
            color = Orchid
        )
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.chipBg)
                .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            last7Days.forEach { (dayLabel, secs) ->
                val frac = (secs.toFloat() / maxDaySecs.toFloat()).coerceIn(0f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        Modifier
                            .width(16.dp)
                            .height((34f * frac).coerceAtLeast(if (secs > 0L) 5f else 2f).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (secs > 0L) LocalAccent.current else palette.border.copy(alpha = 0.22f))
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        dayLabel,
                        fontFamily = SilkscreenFamily,
                        fontSize = 6.sp,
                        color = palette.cardTextSoft
                    )
                }
            }
        }

        if (topGenres.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "top genres",
                fontFamily = SilkscreenFamily,
                fontSize = 7.sp,
                color = Orchid
            )
            Spacer(Modifier.height(5.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                topGenres.forEach { (tag, count) ->
                    Text(
                        "$tag ($count)",
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Mist)
                            .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalKizunaPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlight) LocalAccent.current.copy(alpha = 0.18f) else palette.chipBg)
            .border(
                2.dp,
                if (highlight) LocalAccent.current else palette.border,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            fontFamily = ChangoFamily,
            fontSize = 18.sp,
            color = palette.cardText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            label,
            fontFamily = SilkscreenFamily,
            fontSize = 6.sp,
            color = palette.cardTextSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
