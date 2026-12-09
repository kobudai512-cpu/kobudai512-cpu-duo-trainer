@file:OptIn(ExperimentalMaterial3Api::class)

package app.duotrainer.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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

/** 「曲」の一覧に出すセクション（まだ再生していないときは教材から作る）。 */
data class LibraryTrack(val section: Int, val count: Int, val firstEn: String)

/**
 * 聞く（下のタブ）：音楽アプリのような再生画面。
 * 流し方（英日英・英日・日英…）が「プレイリスト」、セクションが「曲」。
 */
@Composable
fun ListenScreen(state: UiState, vm: AppViewModel) {
    val st by ListenController.state.collectAsState()
    // Android 13 以降は通知の許可がないと、画面を消したときの操作パネルが出ない
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS) }
    val deck = state.deck
    val library = remember(deck) {
        deck?.sections?.map { sec -> deck.sentencesIn(sec).let { LibraryTrack(sec, it.size, it.firstOrNull()?.en.orEmpty()) } }.orEmpty()
    }
    ListenContent(
        st, library,
        starred = { it in state.user.bookmarks }, onStar = vm::toggleBookmark,
        onPlaySection = { vm.listenFrom(it) },
    )
}

@Composable
fun ListenContent(
    st: ListenState,
    library: List<LibraryTrack>,
    starred: (Int) -> Boolean,
    onStar: (Int) -> Unit,
    onPlaySection: (Int) -> Unit,
) {
    var hideEn by remember { mutableStateOf(false) }
    var hideJa by remember { mutableStateOf(false) }
    val bg = MaterialTheme.colorScheme.background
    val top = st.pattern.colors().first()
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val tracks = st.tracks
    val track = st.track

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(0f to top.copy(alpha = 0.55f), 0.45f to bg, 1f to bg)),
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            st.jaProblem?.let { msg -> item { JapaneseVoiceWarning(msg) } }
            // 上部：再生中のプレイリスト名
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(48.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (st.active) "再生中のプレイリスト" else "プレイリスト", style = MaterialTheme.typography.labelSmall, color = dim)
                        Text(st.pattern.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    if (st.active) IconButton(onClick = { ListenController.stop() }) { Icon(Icons.Rounded.Stop, "停止") }
                    else Spacer(Modifier.width(48.dp))
                }
            }

            // ジャケット（左右にスワイプで前後のセクションへ）
            item {
                Spacer(Modifier.height(8.dp))
                SwipeCover(
                    st.pattern, subtitle = track?.let { "Section ${it.section}" } ?: "セクションを選んでください",
                    enabled = st.active && tracks.size > 1,
                    onNext = { ListenController.next() },
                    onPrev = {
                        val k = st.trackIndex
                        ListenController.jumpTo(tracks[(k - 1 + tracks.size) % tracks.size].start)
                    },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp).aspectRatio(1f),
                )
                Spacer(Modifier.height(20.dp))
            }

            // 曲名＝セクション、その下に今の例文
            item {
                Column(Modifier.fillMaxWidth()) {
                    Text(track?.let { "Section ${it.section}" } ?: "まだ再生していません",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(if (track != null) "DUO 3.0 · ${st.pattern.label} · ${track.size} 文" else "下の「曲」からセクションを選ぶと再生が始まります",
                        style = MaterialTheme.typography.bodyMedium, color = dim)
                }
                val item = st.current
                if (item != null) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)).padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(if (hideEn) "（英文は非表示・タップで表示）" else item.en,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { hideEn = !hideEn })
                            Spacer(Modifier.height(4.dp))
                            Text(if (hideJa) "（日本語は非表示・タップで表示）" else item.ja,
                                style = MaterialTheme.typography.bodyMedium, color = dim,
                                modifier = Modifier.clickable { hideJa = !hideJa })
                        }
                        val on = starred(item.sentenceId)
                        IconButton(onClick = { onStar(item.sentenceId) }) {
                            Icon(if (on) Icons.Rounded.Star else Icons.Rounded.StarBorder, "ブックマーク",
                                tint = if (on) StatusPalette.current.streak else dim)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // シークバー：曲（セクション）の中の何文目か
            if (track != null) item {
                var dragging by remember { mutableStateOf(false) }
                var pos by remember { mutableFloatStateOf(0f) }
                val inTrack = st.index - track.start
                Slider(
                    value = if (dragging) pos else inTrack.toFloat(),
                    onValueChange = { dragging = true; pos = it },
                    onValueChangeFinished = { ListenController.jumpTo(track.start + pos.toInt()); dragging = false },
                    valueRange = 0f..(track.size - 1).coerceAtLeast(1).toFloat(),
                    enabled = track.size > 1,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.onSurface,
                        activeTrackColor = MaterialTheme.colorScheme.onSurface,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                    ),
                )
                Row(Modifier.fillMaxWidth()) {
                    val shown = if (dragging) pos.toInt() else inTrack
                    Text("No.${st.items.getOrNull(track.start + shown)?.sentenceId ?: ""}", style = MaterialTheme.typography.labelSmall,
                        color = dim, modifier = Modifier.weight(1f))
                    Text(phaseLabel(st.phase), style = MaterialTheme.typography.labelSmall, color = top)
                    Text("${shown + 1} / ${track.size} 文", style = MaterialTheme.typography.labelSmall,
                        color = dim, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }

            // 操作ボタン：シャッフル・前・再生・次・くり返し
            if (st.active) item {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { ListenController.toggleShuffle() }) {
                        Icon(Icons.Rounded.Shuffle, if (st.shuffle) "シャッフル オン" else "シャッフル オフ", tint = if (st.shuffle) top else dim)
                    }
                    IconButton(onClick = { ListenController.prev() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "前のセクション", Modifier.size(40.dp))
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
                        Icon(Icons.Rounded.SkipNext, "次のセクション", Modifier.size(40.dp))
                    }
                    IconButton(onClick = { ListenController.setLoop(!st.loop) }) {
                        Icon(Icons.Rounded.Repeat, if (st.loop) "最初から繰り返す オン" else "最初から繰り返す オフ", tint = if (st.loop) top else dim)
                    }
                }
            }

            // プレイリスト（流し方）
            item { PlaylistRow(st) }

            // 曲＝セクション
            item {
                Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("曲（セクション）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (st.shuffle) Text("シャッフル中", style = MaterialTheme.typography.labelMedium, color = top)
                }
            }
            if (st.active) {
                // 再生キュー（右スワイプで入れたセクション）
                if (st.queue.isNotEmpty()) {
                    item {
                        Text("再生キュー（次に優先して再生）", style = MaterialTheme.typography.labelLarge, color = top,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                    }
                    items(st.queue.size) { q ->
                        val sec = st.queue[q]
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                .background(top.copy(alpha = 0.10f)).padding(start = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = top, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("${q + 1}. Section $sec", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { ListenController.removeFromQueue(q) }) { Icon(Icons.Rounded.Close, "キューから外す", tint = dim) }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    item {
                        Text("曲（セクション）", style = MaterialTheme.typography.labelLarge, color = dim,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp))
                    }
                }
                items(tracks.size) { k ->
                    val t = tracks[k]
                    val queued = st.queue.count { it == t.section }
                    SwipeToQueue(color = top, onQueue = { ListenController.addToQueue(t.section) }) {
                        TrackRow(t.section, "${t.size} 文 · ${st.items[t.start].en}", now = k == st.trackIndex, color = top,
                            badge = if (queued > 0) "キュー" else null) {
                            ListenController.jumpTo(t.start)
                            if (!st.playing) ListenController.play()
                        }
                    }
                }
            } else {
                items(library.size) { k ->
                    val t = library[k]
                    TrackRow(t.section, "${t.count} 文 · ${t.firstEn}", now = false, color = top) { onPlaySection(t.section) }
                }
            }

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
                    Text("ジャケットを左右にスワイプすると、次・前のセクションへ。セクションの行を右にスワイプすると再生キューに入り、今のセクションのあとに優先して流れます。英文・日本語はタップで隠せます。画面を消しても再生は続き、通知から操作できます。",
                        style = MaterialTheme.typography.labelSmall, color = dim)
                }
            }
        }
    }
}

@Composable
private fun TrackRow(section: Int, sub: String, now: Boolean, color: Color, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(40.dp), contentAlignment = Alignment.CenterStart) {
            if (now) Icon(Icons.Rounded.GraphicEq, "再生中", tint = color)
            else Text("$section", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text("Section $section", style = MaterialTheme.typography.bodyLarge,
                color = if (now) color else MaterialTheme.colorScheme.onSurface, fontWeight = if (now) FontWeight.Bold else FontWeight.Medium)
            Text(sub, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) Text(badge, style = MaterialTheme.typography.labelSmall, color = color,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** 右にスワイプすると再生キューに入れる行（音楽アプリと同じ操作）。 */
@Composable
private fun SwipeToQueue(color: Color, onQueue: () -> Unit, content: @Composable () -> Unit) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableFloatStateOf(1f) }
    val reached = offset.value > width * 0.3f
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(if (offset.value > 1f) (if (reached) color else color.copy(alpha = 0.35f)) else Color.Transparent)
            .pointerInput(Unit) {
                width = size.width.toFloat()
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offset.value > size.width * 0.3f) onQueue()
                        scope.launch { offset.animateTo(0f) }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    onHorizontalDrag = { change, dx ->
                        change.consume()
                        scope.launch { offset.snapTo((offset.value + dx).coerceIn(0f, size.width * 0.6f)) }
                    },
                )
            },
    ) {
        if (offset.value > 1f) Row(Modifier.align(Alignment.CenterStart).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("キューに追加", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.graphicsLayer { translationX = offset.value }) { content() }
    }
}

/** 左右にスワイプできるジャケット。左へ＝次のセクション、右へ＝前のセクション。 */
@Composable
private fun SwipeCover(
    p: ListenPattern, subtitle: String, enabled: Boolean,
    onNext: () -> Unit, onPrev: () -> Unit, modifier: Modifier = Modifier,
) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Cover(
        p, subtitle = subtitle,
        modifier = modifier
            .graphicsLayer {
                translationX = offset.value
                alpha = 1f - (kotlin.math.abs(offset.value) / (size.width.coerceAtLeast(1f) * 1.5f)).coerceIn(0f, 0.6f)
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val threshold = size.width * 0.25f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val v = offset.value
                        scope.launch {
                            when {
                                v < -threshold -> { onNext(); offset.snapTo(size.width * 0.3f) }
                                v > threshold -> { onPrev(); offset.snapTo(-size.width * 0.3f) }
                            }
                            offset.animateTo(0f)
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    onHorizontalDrag = { change, dx -> change.consume(); scope.launch { offset.snapTo(offset.value + dx) } },
                )
            },
    )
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

/** 日本語を読み上げられないときの案内。端末の「日本語の音声を入れる」画面を開ける。 */
@Composable
private fun JapaneseVoiceWarning(msg: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                androidx.compose.material3.TextButton(onClick = {
                    val install = android.content.Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    val settings = android.content.Intent("com.android.settings.TTS_SETTINGS")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(install) }.recoverCatching { context.startActivity(settings) }
                }) { Text("日本語の音声を入れる") }
                androidx.compose.material3.TextButton(onClick = { ListenController.recheckJapanese() }) { Text("もう一度試す") }
            }
        }
    }
}
