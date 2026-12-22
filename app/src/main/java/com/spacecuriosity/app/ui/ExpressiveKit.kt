package com.spacecuriosity.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Soft scalloped circle in the spirit of Material 3 Expressive's cookie and sunny shapes. */
internal class ScallopShape(private val lobes: Int, private val depth: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = minOf(cx, cy)
        val steps = lobes * 12
        for (i in 0..steps) {
            val t = 2.0 * PI * i / steps
            val wave = ((1.0 + cos(lobes * t)) / 2.0).toFloat()
            val r = radius * (1f - depth) + radius * depth * wave
            val angle = t - PI / 2.0
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

internal val CookieShape: Shape = ScallopShape(lobes = 9, depth = 0.12f)
internal val SunnyShape: Shape = ScallopShape(lobes = 8, depth = 0.10f)

/** Corner shape for an item in a grouped (segmented) list: round outer corners, tight inner ones. */
internal fun groupShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomEnd = inner, bottomStart = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomEnd = outer, bottomStart = outer)
        else -> RoundedCornerShape(inner)
    }
}

/** Linear wavy progress: a sine wave for the elapsed part, a flat track for the rest and a stop dot. */
@Composable
internal fun WavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = SpacePalette.Accent,
    trackColor: Color = SpacePalette.AccentContainer
) {
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val stroke = 4.dp.toPx()
        val amplitude = 3.dp.toPx()
        val wavelength = 18.dp.toPx()
        val gap = 6.dp.toPx()
        val dotRadius = 2.dp.toPx()
        val midY = size.height / 2f
        val usable = size.width - dotRadius * 2f - gap
        val end = usable * progress.coerceIn(0f, 1f)
        if (end > 1f) {
            val path = Path()
            path.moveTo(0f, midY)
            var x = 0f
            while (x <= end) {
                path.lineTo(x, midY + amplitude * sin(2.0 * PI * x / wavelength).toFloat())
                x += 1.5f
            }
            drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
        val trackStart = if (end > 1f) end + gap else stroke / 2f
        if (usable > trackStart) {
            drawLine(
                color = trackColor,
                start = Offset(trackStart, midY),
                end = Offset(usable, midY),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = color, radius = dotRadius, center = Offset(size.width - dotRadius, midY))
    }
}

@Composable
internal fun ScreenTitle(
    title: String,
    subtitle: String?,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = SpacePalette.Text,
                fontFamily = DisplayFont,
                fontSize = 36.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp
            )
            trailing?.invoke()
        }
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = SpacePalette.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
internal fun SectionTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (action != null && onAction != null) {
            Text(
                action,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                color = SpacePalette.Accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

internal enum class ChipTone { Go, Pending, Failure, Neutral }

@Composable
internal fun StatusChip(text: String, tone: ChipTone, modifier: Modifier = Modifier, showIcon: Boolean = true) {
    // Go is the one solid white chip, so a ready launch stands out from pending ones at a glance.
    val background = when (tone) {
        ChipTone.Go -> SpacePalette.Accent
        ChipTone.Failure -> SpacePalette.ErrorContainer
        else -> SpacePalette.TertiaryContainer
    }
    val content = when (tone) {
        ChipTone.Go -> SpacePalette.OnAccent
        ChipTone.Failure -> SpacePalette.OnErrorContainer
        else -> SpacePalette.OnTertiaryContainer
    }
    val icon = when (tone) {
        ChipTone.Go -> Icons.Outlined.Check
        ChipTone.Pending -> Icons.Outlined.Schedule
        ChipTone.Failure -> Icons.Outlined.Close
        ChipTone.Neutral -> null
    }
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(background)
            .padding(start = if (showIcon && icon != null) 6.dp else 9.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (showIcon && icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(text, color = content, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(13.dp)).background(Color.Black.copy(alpha = .6f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(SpacePalette.Accent))
        Text("LIVE", color = Color.White, fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)
    }
}

/** Connected button group: the selected segment is a full pill, the others keep tight inner corners. */
@Composable
internal fun ConnectedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val pill = 22.dp
            val inner = 6.dp
            val shape = when {
                selected -> RoundedCornerShape(pill)
                index == 0 -> RoundedCornerShape(topStart = pill, bottomStart = pill, topEnd = inner, bottomEnd = inner)
                index == options.lastIndex -> RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = pill, bottomEnd = pill)
                else -> RoundedCornerShape(inner)
            }
            Row(
                Modifier.weight(1f).height(44.dp).clip(shape)
                    .background(if (selected) SpacePalette.Accent else SpacePalette.High)
                    .clickable { onSelect(index) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = SpacePalette.OnAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    label,
                    color = if (selected) SpacePalette.OnAccent else SpacePalette.Secondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun TonalPillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(SpacePalette.SecondaryContainer)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = SpacePalette.OnSecondaryContainer, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun OutlinedSoftButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.height(48.dp).clip(shape).border(1.dp, SpacePalette.Outline, shape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = SpacePalette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 44 dp tonal icon button for top bars; [square] gives the softer rounded-square shape. */
@Composable
internal fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier.size(44.dp).clip(if (square) RoundedCornerShape(14.dp) else CircleShape)
            .background(SpacePalette.RoundButton)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = SpacePalette.Text, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun ChevronIcon() {
    Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = SpacePalette.Secondary,
        modifier = Modifier.size(24.dp)
    )
}

/** Full-bleed photo card with a bottom scrim and the title written over the image. */
@Composable
internal fun PhotoFeatureCard(
    title: String,
    detail: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    live: Boolean = false,
    showArrow: Boolean = false,
    titleSize: TextUnit = 18.sp,
    onClick: () -> Unit
) {
    Box(
        modifier.clip(RoundedCornerShape(28.dp)).background(SpacePalette.Surface).clickable(onClick = onClick)
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.35f to Color.Transparent,
                    1f to Color.Black.copy(alpha = .9f)
                )
            )
        )
        if (live) LiveBadge(Modifier.align(Alignment.TopStart).padding(14.dp))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontFamily = DisplayFont, fontSize = titleSize, lineHeight = titleSize * 1.25f, fontWeight = FontWeight.Bold)
                Text(detail, color = SpacePalette.OnPhoto, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (showArrow) {
                Box(
                    Modifier.padding(start = 12.dp).size(52.dp).clip(RoundedCornerShape(18.dp)).background(SpacePalette.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SpacePalette.OnAccent)
                }
            }
        }
    }
}

internal val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

/** "2026-12-07" → "Dec 7, 2026"; anything else is shown as given. */
internal fun prettyArticleDate(published: String): String =
    runCatching {
        LocalDate.parse(published).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }.getOrDefault(published)

internal fun isPublishedToday(published: String): Boolean =
    runCatching { LocalDate.parse(published) == LocalDate.now() }.getOrDefault(false)

/** Pill-shaped Material 3 search field used by Explore and the launch archive. */
@Composable
internal fun PillSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = SpacePalette.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = SpacePalette.Secondary) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = SpacePalette.Secondary)
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedTextColor = SpacePalette.Text,
            unfocusedTextColor = SpacePalette.Text,
            focusedContainerColor = SpacePalette.Raised,
            unfocusedContainerColor = SpacePalette.Raised,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = SpacePalette.Accent
        )
    )
}

/** Single-select filter chips; the selected chip is tonal with a check mark. */
@Composable
internal fun FilterChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.height(36.dp).clip(shape)
                    .then(
                        if (selected) Modifier.background(SpacePalette.Accent)
                        else Modifier.border(1.dp, SpacePalette.Outline, shape)
                    )
                    .clickable { onSelect(index) }
                    .padding(start = if (selected) 10.dp else 14.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = SpacePalette.OnAccent, modifier = Modifier.size(16.dp))
                }
                Text(
                    label,
                    color = if (selected) SpacePalette.OnAccent else SpacePalette.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/** Top bar of a native page opened over the tabs. */
@Composable
internal fun NativeTopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = onBack)
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = SpacePalette.Text,
            fontFamily = DisplayFont,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing()
    }
}

@Composable
internal fun MessageCard(title: String, detail: String) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(SpacePalette.Surface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = SpacePalette.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(detail, color = SpacePalette.Secondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
