package app.duotrainer.core

import kotlin.random.Random

/** 聞き流しの 1 文の中で流すもの。THINK は英文を思い出すための長めの間。 */
enum class ListenStep { EN, JA, THINK }

/**
 * 1 文をどう流すか（聞き流し画面では「プレイリスト」として切り替える）。
 * short はジャケットに大きく出す文字。
 */
enum class ListenPattern(val label: String, val short: String, val description: String, val steps: List<ListenStep>) {
    EN_JA_EN("英→日→英", "英日英", "英語 → 意味 → もう一度英語", listOf(ListenStep.EN, ListenStep.JA, ListenStep.EN)),
    EN_JA("英→日", "英日", "英語を聞いて意味をつかむ", listOf(ListenStep.EN, ListenStep.JA)),
    JA_EN("日→英", "日英", "日本語を聞いて英語を思い出す", listOf(ListenStep.JA, ListenStep.THINK, ListenStep.EN)),
    EN("英語だけ", "英", "英語だけを続けて聞く", listOf(ListenStep.EN)),
}

/** 聞き流しの「曲」＝ 1 セクション。[start] は全体の並びの中の最初の文の位置。 */
data class ListenTrack(val section: Int, val start: Int, val size: Int) {
    val end: Int get() = start + size
    operator fun contains(index: Int) = index in start until end
}

/**
 * 再生位置と再生キュー。[queue] は「次に再生」に入れたセクション（先頭から順に優先して流す）。
 * [resume] はキューを流し終わったあとに戻る位置（-1 なら止まる、null ならふつうに次へ）。
 */
data class ListenCursor(val index: Int, val queue: List<Int> = emptyList(), val resume: Int? = null)

object ListenOrder {
    /**
     * 次に流す位置。skipTrack = true は「次へ」ボタン（今のセクションを飛ばす）。
     * セクションが終わったら、キューに入れたセクションを先に流し、終わったら元の続きに戻る。
     * 最後まで行って loop でなければ null（止まる）。
     */
    fun advance(sections: List<Int>, c: ListenCursor, skipTrack: Boolean, loop: Boolean): ListenCursor? {
        val t = tracks(sections)
        if (t.isEmpty()) return null
        val k = trackOf(t, c.index)
        if (!skipTrack && c.index + 1 < t[k].end) return c.copy(index = c.index + 1)
        val q = c.queue.filter { s -> t.any { it.section == s } }
        if (q.isNotEmpty()) {
            val target = t.first { it.section == q.first() }
            val natural = when {
                k + 1 < t.size -> t[k + 1].start
                loop -> 0
                else -> -1
            }
            return ListenCursor(target.start, q.drop(1), c.resume ?: natural)
        }
        c.resume?.let { return if (it < 0) null else ListenCursor(it) }
        return when {
            k + 1 < t.size -> ListenCursor(t[k + 1].start)
            loop -> ListenCursor(0)
            else -> null
        }
    }

    /** 文ごとのセクション番号の並びを、続いている所ごとに「曲」にまとめる。 */
    fun tracks(sections: List<Int>): List<ListenTrack> {
        val out = mutableListOf<ListenTrack>()
        var i = 0
        while (i < sections.size) {
            var j = i
            while (j < sections.size && sections[j] == sections[i]) j++
            out += ListenTrack(sections[i], i, j - i)
            i = j
        }
        return out
    }

    fun trackOf(tracks: List<ListenTrack>, index: Int): Int = tracks.indexOfFirst { index in it }.coerceAtLeast(0)

    /** 次の曲の先頭（最後の曲なら最初の曲に戻る）。 */
    fun nextTrackStart(sections: List<Int>, index: Int): Int {
        val t = tracks(sections)
        if (t.isEmpty()) return 0
        return t[(trackOf(t, index) + 1) % t.size].start
    }

    /** 前へ：曲の途中なら曲の頭、頭にいれば前の曲の頭（音楽アプリと同じ）。 */
    fun prevTrackStart(sections: List<Int>, index: Int): Int {
        val t = tracks(sections)
        if (t.isEmpty()) return 0
        val k = trackOf(t, index)
        return if (index > t[k].start) t[k].start else t[(k - 1 + t.size) % t.size].start
    }

    /** シャッフル：曲（セクション）の順番だけを混ぜる。今の曲が先頭、曲の中の文の順番はそのまま。 */
    fun <T> shuffleTracks(items: List<T>, sections: List<Int>, current: Int, random: Random = Random.Default): List<T> {
        val t = tracks(sections)
        if (t.isEmpty()) return items
        val k = trackOf(t, current)
        val order = listOf(t[k]) + t.filterIndexed { i, _ -> i != k }.shuffled(random)
        return order.flatMap { items.subList(it.start, it.end) }
    }

    /** 思い出すための間（ミリ秒）。文が長いほど少し長く。 */
    fun thinkMs(gapMs: Long, en: String): Long = gapMs + en.length * 40L
}
