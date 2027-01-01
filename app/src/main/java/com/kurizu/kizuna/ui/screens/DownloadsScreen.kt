package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

@Composable
fun DownloadsScreen(
    state: PersistedState,
    vm: KizunaViewModel,
    onBack: (() -> Unit)? = null,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    onBrowse: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val offlineMangas = remember(state.library) {
        state.library
            .filter { it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:") }
            .mapNotNull { manga ->
                val saved = manga.readingOrderChapters.filter { it.pages.isNotEmpty() }
                if (saved.isEmpty()) null else manga to saved
            }
    }
    val totalOfflineChapters = remember(offlineMangas) { offlineMangas.sumOf { it.second.size } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "downloads",
                subtitle = "$totalOfflineChapters saved · ${vm.formatBytes(storage)}",
                onBack = onBack,
                actions = {
                    if (downloads != null) {
                        IconButtonPixel(
                            icon = Icons.Default.Close,
                            contentDescription = "Cancel all downloads",
                            accent = PinkHot,
                            onClick = { vm.cancelAllDownloads() }
                        )
                    } else if (totalOfflineChapters > 0) {
                        IconButtonPixel(
                            icon = Icons.Default.Delete,
                            contentDescription = "Delete all downloads",
                            accent = PinkHot,
                            onClick = { confirmDeleteAll = true }
                        )
                    }
                }
            )
        }

        if (downloads != null) {
            val dl = downloads!!
            item {
                val chapterProgress = if (dl.totalChapters > 0) {
                    val pageFrac = if (dl.totalPages > 0) dl.currentPage.toFloat() / dl.totalPages else 0f
                    ((dl.completedChapters + pageFrac) / dl.totalChapters).coerceIn(0f, 1f)
                } else 0f
                WindowCard(
                    title = "download.sys",
                    badge = if (dl.paused) "paused · ${dl.completedChapters}/${dl.totalChapters}" else "${dl.completedChapters}/${dl.totalChapters}",
                    titleIcon = Icons.Default.Download,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        dl.mangaTitle,
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.cardText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (dl.paused) {
                            "paused · tap resume to continue queue"
                        } else {
                            buildString {
                                append("saving ${dl.currentChapterTitle}")
                                if (dl.totalPages > 0) append(" · ${dl.currentPage}/${dl.totalPages} pages")
                            }
                        },
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Orchid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    PixelProgress(chapterProgress, height = 10.dp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton(
                            text = if (dl.paused) "resume" else "pause",
                            icon = if (dl.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            accent = if (dl.paused) com.kurizu.kizuna.ui.theme.Lime else Mist,
                            modifier = Modifier.weight(1f)
                        ) {
                            vm.togglePauseDownloads()
                        }
                        PixelButton(
                            text = "skip",
                            icon = Icons.Default.Close,
                            accent = Mist,
                            modifier = Modifier.weight(0.85f)
                        ) {
                            vm.cancelChapterDownload(dl.currentChapterId)
                        }
                        PixelButton(
                            text = "stop all",
                            icon = Icons.Default.Close,
                            accent = PinkHot,
                            modifier = Modifier.weight(1f)
                        ) {
                            vm.cancelAllDownloads()
                        }
                    }

                    if (dl.queuedItems.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "queued (${dl.queuedItems.size})",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                        Spacer(Modifier.height(4.dp))
                        dl.queuedItems.take(25).forEach { (mId, cId) ->
                            val m = state.library.firstOrNull { it.id == mId }
                            val c = m?.chapters?.firstOrNull { it.id == cId }
                            if (m != null && c != null) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            c.title,
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = palette.cardText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            m.title,
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 7.sp,
                                            color = palette.cardTextSoft,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButtonPixel(
                                        icon = Icons.Default.Close,
                                        contentDescription = "Remove from queue",
                                        accent = Mist,
                                        size = 28.dp
                                    ) {
                                        vm.cancelChapterDownload(c.id)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (offlineMangas.isEmpty() && downloads == null) {
            item {
                EmptyState(
                    title = "no downloads yet",
                    body = "Open any online title and tap the download button on a chapter (or download all) to read offline."
                ) {
                    PixelButton("browse sources", icon = Icons.Default.MenuBook, onClick = onBrowse)
                }
            }
        }

        if (offlineMangas.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "offline chapters",
                        fontFamily = ChangoFamily,
                        fontSize = 20.sp,
                        color = Paper,
                        modifier = Modifier.weight(1f)
                    )
                    PixelButton("delete all", icon = Icons.Default.Delete, accent = PinkHot) {
                        confirmDeleteAll = true
                    }
                }
            }

            items(offlineMangas, key = { it.first.id }) { (manga, savedChapters) ->
                WindowCard(
                    title = manga.title.take(28),
                    badge = "${savedChapters.size} offline",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenManga(manga.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .width(44.dp)
                                .aspectRatio(0.7f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(2.dp, Ink, RoundedCornerShape(8.dp))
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
                            Text(
                                "${savedChapters.size} chapter${if (savedChapters.size == 1) "" else "s"} saved",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Orchid
                            )
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Delete,
                            contentDescription = "Delete all chapters for ${manga.title}",
                            accent = PinkHot,
                            size = 32.dp
                        ) {
                            vm.deleteAllMangaDownloads(manga.id)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    savedChapters.forEach { chapter ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardBgDim)
                                .clickable { onOpenReader(manga.id, chapter.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    chapter.title,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = palette.cardText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (manga.isNovel) "light novel · offline"
                                    else "${chapter.pages.size} pages · offline",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = palette.cardTextSoft
                                )
                            }
                            IconButtonPixel(
                                icon = Icons.Default.Delete,
                                contentDescription = "Delete chapter download",
                                accent = Mist,
                                size = 28.dp
                            ) {
                                vm.deleteChapterDownload(manga.id, chapter.id)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = palette.cardBg,
            title = { Text("delete all downloads?", fontFamily = ChangoFamily, fontSize = 20.sp, color = palette.cardText) },
            text = {
                Text(
                    "Removes all $totalOfflineChapters downloaded offline chapters from storage. Your shelf and reading progress stay intact.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    vm.deleteAllDownloads()
                }) { Text("DELETE ALL", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = PinkHot) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text("CANCEL", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
}
