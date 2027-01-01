package com.kurizu.kizuna.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Cyan
import com.kurizu.kizuna.ui.theme.GaeguFamily
import com.kurizu.kizuna.ui.theme.Grape
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.Lime
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Night
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.Pink
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.Plum
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import com.kurizu.kizuna.ui.theme.Violet
import com.kurizu.kizuna.ui.theme.Yellow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- background

private val heartPattern = listOf(
    "0110110",
    "1111111",
    "1111111",
    "0111110",
    "0011100",
    "0001000"
)

fun DrawScope.drawPixelHeart(center: Offset, width: Float, color: Color) {
    val cell = width / 7f
    val ox = center.x - 3.5f * cell
    val oy = center.y - 3f * cell
    for (row in heartPattern.indices) {
        for (col in heartPattern[row].indices) {
            if (heartPattern[row][col] == '1') {
                drawRect(
                    color = color,
                    topLeft = Offset(ox + col * cell, oy + row * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }
}

@Composable
fun KizunaBackground(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val twinkle = if (animate) {
        val transition = rememberInfiniteTransition(label = "kizuna-bg")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
            label = "twinkle"
        )
        value
    } else {
        0.55f
    }
    val palette = LocalKizunaPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(palette.bgStops))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 30.dp.toPx()
            val grid = Orchid.copy(alpha = 0.06f)
            var x = 0f
            while (x <= size.width) {
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Pink.copy(alpha = 0.17f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.10f),
                    radius = size.width * 0.60f
                ),
                radius = size.width * 0.60f,
                center = Offset(size.width * 0.86f, size.height * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Cyan.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.06f, size.height * 0.68f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.06f, size.height * 0.68f)
            )
            listOf(
                Triple(0.10f, 0.13f, 18f),
                Triple(0.90f, 0.28f, 12f),
                Triple(0.16f, 0.54f, 10f),
                Triple(0.82f, 0.80f, 15f),
                Triple(0.48f, 0.91f, 8f)
            ).forEachIndexed { index, (fx, fy, sizeDp) ->
                drawPixelHeart(
                    center = Offset(size.width * fx, size.height * fy),
                    width = sizeDp.dp.toPx(),
                    color = if (index % 2 == 0) Pink.copy(alpha = twinkle * 0.45f)
                    else Lilac.copy(alpha = twinkle * 0.30f)
                )
            }
            val stars = listOf(
                Offset(0.24f, 0.24f), Offset(0.72f, 0.12f), Offset(0.58f, 0.44f),
                Offset(0.12f, 0.86f), Offset(0.91f, 0.62f), Offset(0.38f, 0.73f)
            )
            stars.forEachIndexed { index, point ->
                val arm = (if (index % 3 == 0) 3.5f else 2.5f).dp.toPx()
                val center = Offset(size.width * point.x, size.height * point.y)
                val color = when (index % 3) {
                    0 -> Yellow.copy(alpha = twinkle * 0.7f)
                    1 -> Cyan.copy(alpha = twinkle * 0.6f)
                    else -> Pink.copy(alpha = twinkle * 0.6f)
                }
                drawRect(color, topLeft = Offset(center.x - arm, center.y - 1f), size = Size(arm * 2, 2f))
                drawRect(color, topLeft = Offset(center.x - 1f, center.y - arm), size = Size(2f, arm * 2))
            }
        }
        content()
    }
}

// --------------------------------------------------------------- window chrome

@Composable
fun WinDots(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        listOf(PinkHot, Yellow, Lime).forEach { color ->
            Box(
                Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.5.dp, Ink, CircleShape)
            )
        }
    }
}

@Composable
fun WindowCard(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    titleIcon: ImageVector? = null,
    bodyPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalKizunaPalette.current
    Box(modifier.padding(bottom = 6.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.shadow)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardBg)
                .border(3.dp, palette.border, RoundedCornerShape(18.dp))
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(palette.titleBarStart, palette.titleBarEnd)))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WinDots()
                Spacer(Modifier.width(8.dp))
                if (titleIcon != null) {
                    Icon(titleIcon, null, tint = palette.cardText, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = title,
                    fontFamily = SilkscreenFamily,
                    fontSize = 9.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badge != null) {
                    Text(
                        text = badge.uppercase(Locale.US),
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Ink,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Pink)
                            .border(1.5.dp, palette.border, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(palette.border)
            )
            Column(Modifier.padding(bodyPadding), content = content)
        }
    }
}

@Composable
fun PixelButton(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalAccent.current,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val offsetY by animateDpAsState(if (pressed) 3.dp else 0.dp, label = "pixel-button")
    Box(modifier.padding(bottom = 4.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ink.copy(alpha = 0.9f))
        )
        Row(
            modifier = Modifier
                .offset(y = offsetY)
                .clip(RoundedCornerShape(12.dp))
                .background(if (enabled) accent else Lilac)
                .border(3.dp, Ink, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, null, tint = Ink, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                fontFamily = SilkscreenFamily,
                fontSize = 10.sp,
                color = Ink,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun IconButtonPixel(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    accent: Color = Lilac,
    size: Dp = 38.dp,
    onClick: () -> Unit
) {
    Box(modifier.padding(bottom = 3.dp)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Ink.copy(alpha = 0.9f))
        )
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(accent)
                .border(2.5.dp, Ink, RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription, tint = Ink, modifier = Modifier.size(size * 0.48f))
        }
    }
}

@Composable
fun KizunaChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    accent: Color = LocalAccent.current,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Text(
        text = text,
        fontFamily = SilkscreenFamily,
        fontSize = 8.sp,
        color = if (selected) Ink else palette.chipText,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else palette.chipBg)
            .border(2.dp, palette.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    )
}

@Composable
fun Sticker(
    text: String,
    modifier: Modifier = Modifier,
    rotate: Float = -3f,
    accent: Color = Pink
) {
    Text(
        text = text,
        fontFamily = GaeguFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = Ink,
        maxLines = 1,
        modifier = modifier
            .rotate(rotate)
            .clip(RoundedCornerShape(6.dp))
            .background(accent)
            .border(2.dp, Ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
fun SectionTitle(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(
                eyebrow.uppercase(Locale.US),
                fontFamily = SilkscreenFamily,
                fontSize = 8.sp,
                color = Pink,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(title, fontFamily = ChangoFamily, fontSize = 26.sp, color = Paper, lineHeight = 28.sp)
        }
        trailing?.invoke()
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButtonPixel(Icons.Default.ArrowBack, "Back", accent = Mist, onClick = onBack)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = ChangoFamily,
                fontSize = 28.sp,
                color = Paper,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = Lilac,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions?.invoke(this)
    }
}

@Composable
fun KizunaTopBar(
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onFilter: (() -> Unit)? = null,
    filterActive: Boolean = false,
    onAdd: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("kizuna", fontFamily = ChangoFamily, fontSize = 36.sp, color = Paper)
                Text(".", fontFamily = ChangoFamily, fontSize = 36.sp, color = PinkHot)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.Favorite, null, tint = Pink, modifier = Modifier.size(15.dp))
            }
            Text(
                "manga, but make it yours",
                fontFamily = SilkscreenFamily,
                fontSize = 8.sp,
                color = Lilac,
                letterSpacing = 0.8.sp
            )
        }
        if (onSearch != null) {
            IconButtonPixel(Icons.Default.Search, "Search", accent = Mist, onClick = onSearch)
        }
        if (onFilter != null) {
            Spacer(Modifier.width(8.dp))
            IconButtonPixel(
                icon = Icons.Default.FilterList,
                contentDescription = "Filter & sort",
                accent = if (filterActive) LocalAccent.current else Mist,
                onClick = onFilter
            )
        }
        if (onAdd != null) {
            Spacer(Modifier.width(8.dp))
            IconButtonPixel(Icons.Default.Add, "Add manga", accent = LocalAccent.current, onClick = onAdd)
        }
    }
}

// -------------------------------------------------------------------- covers

fun imageModel(context: android.content.Context, src: String, attempt: Int = 0): Any = when {
    src.startsWith("asset:") -> "file:///android_asset/" + src.removePrefix("asset:")
    src.startsWith("http") -> ImageRequest.Builder(context)
        .data(src)
        .crossfade(true)
        .apply {
            if (attempt > 0) {
                memoryCacheKey("$src#retry$attempt")
                diskCacheKey("$src#retry$attempt")
            }
        }
        .build()
    src.isBlank() -> ""
    else -> File(src)
}

@Composable
fun CoverArt(
    src: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var attempt by remember(src) { mutableIntStateOf(0) }
    var failed by remember(src) { mutableStateOf(false) }

    if (src.isBlank() || failed) {
        Box(
            modifier.background(Brush.linearGradient(listOf(Violet, Ink))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.MenuBook,
                null,
                tint = Lilac.copy(alpha = 0.7f),
                modifier = Modifier.size(34.dp)
            )
        }
    } else {
        val coilScale = if (contentScale == ContentScale.Crop) {
            coil.size.Scale.FILL
        } else {
            coil.size.Scale.FIT
        }
        val coverModel = remember(src, attempt, coilScale) {
            when {
                src.startsWith("asset:") -> ImageRequest.Builder(context)
                    .data("file:///android_asset/" + src.removePrefix("asset:"))
                    .size(640, 960)
                    .scale(coilScale)
                    .precision(coil.size.Precision.INEXACT)
                    .build()
                src.startsWith("http") -> ImageRequest.Builder(context)
                    .data(src)
                    .size(640, 960)
                    .scale(coilScale)
                    .precision(coil.size.Precision.INEXACT)
                    .crossfade(160)
                    .apply {
                        if (attempt > 0) {
                            memoryCacheKey("$src#retry$attempt")
                            diskCacheKey("$src#retry$attempt")
                        }
                    }
                    .build()
                else -> ImageRequest.Builder(context)
                    .data(File(src))
                    .size(640, 960)
                    .scale(coilScale)
                    .precision(coil.size.Precision.INEXACT)
                    .build()
            }
        }
        AsyncImage(
            model = coverModel,
            contentDescription = contentDescription,
            contentScale = contentScale,
            filterQuality = FilterQuality.Medium,
            placeholder = ColorPainter(InkSoft),
            error = ColorPainter(InkSoft),
            onError = {
                if (attempt < 1 && src.startsWith("http")) {
                    attempt++
                } else {
                    failed = true
                }
            },
            modifier = modifier
        )
    }
}

@Composable
fun MediaTypeBadge(
    isNovel: Boolean,
    isStudio: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isStudio -> PinkHot
        isNovel -> Color(0xFF7B5CFF)
        else -> Mist
    }
    val fg = if (isNovel || isStudio) Paper else Ink
    val icon = when {
        isStudio -> Icons.Default.Edit
        isNovel -> Icons.AutoMirrored.Filled.MenuBook
        else -> Icons.Default.Dashboard
    }
    Box(
        modifier
            .size(23.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.8.dp, Ink, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isNovel) "Light Novel" else "Manga",
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MangaCard(
    manga: Manga,
    modifier: Modifier = Modifier,
    showBadge: Boolean = true,
    showTitle: Boolean = true,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .padding(bottom = 5.dp)
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .offset(y = 5.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.copy(alpha = 0.9f))
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(InkSoft)
                    .border(
                        if (selected) 3.5.dp else 3.dp,
                        if (selected) PinkHot else Ink,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
                if (showTitle) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Transparent, Ink.copy(alpha = 0.9f))
                                )
                            )
                    )
                }
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(PinkHot.copy(alpha = 0.24f))
                    )
                }
                if (selectionMode) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                            .size(24.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) PinkHot else Paper.copy(alpha = 0.9f))
                            .border(2.dp, Ink, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Default.Check, "Selected", tint = Paper, modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    MediaTypeBadge(
                        isNovel = manga.isNovel,
                        isStudio = manga.source == "studio",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                    )
                }
                if (showBadge && manga.unreadCount > 0) {
                    Text(
                        "${manga.unreadCount}",
                        fontFamily = SilkscreenFamily,
                        fontSize = 9.sp,
                        color = Ink,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LocalAccent.current)
                            .border(2.dp, Ink, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                if (showTitle) {
                    Column(Modifier.align(Alignment.BottomStart).padding(9.dp)) {
                        Text(
                            manga.title,
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Paper,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 15.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${manga.chapters.size} ch · ${rememberSourceLabel(manga.source)}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = Lilac,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PixelProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = LocalAccent.current,
    height: Dp = 14.dp
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(Lilac)
            .border(2.dp, Ink, RoundedCornerShape(height / 2))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(Brush.horizontalGradient(listOf(accent, PinkHot)))
        )
    }
}

// -------------------------------------------------------------------- states

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val palette = LocalKizunaPalette.current
    WindowCard(title = "empty.dir", modifier = modifier) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.titleBarStart)
                    .border(3.dp, palette.border, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(":3", fontFamily = GaeguFamily, fontSize = 30.sp, color = palette.cardText)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontFamily = ChangoFamily, fontSize = 22.sp, color = palette.cardText, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                body,
                fontFamily = QuicksandFamily,
                fontSize = 13.sp,
                color = palette.cardTextSoft,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            if (action != null) {
                Spacer(Modifier.height(14.dp))
                action()
            }
        }
    }
}

@Composable
fun KizunaLoadingMascot(
    size: Dp = 110.dp,
    showBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(context) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/loading_mascot.gif")
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = "Loading",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

@Composable
fun LoadingOverlay(message: String, modifier: Modifier = Modifier) {
    val palette = LocalKizunaPalette.current
    Box(
        modifier
            .fillMaxSize()
            .background(Ink.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        WindowCard(
            title = "working.exe",
            modifier = Modifier.widthIn(max = 310.dp).padding(horizontal = 24.dp),
            badge = "please wait"
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KizunaLoadingMascot(size = 116.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    message,
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = palette.cardText,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

// ------------------------------------------------------------------- taskbar

data class KizunaTab(val route: String, val label: String, val icon: ImageVector)

val kizunaTabs = listOf(
    KizunaTab("library", "shelf", Icons.Default.Home),
    KizunaTab("updates", "updates", Icons.Default.Notifications),
    KizunaTab("history", "history", Icons.Default.History),
    KizunaTab("browse", "browse", Icons.Default.Explore),
    KizunaTab("more", "settings", Icons.Default.Settings)
)

@Composable
fun KizunaTaskbar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    updatesBadgeCount: Int = 0,
    updatesScanning: Boolean = false
) {
    val palette = LocalKizunaPalette.current
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(palette.taskbarStops))
            .border(3.dp, palette.border, shape)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        kizunaTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val showUpdatesBadge = tab.route == "updates" && (updatesBadgeCount > 0 || updatesScanning)
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (selected) Modifier
                            .background(LocalAccent.current)
                            .border(2.5.dp, Ink, RoundedCornerShape(12.dp))
                        else Modifier
                    )
                    .clickable { onNavigate(tab.route) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        tab.icon,
                        tab.label,
                        tint = if (selected) Ink else Lilac,
                        modifier = Modifier.size(20.dp)
                    )
                    if (showUpdatesBadge) {
                        Box(
                            Modifier
                                .offset(x = 7.dp, y = (-4).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (updatesBadgeCount > 0) PinkHot else Lime)
                                .border(1.dp, Ink, RoundedCornerShape(6.dp))
                                .padding(horizontal = 3.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (updatesBadgeCount > 0) {
                                    if (updatesBadgeCount > 99) "99+" else "$updatesBadgeCount"
                                } else "•",
                                fontFamily = SilkscreenFamily,
                                fontSize = 6.sp,
                                color = if (updatesBadgeCount > 0) Paper else Ink
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    tab.label,
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = if (selected) Ink else Lilac,
                    maxLines = 1
                )
            }
        }
    }
}

// ------------------------------------------------------------------- helpers

val LocalExtensionSourceNames = staticCompositionLocalOf<Map<Long, String>> { emptyMap() }

@Composable
fun rememberSourceLabel(source: String): String =
    sourceLabel(source, LocalExtensionSourceNames.current)

fun sourceLabel(source: String, extensionNames: Map<Long, String> = emptyMap()): String = when {
    source == "studio" -> "my novel"
    source == "epub" -> "light novel"
    source.startsWith("novel:") -> {
        com.kurizu.kizuna.data.NovelSourceRegistry.byId(source)?.name
            ?: source.removePrefix("novel:")
    }
    source == "local" -> "local file"
    source == "mangadex" -> "MangaDex"
    source.startsWith("ext:") -> {
        val sid = source.removePrefix("ext:").toLongOrNull()
        sid?.let { extensionNames[it] }?.takeIf { it.isNotBlank() } ?: "extension"
    }
    else -> source
}

fun statusLabel(status: String): String = when (status) {
    "reading" -> "reading"
    "completed" -> "completed"
    "plan" -> "plan to read"
    "hold" -> "on hold"
    "dropped" -> "dropped"
    else -> "unmarked"
}

fun relativeTime(time: Long): String {
    if (time <= 0L) return "never"
    val diff = (System.currentTimeMillis() - time).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000L}d ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(time))
    }
}

/**
 * Slim vertical fast-scroll slider overlaid on the right edge of long lists & grids.
 * Supports both tap-to-jump and smooth dragging with a floating position bubble.
 */
@Composable
fun VerticalFastScroller(
    fraction: Float,
    visible: Boolean,
    bubbleLabel: String? = null,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val palette = LocalKizunaPalette.current
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(fraction.coerceIn(0f, 1f)) }
    val latestOnChange by rememberUpdatedState(onFractionChange)
    val activeFraction = (if (dragging) dragFraction else fraction).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 12.dp, bottom = 24.dp, end = 2.dp)
            .width(30.dp)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbHeightDp = 48.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val usablePx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbOffsetY = (usablePx * activeFraction).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(usablePx, thumbHeightPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        dragging = true
                        val f0 = ((down.position.y - thumbHeightPx / 2f) / usablePx).coerceIn(0f, 1f)
                        dragFraction = f0
                        latestOnChange(f0)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            val f = ((change.position.y - thumbHeightPx / 2f) / usablePx).coerceIn(0f, 1f)
                            dragFraction = f
                            latestOnChange(f)
                            change.consume()
                        }
                        dragging = false
                    }
                }
        ) {
            // Subtle vertical track rail
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .fillMaxHeight()
                    .width(if (dragging) 5.dp else 3.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.border.copy(alpha = if (dragging) 0.42f else 0.22f))
            )

            // Draggable pixel thumb handle
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(x = 0, y = thumbOffsetY) }
                    .padding(end = 2.dp)
                    .width(if (dragging) 10.dp else 7.dp)
                    .height(thumbHeightDp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (dragging) PinkHot else LocalAccent.current.copy(alpha = 0.88f))
                    .border(1.5.dp, Ink, RoundedCornerShape(6.dp))
            )
        }

        // Floating indicator pill while dragging
        if (dragging && !bubbleLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(x = with(density) { (-34).dp.roundToPx() }, y = thumbOffsetY + with(density) { 8.dp.roundToPx() }) }
                    .widthIn(min = 56.dp, max = 140.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardBg)
                    .border(2.dp, Ink, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    bubbleLabel,
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
