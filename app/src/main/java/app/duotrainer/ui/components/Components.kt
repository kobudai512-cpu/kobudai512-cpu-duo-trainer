package app.duotrainer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.duotrainer.core.Category
import app.duotrainer.core.StudyMode
import app.duotrainer.ui.theme.StatusPalette

val StudyMode.icon: ImageVector
    get() = when (this) {
        StudyMode.FREE -> Icons.Rounded.Edit
        StudyMode.SELF -> Icons.Rounded.Psychology
        StudyMode.CLOZE -> Icons.Rounded.Spellcheck
        StudyMode.PUZZLE -> Icons.Rounded.Extension
        StudyMode.DICTATION -> Icons.Rounded.Hearing
        StudyMode.SHADOWING -> Icons.Rounded.RecordVoiceOver
        StudyMode.WORD -> Icons.Rounded.Quiz
    }

@Composable
fun Category.color(): Color {
    val c = StatusPalette.current
    return when (this) {
        Category.NEW -> c.fresh
        Category.WEAK -> c.weak
        Category.HARD -> c.hard
        Category.GOOD -> c.good
    }
}

/** 白いカード（abceed 風の、影の薄い角丸カード）。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable () -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = color)
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation) { content() }
    } else {
        Card(modifier = modifier, shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation) { content() }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** 円形の進捗リング。中央に任意の内容。 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    stroke: Dp = 10.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit = {},
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val arc = Size(this.size.width - s, this.size.height - s)
            val tl = Offset(s / 2, s / 2)
            drawArc(track, -90f, 360f, false, tl, arc, style = Stroke(s, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/** 覚えた・得意・苦手・未学習の積み上げ横棒。 */
@Composable
fun CategoryBar(counts: Map<Category, Int>, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val total = counts.values.sum().coerceAtLeast(1)
    val order = listOf(Category.GOOD, Category.HARD, Category.WEAK, Category.NEW)
    val colors = order.map { it.color() }
    Canvas(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50))) {
        var x = 0f
        order.forEachIndexed { i, c ->
            val w = size.width * (counts[c] ?: 0) / total
            if (w > 0f) drawRect(colors[i], Offset(x, 0f), Size(w, size.height))
            x += w
        }
    }
}

@Composable
fun CategoryLegend(counts: Map<Category, Int>, modifier: Modifier = Modifier) {
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(Category.GOOD, Category.HARD, Category.WEAK, Category.NEW).forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c.color()))
                Spacer(Modifier.width(6.dp))
                Text("${c.label} ${counts[c] ?: 0}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/** 数字を大きく見せるタイル。 */
@Composable
fun StatTile(label: String, value: String, unit: String = "", modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = MaterialTheme.colorScheme.primary) {
    AppCard(modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.headlineSmall)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(2.dp))
                    Text(unit, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 縦棒グラフ（日別の学習時間など）。 */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    highlightLast: Boolean = true,
    valueLabel: (Float) -> String = { it.toInt().toString() },
) {
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val dim = color.copy(alpha = 0.45f)
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (v > 0f) Text(valueLabel(v), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Canvas(Modifier.padding(horizontal = 3.dp).fillMaxWidth().height(110.dp)) {
                        val h = size.height * (v / max)
                        drawRoundRect(track, Offset.Zero, size, CornerRadius(8f, 8f))
                        if (h > 0f) drawRoundRect(
                            if (highlightLast && i == values.lastIndex) color else dim,
                            Offset(0f, size.height - h), Size(size.width, h), CornerRadius(8f, 8f),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/**
 * 折れ線グラフ（習得率の推移など、0〜100 の値）。null の日は線を引かない。
 * 指でなぞると、その日の値を表示する（何も触っていないときは最新の値）。
 */
@Composable
fun LineChart(
    values: List<Float?>,
    dates: List<String>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    format: (Float) -> String = { "${"%.0f".format(it)}%" },
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val small = MaterialTheme.typography.labelSmall.copy(color = ink)
    val tip = MaterialTheme.typography.labelMedium.copy(color = strong, fontWeight = FontWeight.Bold)
    var selected by androidx.compose.runtime.remember(values.size) { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    val lastIndex = values.indexOfLast { it != null }
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .pointerInput(values.size) {
                    fun pick(x: Float) {
                        val left = 36.dp.toPx(); val w = size.width - left - 8.dp.toPx()
                        val n = values.size
                        if (n == 0) return
                        val i = if (n == 1) 0 else (((x - left) / w) * (n - 1)).roundToInt().coerceIn(0, n - 1)
                        selected = i
                    }
                    detectTapGestures { pick(it.x) }
                }
                .pointerInput(values.size) {
                    detectHorizontalDragGestures(onDragEnd = {}) { change, _ ->
                        val left = 36.dp.toPx(); val w = size.width - left - 8.dp.toPx()
                        val n = values.size
                        if (n > 0) selected = if (n == 1) 0 else (((change.position.x - left) / w) * (n - 1)).roundToInt().coerceIn(0, n - 1)
                    }
                },
        ) {
            val left = 36.dp.toPx(); val right = 8.dp.toPx(); val top = 26.dp.toPx(); val bottom = 6.dp.toPx()
            val w = size.width - left - right; val h = size.height - top - bottom
            fun x(i: Int) = left + if (values.size <= 1) w / 2 else w * i / (values.size - 1)
            // 縦軸は値の範囲に合わせる（例: 30〜34% → 25〜40%）
            val (lo, hi, step) = app.duotrainer.core.Stats.chartRange(values)
            fun y(v: Float) = top + h * (1f - ((v.coerceIn(lo, hi) - lo) / (hi - lo).coerceAtLeast(1f)))
            // 目盛りは薄く
            generateSequence(lo) { it + step }.takeWhile { it <= hi + 0.01f }.forEach { g ->
                drawLine(grid, Offset(left, y(g)), Offset(left + w, y(g)), strokeWidth = 1.dp.toPx())
                val t = measurer.measure("${g.toInt()}%", small)
                drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y(g) - t.size.height / 2f))
            }
            // 線（2px）。null の所で切る
            val path = androidx.compose.ui.graphics.Path()
            var pen = false
            values.forEachIndexed { i, v ->
                if (v == null) { pen = false; return@forEachIndexed }
                if (!pen) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v))
                pen = true
            }
            drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            // 選んだ日（なければ最新）に縦線・点・値
            val sel = selected?.takeIf { values.getOrNull(it) != null } ?: lastIndex.takeIf { it >= 0 }
            if (sel != null) {
                val v = values[sel]!!
                if (selected != null) drawLine(grid, Offset(x(sel), top), Offset(x(sel), top + h), strokeWidth = 1.dp.toPx())
                drawCircle(surface, radius = 6.dp.toPx(), center = Offset(x(sel), y(v)))
                drawCircle(color, radius = 4.dp.toPx(), center = Offset(x(sel), y(v)))
                val label = measurer.measure("${dates.getOrElse(sel) { "" }}  ${format(v)}", tip)
                val lx = (x(sel) - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
                drawText(label, topLeft = Offset(lx, 0f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 36.dp, end = 8.dp, top = 2.dp)) {
            Text(dates.firstOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = ink, modifier = Modifier.weight(1f))
            Text(dates.lastOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = ink)
        }
    }
}

/** 番号入りの丸いバッジ（セクション番号など）。 */
@Composable
fun NumberBadge(number: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primaryContainer, onColor: Color = MaterialTheme.colorScheme.onPrimaryContainer) {
    Box(modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
        Text(number.toString(), style = MaterialTheme.typography.titleMedium, color = onColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ModeTile(mode: StudyMode, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AppCard(modifier, onClick = onClick) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(mode.icon, null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(10.dp))
            Text(mode.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(mode.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

fun Modifier.clickableIf(enabled: Boolean, onClick: () -> Unit) = if (enabled) clickable(onClick = onClick) else this
