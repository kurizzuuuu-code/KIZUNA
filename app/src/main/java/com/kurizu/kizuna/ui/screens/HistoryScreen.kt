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
import androidx.compose.material.icons.filled.DeleteSweep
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
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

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
                    "p.${chapter.lastPage + 1}/${chapter.pageCount} · ${relativeTime(at)}",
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
