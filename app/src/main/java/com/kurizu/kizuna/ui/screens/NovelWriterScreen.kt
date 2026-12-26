package com.kurizu.kizuna.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.CoWriterAction
import com.kurizu.kizuna.data.GeminiCoWriter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.StoryNote
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class WriterCanvasColors(
    val bg: Color,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val accent: Color
)

@Composable
fun NovelWriterScreen(
    mangaId: String,
    initialChapterId: String,
    state: PersistedState,
    vm: KizunaViewModel,
    onBack: () -> Unit,
    onPreviewReader: (String, String) -> Unit
) {
    val manga = state.library.firstOrNull { it.id == mangaId }
    if (manga == null) {
        Box(Modifier.fillMaxSize().background(Color(0xFFFAF9F7)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Novel not found", fontFamily = QuicksandFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onBack) { Text("Go back") }
            }
        }
        return
    }

    val orderedChapters = remember(manga.chapters) { manga.readingOrderChapters }
    var activeChapterId by remember(mangaId, initialChapterId) {
        mutableStateOf(
            initialChapterId.takeIf { id -> orderedChapters.any { it.id == id } }
                ?: orderedChapters.lastOrNull()?.id.orEmpty()
        )
    }
    val activeChapter = orderedChapters.firstOrNull { it.id == activeChapterId }
        ?: orderedChapters.firstOrNull()

    var titleText by remember(activeChapter?.id) { mutableStateOf(activeChapter?.title.orEmpty()) }
    var bodyField by remember(activeChapter?.id) { mutableStateOf(TextFieldValue("")) }
    var loadedChapterId by remember { mutableStateOf<String?>(null) }
    var dirty by remember(activeChapter?.id) { mutableStateOf(false) }
    var saveStatus by remember(activeChapter?.id) { mutableStateOf("Saved") }

    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookInfo by remember { mutableStateOf(false) }
    var showTypography by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showGoalsDialog by remember { mutableStateOf(false) }
    var projectWordCount by remember(manga.id) { mutableStateOf(0) }
    var editingNote by remember { mutableStateOf<StoryNote?>(null) }
    var creatingNote by remember { mutableStateOf(false) }
    var chapterToDelete by remember { mutableStateOf<Chapter?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let { vm.exportStudioNovelTxt(manga.id, it) }
    }
    val mdExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        uri?.let { vm.exportStudioNovelMarkdown(manga.id, it) }
    }
    val docxExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { uri ->
        uri?.let { vm.exportStudioNovelDocx(manga.id, it) }
    }
    val epubExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/epub+zip")
    ) { uri ->
        uri?.let { vm.exportStudioNovelEpub(manga.id, it) }
    }
    val inlineImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            vm.addStudioChapterImage(manga.id, uri) { savedPath ->
                val text = bodyField.text
                val sel = bodyField.selection
                val start = sel.min.coerceIn(0, text.length)
                val end = sel.max.coerceIn(0, text.length)
                val snippet = "\n\n[[IMG:$savedPath]]\n\n"
                val updated = text.substring(0, start) + snippet + text.substring(end)
                val newCursor = (start + snippet.length).coerceIn(0, updated.length)
                bodyField = TextFieldValue(updated, selection = TextRange(newCursor))
                dirty = true
            }
        }
    }

    // Load chapter content from disk when active chapter changes
    LaunchedEffect(activeChapter?.id) {
        val ch = activeChapter ?: return@LaunchedEffect
        loadedChapterId = null
        titleText = ch.title
        val raw = vm.readStudioChapterText(manga.id, ch.id)
        bodyField = TextFieldValue(raw, selection = TextRange(raw.length))
        loadedChapterId = ch.id
        dirty = false
        saveStatus = "Saved"
    }

    val latestTitle by rememberUpdatedState(titleText)
    val latestBody by rememberUpdatedState(bodyField.text)
    val latestDirty by rememberUpdatedState(dirty)
    val latestChapterId by rememberUpdatedState(activeChapter?.id)

    fun flushSave(silent: Boolean = true) {
        val chId = latestChapterId ?: return
        if (loadedChapterId != chId) return
        vm.saveStudioChapter(
            mangaId = manga.id,
            chapterId = chId,
            title = latestTitle,
            bodyText = latestBody,
            silent = silent
        )
        dirty = false
        saveStatus = "Saved"
    }

    // Debounced auto-save
    LaunchedEffect(activeChapter?.id, titleText, bodyField.text, dirty) {
        val chId = activeChapter?.id ?: return@LaunchedEffect
        if (!dirty || loadedChapterId != chId) return@LaunchedEffect
        saveStatus = "Saving…"
        delay(1100)
        flushSave(silent = true)
    }

    // Auto-save when leaving screen or switching chapter
    DisposableEffect(activeChapter?.id) {
        onDispose {
            if (latestDirty) {
                flushSave(silent = true)
            }
        }
    }

    val settings = state.settings
    val accent = LocalAccent.current
    val canvas = remember(settings.readerBackground, settings.themeMode, accent) {
        when (settings.readerBackground) {
            "sepia" -> WriterCanvasColors(
                bg = Color(0xFFF6EFE2),
                surface = Color(0xFFEDE3D0),
                text = Color(0xFF33261A),
                muted = Color(0xFF7D6B57),
                divider = Color(0xFFDCCEB6),
                accent = Color(0xFF8C5A3C)
            )
            "gray" -> WriterCanvasColors(
                bg = Color(0xFF1F2026),
                surface = Color(0xFF2A2C34),
                text = Color(0xFFECEAF2),
                muted = Color(0xFF9794A6),
                divider = Color(0xFF353742),
                accent = accent
            )
            "black" -> if (settings.themeMode == "dark" || settings.themeMode == "amoled" ||
                (settings.themeMode == "custom" && settings.customThemeDark)
            ) {
                WriterCanvasColors(
                    bg = Color(0xFF14111A),
                    surface = Color(0xFF1F1A29),
                    text = Color(0xFFF2ECF9),
                    muted = Color(0xFF9F92B3),
                    divider = Color(0xFF2D263A),
                    accent = accent
                )
            } else {
                WriterCanvasColors(
                    bg = Color(0xFFFCFBFA),
                    surface = Color(0xFFF3F0F7),
                    text = Color(0xFF1D1924),
                    muted = Color(0xFF7A7287),
                    divider = Color(0xFFE7E2EE),
                    accent = Color(0xFF6B4EFF)
                )
            }
            else -> WriterCanvasColors(
                bg = Color(0xFFFCFBFA),
                surface = Color(0xFFF3F0F7),
                text = Color(0xFF1D1924),
                muted = Color(0xFF7A7287),
                divider = Color(0xFFE7E2EE),
                accent = Color(0xFF6B4EFF)
            )
        }
    }

    val bodyFontFamily = when (settings.novelFontFamily) {
        "sans" -> QuicksandFamily
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Serif
    }
    val fontSizeSp = settings.novelFontSize.coerceIn(14, 26)
    val wordCount = remember(bodyField.text) {
        val trimmed = bodyField.text.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
    }
    val charCount = bodyField.text.length
    val readMins = (wordCount / 220).coerceAtLeast(if (wordCount > 0) 1 else 0)

    fun insertAtCursor(snippet: String, cursorOffsetFromEnd: Int = 0) {
        val text = bodyField.text
        val sel = bodyField.selection
        val start = sel.min.coerceIn(0, text.length)
        val end = sel.max.coerceIn(0, text.length)
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val newCursor = (start + snippet.length - cursorOffsetFromEnd).coerceIn(0, updated.length)
        bodyField = TextFieldValue(updated, selection = TextRange(newCursor))
        dirty = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(canvas.bg)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Minimal clean top bar
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (dirty) flushSave(silent = true)
                    onBack()
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = canvas.text
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .clickable { showBookInfo = true }
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    manga.title,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = canvas.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (dirty) Color(0xFFF5A623) else Color(0xFF34C759))
                    )
                    Text(
                        saveStatus,
                        fontFamily = QuicksandFamily,
                        fontSize = 11.sp,
                        color = canvas.muted
                    )
                }
            }
            IconButton(onClick = { showNotesSheet = true }) {
                Icon(
                    Icons.Default.Description,
                    contentDescription = "Story notes",
                    tint = canvas.text
                )
            }
            IconButton(onClick = { showChaptersSheet = true }) {
                Icon(
                    Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = "Chapters",
                    tint = canvas.text
                )
            }
            IconButton(onClick = { showTypography = true }) {
                Icon(
                    Icons.Default.TextFields,
                    contentDescription = "Writing style",
                    tint = canvas.text
                )
            }
            IconButton(
                onClick = {
                    if (dirty) flushSave(silent = true)
                    activeChapter?.let { onPreviewReader(manga.id, it.id) }
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = "Preview in reader",
                    tint = canvas.text
                )
            }
        }

        HorizontalDivider(color = canvas.divider, thickness = 1.dp)

        if (activeChapter == null) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "No chapters yet",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = canvas.text
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create your first chapter to start writing.",
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        color = canvas.muted
                    )
                    Spacer(Modifier.height(16.dp))
                    CleanPillButton(
                        label = "New Chapter",
                        icon = Icons.Default.Add,
                        bg = canvas.accent,
                        fg = Color.White
                    ) {
                        vm.createStudioChapter(manga.id) { newId -> activeChapterId = newId }
                    }
                }
            }
        } else {
            // Clean distraction-free writing canvas
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    "CHAPTER ${activeChapter.number.ifBlank { (orderedChapters.indexOf(activeChapter) + 1).toString() }}",
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    color = canvas.muted
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth()) {
                    if (titleText.isEmpty()) {
                        Text(
                            "Chapter title…",
                            fontFamily = bodyFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = canvas.muted.copy(alpha = 0.5f)
                        )
                    }
                    BasicTextField(
                        value = titleText,
                        onValueChange = {
                            titleText = it
                            dirty = true
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(canvas.accent),
                        textStyle = TextStyle(
                            fontFamily = bodyFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            lineHeight = 32.sp,
                            color = canvas.text
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = canvas.divider.copy(alpha = 0.7f), thickness = 1.dp)
                Spacer(Modifier.height(18.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 420.dp)
                ) {
                    if (bodyField.text.isEmpty()) {
                        Text(
                            "Start writing your story…\n\nTip: Leave a blank line between paragraphs for clean spacing in the reader.",
                            fontFamily = bodyFontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.65f).sp,
                            color = canvas.muted.copy(alpha = 0.55f)
                        )
                    }
                    BasicTextField(
                        value = bodyField,
                        onValueChange = {
                            bodyField = it
                            dirty = true
                        },
                        cursorBrush = SolidColor(canvas.accent),
                        textStyle = TextStyle(
                            fontFamily = bodyFontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.65f).sp,
                            color = canvas.text
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 420.dp)
                    )
                }
                Spacer(Modifier.height(48.dp))
            }

            // Minimal bottom writing bar (sticks above keyboard)
            HorizontalDivider(color = canvas.divider, thickness = 1.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(canvas.surface.copy(alpha = 0.75f))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val chapterGoal = manga.chapterWordGoal.coerceAtLeast(100)
                val chapterPct = (wordCount.toFloat() / chapterGoal.toFloat()).coerceIn(0f, 1f)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (dirty) flushSave(silent = true)
                            showGoalsDialog = true
                        }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Text(
                        "$wordCount / $chapterGoal w · ~$readMins min",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = if (wordCount >= chapterGoal) Color(0xFF34C759) else canvas.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(0.85f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(canvas.divider)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(chapterPct)
                                .height(4.dp)
                                .background(if (wordCount >= chapterGoal) Color(0xFF34C759) else canvas.accent)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "$charCount chars · tap for goals",
                        fontFamily = QuicksandFamily,
                        fontSize = 10.sp,
                        color = canvas.muted
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickInsertChip("—", canvas) { insertAtCursor("—") }
                    QuickInsertChip("“”", canvas) { insertAtCursor("“”", cursorOffsetFromEnd = 1) }
                    QuickInsertChip("***", canvas) { insertAtCursor("\n\n***\n\n") }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(canvas.accent.copy(alpha = 0.14f))
                            .border(1.dp, canvas.accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable { showAiSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Gemini AI Co-Writer",
                            tint = canvas.accent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(canvas.bg)
                            .border(1.dp, canvas.divider, RoundedCornerShape(10.dp))
                            .clickable { inlineImagePicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = "Insert illustration",
                            tint = canvas.text,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (dirty) canvas.accent else canvas.surface)
                            .border(1.dp, canvas.divider, RoundedCornerShape(10.dp))
                            .clickable { flushSave(silent = false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Save chapter",
                            tint = if (dirty) Color.White else canvas.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // Chapters manager dialog
    if (showAiSheet) {
        val sel = bodyField.selection
        val selectedSnippet = if (sel.length > 0) {
            bodyField.text.substring(
                sel.min.coerceIn(0, bodyField.text.length),
                sel.max.coerceIn(0, bodyField.text.length)
            )
        } else ""
        GeminiCoWriterDialog(
            manga = manga,
            chapterTitle = titleText,
            chapterText = bodyField.text,
            selectedText = selectedSnippet,
            apiKey = settings.geminiApiKey,
            selectedModel = settings.geminiModel,
            canvas = canvas,
            vm = vm,
            onDismiss = { showAiSheet = false },
            onInsertAtCursor = { generated ->
                val text = bodyField.text
                val s = bodyField.selection
                val start = s.min.coerceIn(0, text.length)
                val end = s.max.coerceIn(0, text.length)
                val needsLeadingBreak = start > 0 && !text.substring(0, start).endsWith("\n\n") && s.length == 0
                val prefix = if (needsLeadingBreak) {
                    if (text.substring(0, start).endsWith("\n")) "\n" else "\n\n"
                } else ""
                val piece = prefix + generated.trim()
                val updated = text.substring(0, start) + piece + text.substring(end)
                val newCursor = (start + piece.length).coerceIn(0, updated.length)
                bodyField = TextFieldValue(updated, selection = TextRange(newCursor))
                dirty = true
                showAiSheet = false
            },
            onAppendToChapter = { generated ->
                val trimmed = bodyField.text.trimEnd()
                val updated = if (trimmed.isEmpty()) generated.trim() else "$trimmed\n\n${generated.trim()}"
                bodyField = TextFieldValue(updated, selection = TextRange(updated.length))
                dirty = true
                showAiSheet = false
            },
            onSaveAsNote = { noteTitle, noteBody ->
                vm.saveStoryNote(manga.id, null, noteTitle, "Plot", noteBody)
                showAiSheet = false
            }
        )
    }

    if (showChaptersSheet) {
        Dialog(
            onDismissRequest = { showChaptersSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = canvas.bg,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .border(1.dp, canvas.divider, RoundedCornerShape(20.dp))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Chapters",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = canvas.text
                            )
                            Text(
                                "${orderedChapters.size} chapter${if (orderedChapters.size == 1) "" else "s"}",
                                fontFamily = QuicksandFamily,
                                fontSize = 12.sp,
                                color = canvas.muted
                            )
                        }
                        CleanPillButton(
                            label = "New",
                            icon = Icons.Default.Add,
                            bg = canvas.accent,
                            fg = Color.White
                        ) {
                            if (dirty) flushSave(silent = true)
                            showChaptersSheet = false
                            vm.createStudioChapter(manga.id) { newId -> activeChapterId = newId }
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { showChaptersSheet = false }) {
                            Icon(Icons.Default.Close, "Close", tint = canvas.muted)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(orderedChapters, key = { it.id }) { ch ->
                            val isCurrent = ch.id == activeChapter?.id
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) canvas.accent.copy(alpha = 0.14f) else canvas.surface)
                                    .border(
                                        1.dp,
                                        if (isCurrent) canvas.accent else canvas.divider,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (dirty) flushSave(silent = true)
                                        activeChapterId = ch.id
                                        showChaptersSheet = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    ch.number.ifBlank { "•" },
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isCurrent) canvas.accent else canvas.muted,
                                    modifier = Modifier.width(28.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        ch.title,
                                        fontFamily = QuicksandFamily,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = canvas.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (ch.pageCountHint > 0) "${ch.pageCountHint} paragraphs" else "Empty draft",
                                        fontFamily = QuicksandFamily,
                                        fontSize = 11.sp,
                                        color = canvas.muted
                                    )
                                }
                                if (orderedChapters.size > 1) {
                                    IconButton(
                                        onClick = { chapterToDelete = ch },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete chapter",
                                            tint = canvas.muted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CleanPillButton(
                            label = "Book Info",
                            icon = Icons.Default.Edit,
                            bg = canvas.surface,
                            fg = canvas.text,
                            modifier = Modifier.weight(1f)
                        ) {
                            showChaptersSheet = false
                            showBookInfo = true
                        }
                        CleanPillButton(
                            label = "Notes (${manga.notes.size})",
                            icon = Icons.Default.Description,
                            bg = canvas.surface,
                            fg = canvas.text,
                            modifier = Modifier.weight(1f)
                        ) {
                            showChaptersSheet = false
                            showNotesSheet = true
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CleanPillButton(
                            label = "Export .epub",
                            icon = Icons.Default.FileDownload,
                            bg = canvas.accent,
                            fg = Color.White,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (dirty) flushSave(silent = true)
                            showChaptersSheet = false
                            val safeName = manga.title.replace(Regex("[^a-zA-Z0-9._ -]"), "").ifBlank { "novel" }
                            epubExportLauncher.launch("$safeName.epub")
                        }
                        CleanPillButton(
                            label = "Export .docx",
                            icon = Icons.Default.FileDownload,
                            bg = canvas.surface,
                            fg = canvas.text,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (dirty) flushSave(silent = true)
                            showChaptersSheet = false
                            val safeName = manga.title.replace(Regex("[^a-zA-Z0-9._ -]"), "").ifBlank { "novel" }
                            docxExportLauncher.launch("$safeName.docx")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CleanPillButton(
                            label = "Export .md",
                            icon = Icons.Default.FileDownload,
                            bg = canvas.surface,
                            fg = canvas.text,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (dirty) flushSave(silent = true)
                            showChaptersSheet = false
                            val safeName = manga.title.replace(Regex("[^a-zA-Z0-9._ -]"), "").ifBlank { "novel" }
                            mdExportLauncher.launch("$safeName.md")
                        }
                        CleanPillButton(
                            label = "Export .txt",
                            icon = Icons.Default.FileDownload,
                            bg = canvas.surface,
                            fg = canvas.text,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (dirty) flushSave(silent = true)
                            showChaptersSheet = false
                            val safeName = manga.title.replace(Regex("[^a-zA-Z0-9._ -]"), "").ifBlank { "novel" }
                            exportLauncher.launch("$safeName.txt")
                        }
                    }
                }
            }
        }
    }

    // Word-count goals & milestones dialog
    if (showGoalsDialog) {
        LaunchedEffect(showGoalsDialog, manga.chapters, wordCount) {
            projectWordCount = vm.computeStudioTotalWords(manga.id)
        }
        WordGoalsDialog(
            mangaTitle = manga.title,
            currentChapterWords = wordCount,
            totalProjectWords = maxOf(projectWordCount, wordCount),
            initialProjectGoal = manga.wordGoal,
            initialChapterGoal = manga.chapterWordGoal,
            canvas = canvas,
            onSave = { pGoal, cGoal ->
                vm.updateStudioWordGoals(manga.id, pGoal, cGoal)
                showGoalsDialog = false
            },
            onDismiss = { showGoalsDialog = false }
        )
    }

    // Delete chapter confirmation
    chapterToDelete?.let { ch ->
        AlertDialog(
            onDismissRequest = { chapterToDelete = null },
            containerColor = canvas.bg,
            titleContentColor = canvas.text,
            textContentColor = canvas.muted,
            title = { Text("Delete chapter?", fontFamily = QuicksandFamily, fontWeight = FontWeight.Bold) },
            text = { Text("Delete “${ch.title}” permanently? This cannot be undone.", fontFamily = QuicksandFamily) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val wasActive = ch.id == activeChapter?.id
                        val fallback = orderedChapters.firstOrNull { it.id != ch.id }?.id.orEmpty()
                        chapterToDelete = null
                        vm.deleteStudioChapter(manga.id, ch.id)
                        if (wasActive) activeChapterId = fallback
                    }
                ) {
                    Text("Delete", color = Color(0xFFE53935), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { chapterToDelete = null }) {
                    Text("Cancel", color = canvas.muted)
                }
            }
        )
    }

    // Typography & canvas style dialog
    if (showTypography) {
        Dialog(
            onDismissRequest = { showTypography = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = canvas.bg,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(20.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .border(1.dp, canvas.divider, RoundedCornerShape(20.dp))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Writing style",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = canvas.text,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showTypography = false }) {
                            Icon(Icons.Default.Close, "Close", tint = canvas.muted)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Font size · ${fontSizeSp}sp", fontFamily = QuicksandFamily, fontSize = 12.sp, color = canvas.muted)
                    Slider(
                        value = fontSizeSp.toFloat(),
                        onValueChange = { v -> vm.updateSettings { it.copy(novelFontSize = v.toInt()) } },
                        valueRange = 14f..26f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = canvas.accent,
                            activeTrackColor = canvas.accent,
                            inactiveTrackColor = canvas.divider
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Font family", fontFamily = QuicksandFamily, fontSize = 12.sp, color = canvas.muted)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("serif" to "Serif", "sans" to "Sans", "mono" to "Mono").forEach { (id, label) ->
                            CleanOptionChip(label, selected = settings.novelFontFamily == id, canvas = canvas) {
                                vm.updateSettings { it.copy(novelFontFamily = id) }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Paper canvas", fontFamily = QuicksandFamily, fontSize = 12.sp, color = canvas.muted)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "white" to "Paper",
                            "sepia" to "Sepia",
                            "gray" to "Slate",
                            "black" to "Night"
                        ).forEach { (id, label) ->
                            CleanOptionChip(label, selected = settings.readerBackground == id, canvas = canvas) {
                                vm.updateSettings { it.copy(readerBackground = id) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Book info & metadata editor dialog
    if (showBookInfo) {
        NovelMetaDialog(
            initialTitle = manga.title,
            initialAuthor = manga.author,
            initialDescription = manga.description,
            initialTags = manga.tags,
            initialStatus = manga.status,
            initialCover = manga.cover,
            confirmLabel = "Save Changes",
            onDismiss = { showBookInfo = false },
            onConfirm = { title, author, desc, tags, status, coverUri ->
                showBookInfo = false
                vm.updateStudioNovelMeta(
                    mangaId = manga.id,
                    title = title,
                    author = author,
                    description = desc,
                    tags = tags,
                    status = status,
                    coverUri = coverUri
                )
            }
        )
    }

    // Story Notes / Characters / Worldbuilding sheet
    if (showNotesSheet) {
        var noteFilter by remember { mutableStateOf("All") }
        val filteredNotes = remember(manga.notes, noteFilter) {
            if (noteFilter == "All") manga.notes
            else manga.notes.filter { it.category.equals(noteFilter, ignoreCase = true) }
        }
        Dialog(
            onDismissRequest = { showNotesSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = canvas.bg,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(18.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .border(1.dp, canvas.divider, RoundedCornerShape(20.dp))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Story Notes",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = canvas.text
                            )
                            Text(
                                "Characters, worldbuilding & plot outlines",
                                fontFamily = QuicksandFamily,
                                fontSize = 11.sp,
                                color = canvas.muted
                            )
                        }
                        CleanPillButton(
                            label = "New",
                            icon = Icons.Default.Add,
                            bg = canvas.accent,
                            fg = Color.White
                        ) {
                            creatingNote = true
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { showNotesSheet = false }) {
                            Icon(Icons.Default.Close, "Close", tint = canvas.muted)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Character", "World", "Plot", "Note").forEach { cat ->
                            CleanOptionChip(cat, selected = noteFilter == cat, canvas = canvas) {
                                noteFilter = cat
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (filteredNotes.isEmpty()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No notes yet. Tap + New to track characters, places, or plot twists.",
                                fontFamily = QuicksandFamily,
                                fontSize = 13.sp,
                                color = canvas.muted
                            )
                        }
                    } else {
                        LazyColumn(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredNotes, key = { it.id }) { note ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(canvas.surface)
                                        .border(1.dp, canvas.divider, RoundedCornerShape(12.dp))
                                        .clickable { editingNote = note }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                note.category.uppercase(),
                                                fontFamily = QuicksandFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = canvas.accent
                                            )
                                            Text(
                                                note.title,
                                                fontFamily = QuicksandFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = canvas.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (note.body.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                note.body,
                                                fontFamily = QuicksandFamily,
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp,
                                                color = canvas.muted,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { vm.deleteStoryNote(manga.id, note.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Delete note", tint = canvas.muted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNote || editingNote != null) {
        val current = editingNote
        var nTitle by remember(current?.id, creatingNote) { mutableStateOf(current?.title.orEmpty()) }
        var nCategory by remember(current?.id, creatingNote) { mutableStateOf(current?.category ?: "Character") }
        var nBody by remember(current?.id, creatingNote) { mutableStateOf(current?.body.orEmpty()) }
        Dialog(
            onDismissRequest = {
                creatingNote = false
                editingNote = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = canvas.bg,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .padding(18.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .border(1.dp, canvas.divider, RoundedCornerShape(20.dp))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        if (current == null) "New Note" else "Edit Note",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = canvas.text
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Character", "World", "Plot", "Note").forEach { cat ->
                            CleanOptionChip(cat, selected = nCategory == cat, canvas = canvas) {
                                nCategory = cat
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    CleanInputBox(
                        label = "Title",
                        value = nTitle,
                        placeholder = "e.g. Aria — Main Protagonist",
                        singleLine = true,
                        onValueChange = { nTitle = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    CleanInputBox(
                        label = "Details",
                        value = nBody,
                        placeholder = "Appearance, motivation, backstory, or plot beats…",
                        singleLine = false,
                        minHeight = 130,
                        onValueChange = { nBody = it }
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            creatingNote = false
                            editingNote = null
                        }) {
                            Text("Cancel", color = canvas.muted)
                        }
                        Spacer(Modifier.width(8.dp))
                        CleanPillButton(
                            label = "Save Note",
                            icon = Icons.Default.Check,
                            bg = canvas.accent,
                            fg = Color.White
                        ) {
                            vm.saveStoryNote(manga.id, current?.id, nTitle, nCategory, nBody)
                            creatingNote = false
                            editingNote = null
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewNovelDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, author: String, description: String, tags: List<String>, coverUri: Uri?) -> Unit
) {
    NovelMetaDialog(
        initialTitle = "",
        initialAuthor = "",
        initialDescription = "",
        initialTags = listOf("Fantasy"),
        initialStatus = "ongoing",
        initialCover = "",
        confirmLabel = "Start Writing",
        dialogTitle = "New Novel",
        onDismiss = onDismiss,
        onConfirm = { title, author, desc, tags, _, coverUri ->
            onCreate(title, author, desc, tags, coverUri)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NovelMetaDialog(
    initialTitle: String,
    initialAuthor: String,
    initialDescription: String,
    initialTags: List<String>,
    initialStatus: String,
    initialCover: String,
    confirmLabel: String,
    dialogTitle: String = "Book Details",
    onDismiss: () -> Unit,
    onConfirm: (title: String, author: String, description: String, tags: List<String>, status: String, coverUri: Uri?) -> Unit
) {
    val palette = LocalKizunaPalette.current
    val accent = LocalAccent.current
    var title by remember { mutableStateOf(initialTitle) }
    var author by remember { mutableStateOf(initialAuthor) }
    var description by remember { mutableStateOf(initialDescription) }
    var status by remember { mutableStateOf(initialStatus.ifBlank { "ongoing" }) }
    var selectedTags by remember { mutableStateOf(initialTags.toSet()) }
    var pickedCoverUri by remember { mutableStateOf<Uri?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pickedCoverUri = uri
    }

    val genres = listOf(
        "Fantasy", "Romance", "Isekai", "Action", "Sci-Fi",
        "Slice of Life", "Mystery", "Drama", "Horror", "Comedy"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.cardBg,
            tonalElevation = 8.dp,
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .border(1.5.dp, palette.border.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        dialogTitle,
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = palette.cardText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, "Close", tint = palette.cardTextSoft)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Cover picker + Title/Author
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier
                            .width(82.dp)
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.chipBg)
                            .border(1.5.dp, palette.border.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .clickable { coverPicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        val previewModel = pickedCoverUri?.toString() ?: initialCover
                        if (previewModel.isNotBlank()) {
                            CoverArt(previewModel, Modifier.fillMaxSize(), title.ifBlank { "Cover" })
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Image, null, tint = palette.cardTextSoft, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Cover",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 10.sp,
                                    color = palette.cardTextSoft
                                )
                            }
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanInputBox(
                            label = "Title",
                            value = title,
                            placeholder = "My Light Novel",
                            singleLine = true,
                            onValueChange = { title = it }
                        )
                        CleanInputBox(
                            label = "Author",
                            value = author,
                            placeholder = "Your pen name",
                            singleLine = true,
                            onValueChange = { author = it }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                CleanInputBox(
                    label = "Synopsis",
                    value = description,
                    placeholder = "What is your story about?",
                    singleLine = false,
                    minHeight = 84,
                    onValueChange = { description = it }
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "Status",
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ongoing" to "Ongoing", "completed" to "Completed", "draft" to "Draft").forEach { (key, label) ->
                        val active = status == key
                        Text(
                            label,
                            fontFamily = QuicksandFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (active) Color(0xFF1A1025) else palette.cardText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else palette.chipBg)
                                .clickable { status = key }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "Genres",
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    genres.forEach { genre ->
                        val active = selectedTags.any { it.equals(genre, ignoreCase = true) }
                        Text(
                            genre,
                            fontFamily = QuicksandFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (active) Color(0xFF1A1025) else palette.cardText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else palette.chipBg)
                                .clickable {
                                    selectedTags = if (active) {
                                        selectedTags.filterNot { it.equals(genre, ignoreCase = true) }.toSet()
                                    } else {
                                        selectedTags + genre
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontFamily = QuicksandFamily, color = palette.cardTextSoft)
                    }
                    Spacer(Modifier.width(8.dp))
                    CleanPillButton(
                        label = confirmLabel,
                        icon = Icons.Default.Edit,
                        bg = accent,
                        fg = Color(0xFF1A1025)
                    ) {
                        onConfirm(
                            title.trim().ifBlank { "Untitled Novel" },
                            author.trim(),
                            description.trim(),
                            selectedTags.toList(),
                            status,
                            pickedCoverUri
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanInputBox(
    label: String,
    value: String,
    placeholder: String,
    singleLine: Boolean,
    minHeight: Int = 42,
    onValueChange: (String) -> Unit
) {
    val palette = LocalKizunaPalette.current
    Column {
        Text(
            label,
            fontFamily = QuicksandFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = palette.cardTextSoft
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.chipBg)
                .border(1.dp, palette.border.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    fontFamily = QuicksandFamily,
                    fontSize = 14.sp,
                    color = palette.cardTextSoft.copy(alpha = 0.65f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                cursorBrush = SolidColor(palette.cardText),
                textStyle = TextStyle(
                    fontFamily = QuicksandFamily,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = palette.cardText
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun QuickInsertChip(
    label: String,
    canvas: WriterCanvasColors,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(canvas.bg)
            .border(1.dp, canvas.divider, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = QuicksandFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = canvas.text
        )
    }
}

@Composable
private fun CleanOptionChip(
    label: String,
    selected: Boolean,
    canvas: WriterCanvasColors,
    onClick: () -> Unit
) {
    Text(
        label,
        fontFamily = QuicksandFamily,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        fontSize = 13.sp,
        color = if (selected) Color.White else canvas.text,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) canvas.accent else canvas.surface)
            .border(1.dp, if (selected) canvas.accent else canvas.divider, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun CleanPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            fontFamily = QuicksandFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = fg
        )
    }
}

@Composable
private fun GeminiCoWriterDialog(
    manga: Manga,
    chapterTitle: String,
    chapterText: String,
    selectedText: String,
    apiKey: String,
    selectedModel: String,
    canvas: WriterCanvasColors,
    vm: KizunaViewModel,
    onDismiss: () -> Unit,
    onInsertAtCursor: (String) -> Unit,
    onAppendToChapter: (String) -> Unit,
    onSaveAsNote: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editingKey by remember(apiKey) { mutableStateOf(apiKey.isBlank()) }
    var keyDraft by remember(apiKey) { mutableStateOf(apiKey) }
    var revealKey by remember { mutableStateOf(false) }
    var testingKey by remember { mutableStateOf(false) }
    var keyStatusError by remember { mutableStateOf<String?>(null) }

    var action by remember { mutableStateOf(CoWriterAction.CONTINUE) }
    var stylePreset by remember { mutableStateOf("match") }
    var includeNotes by remember { mutableStateOf(manga.notes.isNotEmpty()) }
    var customPrompt by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var liveModels by remember(apiKey) { mutableStateOf(GeminiCoWriter.availableModels) }

    LaunchedEffect(apiKey) {
        if (apiKey.isNotBlank()) {
            vm.fetchGeminiModels(apiKey).onSuccess { list ->
                if (list.isNotEmpty()) {
                    liveModels = list
                    if (list.none { it.first == selectedModel }) {
                        vm.updateSettings { it.copy(geminiModel = list.first().first) }
                    }
                }
            }
        }
    }

    fun triggerGenerate() {
        if (generating) return
        generating = true
        errorText = null
        scope.launch {
            vm.runGeminiCoWriter(
                action = action,
                stylePreset = stylePreset,
                novelTitle = manga.title,
                novelSynopsis = manga.description,
                chapterTitle = chapterTitle,
                chapterText = chapterText,
                selectedText = selectedText,
                storyNotes = manga.notes,
                includeNotes = includeNotes,
                customInstruction = customPrompt
            ).onSuccess { text ->
                resultText = text
            }.onFailure { err ->
                errorText = vm.friendlyError(err)
            }
            generating = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = canvas.bg,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .border(1.dp, canvas.divider, RoundedCornerShape(22.dp))
            ) {
                Column(
                    Modifier
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp)
                ) {
                    // Header
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(canvas.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = canvas.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Gemini AI Co-Writer",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = canvas.text
                            )
                            Text(
                                if (apiKey.isBlank()) "Free Tier · Google Account"
                                else "Connected · ${liveModels.firstOrNull { it.first == selectedModel }?.second ?: selectedModel}",
                                fontFamily = QuicksandFamily,
                                fontSize = 11.sp,
                                color = canvas.muted
                            )
                        }
                        if (apiKey.isNotBlank()) {
                            IconButton(onClick = {
                                editingKey = !editingKey
                                keyStatusError = null
                            }) {
                                Icon(
                                    Icons.Default.Key,
                                    contentDescription = "Manage Gemini API key",
                                    tint = if (editingKey) canvas.accent else canvas.muted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, "Close", tint = canvas.muted)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = canvas.divider, thickness = 1.dp)
                    Spacer(Modifier.height(14.dp))

                    if (editingKey || apiKey.isBlank()) {
                        // 2-step Google AI Studio Free Tier Setup
                        Text(
                            "Connect your free Google Gemini key",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = canvas.text
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Google AI Studio gives a free daily Gemini tier using your Google account (no credit card required). Your key stays saved privately on this device.",
                            fontFamily = QuicksandFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = canvas.muted
                        )
                        Spacer(Modifier.height(12.dp))

                        // Step 1: Open Google AI Studio
                        CleanPillButton(
                            label = "1. Sign in with Google → Get Free Key",
                            icon = Icons.Default.OpenInNew,
                            bg = canvas.accent.copy(alpha = 0.14f),
                            fg = canvas.accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, canvas.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        ) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(GeminiCoWriter.AI_STUDIO_KEY_URL))
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            "2. Paste your API key below",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = canvas.text
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(canvas.surface)
                                .border(1.dp, canvas.divider, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (keyDraft.isEmpty()) {
                                    Text(
                                        "AIzaSy...",
                                        fontFamily = QuicksandFamily,
                                        fontSize = 13.sp,
                                        color = canvas.muted.copy(alpha = 0.6f)
                                    )
                                }
                                BasicTextField(
                                    value = keyDraft,
                                    onValueChange = {
                                        keyDraft = it.trim()
                                        keyStatusError = null
                                    },
                                    singleLine = true,
                                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    cursorBrush = SolidColor(canvas.accent),
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        color = canvas.text
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                if (revealKey) "Hide" else "Show",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = canvas.accent,
                                modifier = Modifier
                                    .clickable { revealKey = !revealKey }
                                    .padding(start = 8.dp)
                            )
                        }

                        if (keyStatusError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                keyStatusError.orEmpty(),
                                fontFamily = QuicksandFamily,
                                fontSize = 12.sp,
                                color = Color(0xFFE05263)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (apiKey.isNotBlank()) {
                                CleanPillButton(
                                    label = "Disconnect",
                                    bg = canvas.surface,
                                    fg = Color(0xFFE05263),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    vm.updateSettings { it.copy(geminiApiKey = "") }
                                    keyDraft = ""
                                    resultText = ""
                                    editingKey = true
                                }
                            }
                            CleanPillButton(
                                label = if (testingKey) "Verifying…" else "Connect & Verify",
                                icon = if (testingKey) null else Icons.Default.Check,
                                bg = canvas.accent,
                                fg = Color.White,
                                modifier = Modifier.weight(1.4f)
                            ) {
                                if (testingKey) return@CleanPillButton
                                val clean = keyDraft.trim()
                                if (clean.isBlank()) {
                                    keyStatusError = "Paste your Gemini API key from Google AI Studio first."
                                    return@CleanPillButton
                                }
                                testingKey = true
                                keyStatusError = null
                                scope.launch {
                                    vm.connectGeminiApiKey(clean, selectedModel)
                                        .onSuccess { (workingModel, models, warning) ->
                                            if (models.isNotEmpty()) liveModels = models
                                            vm.updateSettings {
                                                it.copy(
                                                    geminiApiKey = clean,
                                                    geminiModel = workingModel
                                                )
                                            }
                                            errorText = warning
                                            editingKey = false
                                        }
                                        .onFailure { err ->
                                            keyStatusError = vm.friendlyError(err)
                                        }
                                    testingKey = false
                                }
                            }
                        }
                    } else {
                        // Connected Studio Mode
                        Text(
                            "What should Gemini help with?",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = canvas.muted
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CoWriterAction.entries.forEach { item ->
                                CleanOptionChip(
                                    label = item.label,
                                    selected = action == item,
                                    canvas = canvas
                                ) {
                                    action = item
                                    errorText = null
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            action.subtitle,
                            fontFamily = QuicksandFamily,
                            fontSize = 11.sp,
                            color = canvas.muted
                        )

                        if (selectedText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Using highlighted passage (${selectedText.length} chars)",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = canvas.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(canvas.accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Writing Style",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = canvas.muted
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GeminiCoWriter.stylePresets.forEach { (id, label) ->
                                CleanOptionChip(
                                    label = label,
                                    selected = stylePreset == id,
                                    canvas = canvas
                                ) { stylePreset = id }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            liveModels.forEach { (id, label) ->
                                CleanOptionChip(
                                    label = label,
                                    selected = selectedModel == id,
                                    canvas = canvas
                                ) {
                                    vm.updateSettings { it.copy(geminiModel = id) }
                                }
                            }
                            if (manga.notes.isNotEmpty()) {
                                CleanOptionChip(
                                    label = "Notes (${manga.notes.size})",
                                    selected = includeNotes,
                                    canvas = canvas
                                ) { includeNotes = !includeNotes }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(canvas.surface)
                                .border(1.dp, canvas.divider, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (customPrompt.isEmpty()) {
                                Text(
                                    if (action == CoWriterAction.CUSTOM)
                                        "Ask anything (e.g. 'Write a tense sword duel intro')…"
                                    else
                                        "Optional direction (e.g. 'end on a cliffhanger', 'add humor')…",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 12.sp,
                                    color = canvas.muted.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = customPrompt,
                                onValueChange = { customPrompt = it },
                                cursorBrush = SolidColor(canvas.accent),
                                textStyle = TextStyle(
                                    fontFamily = QuicksandFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = canvas.text
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 38.dp, max = 90.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (generating) canvas.accent.copy(alpha = 0.65f) else canvas.accent)
                                .clickable(enabled = !generating) { triggerGenerate() }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (generating) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Gemini is writing…",
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                            } else {
                                Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Generate with Gemini",
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                            }
                        }

                        if (errorText != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                errorText.orEmpty(),
                                fontFamily = QuicksandFamily,
                                fontSize = 12.sp,
                                color = Color(0xFFE05263)
                            )
                        }

                        if (resultText.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(canvas.surface)
                                    .border(1.dp, canvas.divider, RoundedCornerShape(14.dp))
                                    .padding(14.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Suggestion",
                                        fontFamily = QuicksandFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = canvas.accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { triggerGenerate() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Regenerate",
                                            tint = canvas.muted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    resultText,
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp,
                                    color = canvas.text
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CleanPillButton(
                                        label = if (selectedText.isNotBlank()) "Replace Selection" else "Insert at Cursor",
                                        bg = canvas.accent,
                                        fg = Color.White,
                                        modifier = Modifier.weight(1f)
                                    ) { onInsertAtCursor(resultText) }
                                    CleanPillButton(
                                        label = "Append",
                                        bg = canvas.bg,
                                        fg = canvas.text,
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .border(1.dp, canvas.divider, RoundedCornerShape(12.dp))
                                    ) { onAppendToChapter(resultText) }
                                }
                                if (action == CoWriterAction.BRAINSTORM || action == CoWriterAction.CUSTOM) {
                                    Spacer(Modifier.height(8.dp))
                                    CleanPillButton(
                                        label = "Save as Story Note",
                                        icon = Icons.Default.Description,
                                        bg = canvas.bg,
                                        fg = canvas.accent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, canvas.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    ) {
                                        val title = if (action == CoWriterAction.BRAINSTORM) {
                                            "AI Ideas · ${chapterTitle.ifBlank { "Chapter" }}"
                                        } else {
                                            customPrompt.trim().take(36).ifBlank { "AI Note" }
                                        }
                                        onSaveAsNote(title, resultText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordGoalsDialog(
    mangaTitle: String,
    currentChapterWords: Int,
    totalProjectWords: Int,
    initialProjectGoal: Int,
    initialChapterGoal: Int,
    canvas: WriterCanvasColors,
    onSave: (projectGoal: Int, chapterGoal: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var projText by remember(initialProjectGoal) { mutableStateOf(initialProjectGoal.toString()) }
    var chapText by remember(initialChapterGoal) { mutableStateOf(initialChapterGoal.toString()) }
    val projGoal = projText.toIntOrNull()?.coerceIn(500, 500_000) ?: initialProjectGoal.coerceAtLeast(500)
    val chapGoal = chapText.toIntOrNull()?.coerceIn(100, 50_000) ?: initialChapterGoal.coerceAtLeast(100)
    val projPct = (totalProjectWords.toFloat() / projGoal.toFloat()).coerceIn(0f, 1f)
    val chapPct = (currentChapterWords.toFloat() / chapGoal.toFloat()).coerceIn(0f, 1f)
    val milestones = listOf(
        1_000 to "1k",
        5_000 to "5k",
        10_000 to "10k",
        25_000 to "25k",
        50_000 to "50k",
        100_000 to "100k"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = canvas.bg,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
                .widthIn(max = 420.dp)
                .border(1.dp, canvas.divider, RoundedCornerShape(20.dp))
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Word Goals & Milestones",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = canvas.text
                        )
                        Text(
                            mangaTitle,
                            fontFamily = QuicksandFamily,
                            fontSize = 12.sp,
                            color = canvas.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = canvas.muted)
                    }
                }

                Spacer(Modifier.height(12.dp))
                // Project progress
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(canvas.surface)
                        .padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Project Total",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = canvas.text,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "$totalProjectWords / $projGoal words (${(projPct * 100).toInt()}%)",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (totalProjectWords >= projGoal) Color(0xFF34C759) else canvas.accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(canvas.divider)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(projPct)
                                .height(8.dp)
                                .background(if (totalProjectWords >= projGoal) Color(0xFF34C759) else canvas.accent)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "This Chapter",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = canvas.text,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "$currentChapterWords / $chapGoal words (${(chapPct * 100).toInt()}%)",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (currentChapterWords >= chapGoal) Color(0xFF34C759) else canvas.accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(canvas.divider)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(chapPct)
                                .height(8.dp)
                                .background(if (currentChapterWords >= chapGoal) Color(0xFF34C759) else canvas.accent)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "Milestones",
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = canvas.text
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    milestones.forEach { (target, label) ->
                        val reached = totalProjectWords >= target
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (reached) Color(0xFF34C759).copy(alpha = 0.16f) else canvas.surface)
                                .border(
                                    1.dp,
                                    if (reached) Color(0xFF34C759) else canvas.divider,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { projText = target.toString() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (reached) {
                                Icon(Icons.Default.Check, null, tint = Color(0xFF34C759), modifier = Modifier.size(13.dp))
                            }
                            Text(
                                "$label words",
                                fontFamily = QuicksandFamily,
                                fontWeight = if (reached) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                color = if (reached) Color(0xFF34C759) else canvas.muted
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "Customize Goals",
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = canvas.text
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Project goal", fontFamily = QuicksandFamily, fontSize = 11.sp, color = canvas.muted)
                        Spacer(Modifier.height(4.dp))
                        BasicTextField(
                            value = projText,
                            onValueChange = { v -> projText = v.filter { it.isDigit() }.take(6) },
                            singleLine = true,
                            cursorBrush = SolidColor(canvas.accent),
                            textStyle = TextStyle(
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = canvas.text
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(canvas.surface)
                                .border(1.dp, canvas.divider, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Chapter goal", fontFamily = QuicksandFamily, fontSize = 11.sp, color = canvas.muted)
                        Spacer(Modifier.height(4.dp))
                        BasicTextField(
                            value = chapText,
                            onValueChange = { v -> chapText = v.filter { it.isDigit() }.take(5) },
                            singleLine = true,
                            cursorBrush = SolidColor(canvas.accent),
                            textStyle = TextStyle(
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = canvas.text
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(canvas.surface)
                                .border(1.dp, canvas.divider, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CleanPillButton(
                        label = "Cancel",
                        bg = canvas.surface,
                        fg = canvas.text,
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss
                    )
                    CleanPillButton(
                        label = "Save Goals",
                        icon = Icons.Default.Check,
                        bg = canvas.accent,
                        fg = Color.White,
                        modifier = Modifier.weight(1f)
                    ) { onSave(projGoal, chapGoal) }
                }
            }
        }
    }
}
