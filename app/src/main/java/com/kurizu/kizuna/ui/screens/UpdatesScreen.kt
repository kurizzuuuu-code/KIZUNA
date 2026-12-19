package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.components.sourceLabel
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    state: PersistedState,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    onBrowse: () -> Unit,
    vm: KizunaViewModel
) {
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val updates = remember(state.library) {
        state.library.mapNotNull { manga ->
            val chapter = manga.chapters.maxByOrNull { it.addedAt } ?: return@mapNotNull null
            manga to chapter
        }.sortedByDescending { it.second.addedAt }
    }
    val onlineCount = remember(state.library) {
        state.library.count { it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:") }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "updates",
                subtitle = "swipe down to refresh"
            )
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { vm.refreshAllRemote() },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    WindowCard(
                        title = "updates.log",
                        badge = if (onlineCount > 0) "$onlineCount online" else "local only",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "♡",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = PinkHot
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (onlineCount > 0) {
                                    "Swipe down to check your online titles for new chapters. Local imports show up here as soon as you add them."
                                } else {
                                    "You're reading offline-first. Add an online title from Browse to pull in new chapter updates."
                                },
                                fontFamily = QuicksandFamily,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = LocalKizunaPalette.current.cardTextSoft,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (updates.isEmpty()) {
                    item {
                        EmptyState(
                            title = "all quiet",
                            body = "No chapters yet. Add something to your shelf and its newest chapter will land here."
                        ) {
                            PixelButton("browse sources", icon = Icons.Default.Explore, onClick = onBrowse)
                        }
                    }
                }

                items(updates, key = { it.first.id }) { (manga, chapter) ->
                    UpdateRow(
                        manga = manga,
                        chapter = chapter,
                        onOpen = { onOpenReader(manga.id, chapter.id) },
                        onLongPress = { onOpenManga(manga.id) }
                    )
                }

                if (updates.isNotEmpty()) {
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Sticker("♡ ${updates.count { !it.second.read }} unread", rotate = 2f, accent = Lilac)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdateRow(
    manga: Manga,
    chapter: Chapter,
    onOpen: () -> Unit,
    onLongPress: () -> Unit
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
                .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp, 66.dp)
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
                Spacer(Modifier.height(3.dp))
                Text(
                    "${sourceLabel(manga.source)} · ${relativeTime(chapter.addedAt)}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Lilac
                )
            }
            if (!chapter.read) {
                Text(
                    "new",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(LocalAccent.current)
                        .border(1.5.dp, Ink, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 3.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            IconButtonPixel(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Read chapter",
                accent = LocalAccent.current,
                size = 34.dp,
                onClick = onOpen
            )
        }
    }
}
