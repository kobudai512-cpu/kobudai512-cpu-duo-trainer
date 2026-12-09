@file:OptIn(ExperimentalMaterial3Api::class)

package app.duotrainer.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.duotrainer.AppViewModel
import app.duotrainer.UiState
import app.duotrainer.core.ListenPattern
import app.duotrainer.listen.ListenController
import app.duotrainer.listen.ListenState
import app.duotrainer.ui.theme.StatusPalette

/** プレイリスト（流し方）ごとのジャケットの色。 */
private fun ListenPattern.colors(): List<Color> = when (this) {
    ListenPattern.EN_JA_EN -> listOf(Color(0xFF3355E8), Color(0xFF7B5CF7))
    ListenPattern.EN_JA -> listOf(Color(0xFF00A3A3), Color(0xFF2E7DDB))
    ListenPattern.JA_EN -> listOf(Color(0xFFFF7A45), Color(0xFFE5484D))
    ListenPattern.EN -> listOf(Color(0xFF8E5CF7), Color(0xFFD04FA5))
}

private fun phaseLabel(phase: String) = when (phase) {
    "英語" -> "英語を再生中"
    "日本語" -> "日本語を再生中"
    "間" -> "間"
    else -> ""
}

/** 聞き流し：音楽アプリのような再生画面。流し方（英日英・英日・日英…）をプレイリストとして切り替える。 */
@Composable
fun ListenScreen(state: UiState, vm: AppViewModel, back: () -> Unit) {
    val st by ListenController.state.collectAsState()
    // Android 13 以降は通知の許可がないと、画面を消したときの操作パネルが出ない
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS) }
    ListenContent(st, starred = { it in state.user.bookmarks }, onStar = vm::toggleBookmark, back = back)
}

@Composable
fun ListenContent(st: ListenState, starred: (Int) -> Boolean, onStar: (Int) -> Unit, back: () -> Unit) {
    var hideEn by remember { mutableStateOf(false) }
    var hideJa by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val bg = MaterialTheme.colorScheme.background
    val top = st.pattern.colors().first()

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(0f to top.copy(alpha = 0.55f), 0.45f to bg, 1f to bg)),
    ) {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 上部：閉じる・再生中のプレイリスト名
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = back) { Icon(Icons.Rounded.KeyboardArrowDown, "閉じる", Modifier.size(30.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("再生中のプレイリスト", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (st.active) "${st.pattern.label} · ${st.title}" else st.pattern.label,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    if (st.active) IconButton(onClick = { ListenController.stop(); back() }) { Icon(Icons.Rounded.Stop, "停止") }
                    else Spacer(Modifier.width(48.dp))
                }
            }

            if (!st.active) {
                item {
                    Text(
                        "聞き流しは止まっています。ホーム・教材・ブックマークの「聞き流し」から始めてください。下のプレイリストで流し方を先に選んでおけます。",
                        Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyLarge,
                    )
                }
                item { PlaylistRow(st) }
                return@LazyColumn
            }

            val item = st.current
            // ジャケット
            item {
                Spacer(Modifier.height(12.dp))
                Cover(st.pattern, subtitle = item?.let { "Section ${it.section}" }.orEmpty(),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp).aspectRatio(1f))
                Spacer(Modifier.height(24.dp))
            }

            // 曲名の代わりに英文、アーティスト名の代わりに日本語
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(if (hideEn) "（英文は非表示・タップで表示）" else item?.en.orEmpty(),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { hideEn = !hideEn })
                        Spacer(Modifier.height(4.dp))
                        Text(if (hideJa) "（日本語は非表示・タップで表示）" else item?.ja.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { hideJa = !hideJa })
                    }
                    if (item != null) {
                        val on = starred(item.sentenceId)
                        IconButton(onClick = { onStar(item.sentenceId) }) {
                            Icon(if (on) Icons.Rounded.Star else Icons.Rounded.StarBorder, "ブックマーク",
                                tint = if (on) StatusPalette.current.streak else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // シークバー（何文目か）
            item {
                var dragging by remember { mutableStateOf(false) }
                var pos by remember { mutableFloatStateOf(0f) }
                val max = (st.items.size - 1).coerceAtLeast(1).toFloat()
                Slider(
                    value = if (dragging) pos else st.index.toFloat(),
                    onValueChange = { dragging = true; pos = it },
                    onValueChangeFinished = { ListenController.jumpTo(pos.toInt()); dragging = false },
                    valueRange = 0f..max,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.onSurface,
                        activeTrackColor = MaterialTheme.colorScheme.onSurface,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                    ),
                )
                Row(Modifier.fillMaxWidth()) {
                    val shown = if (dragging) pos.toInt() else st.index
                    Text("No.${st.items.getOrNull(shown)?.sentenceId ?: ""}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(phaseLabel(st.phase), style = MaterialTheme.typography.labelSmall, color = top)
                    Text("${shown + 1} / ${st.items.size}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }

            // 操作ボタン：シャッフル・前・再生・次・くり返し
            item {
                val dim = MaterialTheme.colorScheme.onSurfaceVariant
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { ListenController.toggleShuffle() }) {
                        Icon(Icons.Rounded.Shuffle, if (st.shuffle) "シャッフル オン" else "シャッフル オフ", tint = if (st.shuffle) top else dim)
                    }
                    IconButton(onClick = { ListenController.prev() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "前へ", Modifier.size(40.dp))
                    }
                    Box(
                        Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface)
                            .clickable { ListenController.toggle() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (st.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (st.playing) "一時停止" else "再生", Modifier.size(40.dp), tint = MaterialTheme.colorScheme.surface)
                    }
                    IconButton(onClick = { ListenController.next() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.SkipNext, "次へ", Modifier.size(40.dp))
                    }
                    IconButton(onClick = { ListenController.setLoop(!st.loop) }) {
                        Icon(Icons.Rounded.Repeat, if (st.loop) "最初から繰り返す オン" else "最初から繰り返す オフ", tint = if (st.loop) top else dim)
                    }
                }
            }

            // プレイリスト（流し方）
            item { PlaylistRow(st) }

            // 細かい設定
            item {
                Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
                    Text("設定", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("1 文を", style = MaterialTheme.typography.labelLarge)
                        listOf(1, 2, 3).forEach { n ->
                            FilterChip(selected = st.repeat == n, onClick = { ListenController.setRepeat(n) }, label = { Text("${n}回") })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("間 ${"%.1f".format(st.gapSec)}秒", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(76.dp))
                        Slider(value = st.gapSec, onValueChange = { ListenController.setGap((it * 2).toInt() / 2f) }, valueRange = 0.5f..5f)
                    }
                    Text("英文・日本語はタップで隠せます。画面を消しても再生は続き、通知から操作できます。",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 次に再生
            item {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("次に再生", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (st.shuffle) Text("シャッフル中", style = MaterialTheme.typography.labelMedium, color = top)
                }
            }
            val multi = st.items.any { it.section != st.items[0].section }
            itemsIndexed(st.items) { i, it ->
                val now = i == st.index
                if (multi && !st.shuffle && (i == 0 || st.items[i - 1].section != it.section)) {
                    Text("Section ${it.section}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp))
                }
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                        .clickable { ListenController.jumpTo(i) }.padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
                        if (now) Icon(Icons.Rounded.GraphicEq, "再生中", tint = top)
                        else Text("${it.sentenceId}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(it.en, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (now) top else MaterialTheme.colorScheme.onSurface, fontWeight = if (now) FontWeight.Bold else null)
                        Text(it.ja, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** 流し方を選ぶプレイリストの横並び。タップするとすぐ切り替わる。 */
@Composable
private fun PlaylistRow(st: ListenState) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text("プレイリスト", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(ListenPattern.entries) { p ->
                val selected = p == st.pattern
                Column(
                    Modifier.width(132.dp).clip(MaterialTheme.shapes.medium).clickable { ListenController.setPattern(p) }
                        .padding(bottom = 4.dp),
                ) {
                    Cover(p, small = true, modifier = Modifier.size(132.dp).then(
                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(12.dp)) else Modifier
                    ))
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selected) {
                            Icon(Icons.Rounded.GraphicEq, null, Modifier.size(16.dp), tint = p.colors().first())
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(p.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            color = if (selected) p.colors().first() else MaterialTheme.colorScheme.onSurface)
                    }
                    Text(p.description, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!st.active) Spacer(Modifier.height(8.dp))
    }
}

/** ジャケット風の四角。流し方の文字（英日英など）を大きく出す。 */
@Composable
private fun Cover(p: ListenPattern, modifier: Modifier = Modifier, subtitle: String = "", small: Boolean = false) {
    val c = p.colors()
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(c)),
    ) {
        Text("DUO 3.0", Modifier.align(Alignment.TopStart).padding(if (small) 10.dp else 18.dp),
            color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold,
            fontSize = if (small) 11.sp else 15.sp)
        Text(p.short, Modifier.align(Alignment.Center), color = Color.White, fontWeight = FontWeight.Black,
            fontSize = if (small) 40.sp else 96.sp, letterSpacing = if (small) 0.sp else 2.sp)
        Text(
            if (subtitle.isNotEmpty()) "${p.label}  ·  $subtitle" else p.label,
            Modifier.align(Alignment.BottomStart).padding(if (small) 10.dp else 18.dp),
            color = Color.White.copy(alpha = 0.9f), fontSize = if (small) 11.sp else 15.sp,
        )
    }
}
