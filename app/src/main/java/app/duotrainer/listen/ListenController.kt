package app.duotrainer.listen

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.duotrainer.core.ListenCursor
import app.duotrainer.core.ListenOrder
import app.duotrainer.core.ListenPattern
import app.duotrainer.core.ListenStep
import app.duotrainer.core.ListenTrack
import app.duotrainer.core.Segment
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** 聞き流しの 1 文。CD 音声の区間が分かればそれを、なければ TTS で読む。 */
data class ListenItem(
    val sentenceId: Int,
    val section: Int,
    val en: String,
    val ja: String,
    val trackUri: String? = null,
    val segment: Segment? = null,
)

data class ListenState(
    val title: String = "",
    val items: List<ListenItem> = emptyList(),
    val index: Int = 0,
    val playing: Boolean = false,
    /** 今読んでいるもの（"英語" "日本語" "間"） */
    val phase: String = "",
    val pattern: ListenPattern = ListenPattern.EN_JA_EN,
    val repeat: Int = 1,
    /** 文と文の間（秒） */
    val gapSec: Float = 1.5f,
    val loop: Boolean = true,
    val speed: Float = 1.0f,
    /** シャッフル中か。元の順番は [original] に残す。 */
    val shuffle: Boolean = false,
    val original: List<ListenItem> = emptyList(),
    /** 再生キュー（右スワイプで「次に再生」に入れたセクション番号。先頭から優先） */
    val queue: List<Int> = emptyList(),
    /** キューを流し終わったら戻る位置（ListenCursor.resume） */
    val resume: Int? = null,
) {
    val active: Boolean get() = items.isNotEmpty()
    val current: ListenItem? get() = items.getOrNull(index)
    /** 「曲」＝セクションごとのまとまり。 */
    val tracks: List<ListenTrack> get() = ListenOrder.tracks(items.map { it.section })
    val trackIndex: Int get() = ListenOrder.trackOf(tracks, index)
    val track: ListenTrack? get() = tracks.getOrNull(trackIndex)
}

/**
 * 聞き流しの再生を管理する（アプリ全体で 1 つ）。
 * 画面を消しても止まらないよう、再生中は [ListenService]（通知付きの前面サービス）を動かす。
 */
object ListenController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var audio: ListenAudio? = null
    private var appContext: Context? = null

    private val _state = MutableStateFlow(ListenState())
    val state: StateFlow<ListenState> = _state

    fun start(context: Context, title: String, items: List<ListenItem>, speed: Float, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val ctx = context.applicationContext
        appContext = ctx
        if (audio == null) audio = ListenAudio(ctx)
        val at = startIndex.coerceIn(0, items.lastIndex)
        _state.update {
            if (it.shuffle) it.copy(title = title, items = ListenOrder.shuffleTracks(items, items.map { x -> x.section }, at),
                original = items, index = at - (ListenOrder.tracks(items.map { x -> x.section }).let { t -> t[ListenOrder.trackOf(t, at)].start }),
                speed = speed)
            else it.copy(title = title, items = items, original = items, index = at, speed = speed)
        }
        val intent = Intent(ctx, ListenService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent) else ctx.startService(intent)
        play()
    }

    fun play() {
        if (!_state.value.active) return
        job?.cancel()
        _state.update { it.copy(playing = true) }
        job = scope.launch { runFrom(_state.value.index) }
    }

    fun pause() {
        job?.cancel()
        audio?.stop()
        _state.update { it.copy(playing = false, phase = "") }
    }

    fun toggle() = if (_state.value.playing) pause() else play()

    fun jumpTo(index: Int) {
        val n = _state.value.items.size
        if (n == 0) return
        // 自分で選んだ所へ飛んだら、キューのあとはそこからの続きを流す
        _state.update { it.copy(index = ((index % n) + n) % n, resume = null) }
        if (_state.value.playing) play()
    }

    /** 右スワイプ：セクションを再生キューに入れる（今のセクションが終わったら優先して流す）。 */
    fun addToQueue(section: Int) = _state.update { it.copy(queue = it.queue + section) }

    fun removeFromQueue(position: Int) = _state.update {
        it.copy(queue = it.queue.filterIndexed { i, _ -> i != position })
    }

    private fun cursor(st: ListenState) = ListenCursor(st.index, st.queue, st.resume)

    private fun sections() = _state.value.items.map { it.section }

    /** 次の曲。キューがあればそれを、なければ次のセクションの頭。 */
    fun next() {
        val st = _state.value
        val c = ListenOrder.advance(sections(), cursor(st), skipTrack = true, loop = true) ?: return
        _state.update { it.copy(index = c.index, queue = c.queue, resume = c.resume) }
        if (_state.value.playing) play()
    }
    /** 前へ：セクションの途中なら頭から、頭なら前のセクション。 */
    fun prev() = jumpTo(ListenOrder.prevTrackStart(sections(), _state.value.index))

    fun stop() {
        job?.cancel()
        audio?.stop()
        _state.value = ListenState(
            pattern = _state.value.pattern, repeat = _state.value.repeat,
            gapSec = _state.value.gapSec, loop = _state.value.loop, shuffle = _state.value.shuffle,
        )
        appContext?.let { it.stopService(Intent(it, ListenService::class.java)) }
    }

    /** プレイリストを切り替える。再生中なら今の文の頭から新しい流し方で流し直す。 */
    fun setPattern(p: ListenPattern) {
        if (_state.value.pattern == p) return
        _state.update { it.copy(pattern = p) }
        if (_state.value.playing) play()
    }

    /** シャッフルの切り替え。今の曲（セクション）はそのままで、その後のセクションの順番だけ変わる。 */
    fun toggleShuffle() {
        _state.update { st ->
            val cur = st.current
            val inTrack = st.index - (st.track?.start ?: 0)
            if (!st.shuffle) st.copy(shuffle = true, items = ListenOrder.shuffleTracks(st.items, st.items.map { it.section }, st.index), index = inTrack, resume = null)
            else {
                val back = st.original.ifEmpty { st.items }
                st.copy(shuffle = false, items = back, index = back.indexOf(cur).coerceAtLeast(0), resume = null)
            }
        }
    }
    fun setRepeat(n: Int) = _state.update { it.copy(repeat = n.coerceIn(1, 5)) }
    fun setGap(sec: Float) = _state.update { it.copy(gapSec = sec) }
    fun setLoop(on: Boolean) = _state.update { it.copy(loop = on) }

    private suspend fun runFrom(start: Int) {
        val a = audio ?: return
        var i = start
        while (coroutineContext.isActive) {
            val st = _state.value
            if (i !in st.items.indices) break
            _state.update { it.copy(index = i) }
            val item = st.items[i]
            repeat(st.repeat) {
                val s = _state.value
                val gap = (s.gapSec * 1000).toLong()
                val steps = s.pattern.steps
                steps.forEachIndexed { k, step ->
                    when (step) {
                        ListenStep.EN -> english(a, item, s.speed)
                        ListenStep.JA -> japanese(a, item, s.speed)
                        // 英文を思い出す時間（文の長さに合わせて少し長め）
                        ListenStep.THINK -> pause(ListenOrder.thinkMs(gap, item.en))
                    }
                    if (step != ListenStep.THINK && steps.getOrNull(k + 1) != ListenStep.THINK) pause(gap)
                }
            }
            // 次の文：セクションが終わったら、キューのセクションを先に流す
            val now = _state.value
            val c = ListenOrder.advance(now.items.map { it.section }, cursor(now), skipTrack = false, loop = now.loop) ?: break
            _state.update { it.copy(queue = c.queue, resume = c.resume) }
            i = c.index
        }
        _state.update { it.copy(playing = false, phase = "") }
    }

    private suspend fun english(a: ListenAudio, item: ListenItem, speed: Float) {
        _state.update { it.copy(phase = "英語") }
        val uri = item.trackUri
        val seg = item.segment
        if (uri != null && seg != null) a.playSegment(Uri.parse(uri), seg, speed)
        else a.speak(item.en, Locale.US, speed)
    }

    private suspend fun japanese(a: ListenAudio, item: ListenItem, speed: Float) {
        _state.update { it.copy(phase = "日本語") }
        a.speak(item.ja, Locale.JAPAN, speed)
    }

    private suspend fun pause(ms: Long) {
        _state.update { it.copy(phase = "間") }
        delay(ms)
    }
}

/** 聞き流し用の音声（終わるまで待てる suspend 版）。 */
private class ListenAudio(private val context: Context) {
    private var media: MediaPlayer? = null
    private var mediaUri: Uri? = null
    private val ready = CompletableDeferred<Unit>()
    private val done = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private var counter = 0
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(context) { ready.complete(Unit) }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) { done.remove(id)?.complete(Unit) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) { done.remove(id)?.complete(Unit) }
            override fun onError(id: String, errorCode: Int) { done.remove(id)?.complete(Unit) }
        })
    }

    suspend fun playSegment(uri: Uri, seg: Segment, speed: Float) {
        val mp = if (mediaUri == uri && media != null) media!! else {
            media?.release()
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                setDataSource(context, uri)
                prepare()
            }.also { media = it; mediaUri = uri }
        }
        mp.seekTo(seg.startMs.toInt())
        runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
        mp.start()
        try {
            while (coroutineContext.isActive && mp.isPlaying && mp.currentPosition < seg.endMs) delay(30)
        } finally {
            if (mp.isPlaying) mp.pause()
        }
    }

    suspend fun speak(text: String, locale: Locale, speed: Float) {
        withTimeoutOrNull(5000) { ready.await() } ?: return
        val id = "u${counter++}"
        val wait = CompletableDeferred<Unit>()
        done[id] = wait
        tts.language = locale
        tts.setSpeechRate(speed)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        try {
            withTimeoutOrNull(5000L + text.length * 250L) { wait.await() }
        } finally {
            done.remove(id)
            if (!coroutineContext.isActive) tts.stop()
        }
    }

    fun stop() {
        media?.let { if (it.isPlaying) it.pause() }
        tts.stop()
    }
}
