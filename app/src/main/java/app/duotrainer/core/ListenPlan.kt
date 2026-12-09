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

object ListenOrder {
    /** シャッフル：今の文を先頭に置き、残りを混ぜる。 */
    fun <T> shuffled(items: List<T>, current: Int, random: Random = Random.Default): List<T> {
        if (items.isEmpty()) return items
        val c = current.coerceIn(0, items.lastIndex)
        return listOf(items[c]) + items.filterIndexed { i, _ -> i != c }.shuffled(random)
    }

    /** 思い出すための間（ミリ秒）。文が長いほど少し長く。 */
    fun thinkMs(gapMs: Long, en: String): Long = gapMs + en.length * 40L
}
