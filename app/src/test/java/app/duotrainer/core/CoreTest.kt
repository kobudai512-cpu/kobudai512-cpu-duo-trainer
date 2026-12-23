package app.duotrainer.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DUO 本体のデータは含めず、同じ形式の自作サンプルでテストする。 */
class CoreTest {

    private val sample = """
        #separator:tab
        #html:true
        #tags column:4
        borrow	【動】～を借りる	[sound:a.mp3]	1 SECTION
        umbrella	【名】傘	[sound:b.mp3]	1 SECTION
        look forward to ～	【動】～を楽しみに待つ	[sound:c.mp3]	1 SECTION
        "<span style=""color: red;"">give up</span>"	【動】あきらめる	[sound:d.mp3]	2 SECTION
        dream	【名】夢	[sound:e.mp3]	2 SECTION
        May I borrow your umbrella?	傘を借りてもいいですか。	[sound:f.mp3]
        I'm looking forward to the trip.	旅行を楽しみにしている。	[sound:g.mp3]
        Never give up your dreams.	夢をあきらめるな。	[sound:h.mp3]
    """.trimIndent()

    @Test fun parsesWordsAndSentences() {
        val deck = DeckParser.parse(sample)
        assertEquals(3, deck.sentences.size)
        assertEquals(5, deck.words.size)
        assertEquals("give up", deck.words[3].en)
        assertEquals(listOf(1, 1, 2), deck.sentences.map { it.section })
        assertEquals(listOf(1, 2), deck.sentences[0].wordIds)
        assertEquals(1, deck.word(1)!!.sentenceId)
        assertEquals(3, deck.word(5)!!.sentenceId)
        assertEquals("動", deck.word(1)!!.partOfSpeech)
        assertEquals("～を借りる", deck.word(1)!!.meaning)
    }

    @Test fun headwordMatchingHandlesInflection() {
        val t = TextUtil.tokens("He leaned against the pillar and gazed at the statue.")
        assertNotNull(TextUtil.findHeadword("lean", t))
        assertNotNull(TextUtil.findHeadword("gaze (at～)", t))
        assertNull(TextUtil.findHeadword("umbrella", t))
        val t2 = TextUtil.tokens("Let go of your negative outlook on life.")
        assertNotNull(TextUtil.findHeadword("let go of ～/let ～go", t2))
    }

    @Test fun phraseIncludesSmallWords() {
        fun blanks(head: String, s: String) =
            TextUtil.findPhrase(head, TextUtil.tokens(s))?.map { TextUtil.tokens(s)[it].text }
        assertEquals(listOf("once", "and", "for", "all"), blanks("once and for all", "Let's settle this once and for all."))
        assertEquals(listOf("at", "any", "moment"), blanks("at any moment", "It could start raining at any moment."))
        assertEquals(listOf("looking", "forward", "to"), blanks("look forward to ～", "I'm looking forward to the trip."))
        assertEquals(listOf("take", "a", "chance"), blanks("take a chance", "You should take a chance."))
        assertEquals(listOf("As", "for"), blanks("as for", "As for me, I'm fine."))
        assertEquals(listOf("shook", "head"), blanks("shake one's head", "He shook his head."))
    }

    @Test fun headwordNotations() {
        assertEquals(listOf("a good deal of", "a great deal of"), TextUtil.alternatives("a good[great] deal of"))
        assertEquals(listOf("get lost", "be lost"), TextUtil.alternatives("get [be] lost"))
        assertEquals(listOf("shrink", "shrank", "shrunk"), TextUtil.alternatives("shrink-shrank-shrunk"))
        assertEquals(listOf("be amazed to hear", "be amazed to see"), TextUtil.alternatives("be amazed to hear[see, etc]"))
        fun blanks(head: String, s: String) =
            TextUtil.findPhrase(head, TextUtil.tokens(s))?.map { TextUtil.tokens(s)[it].text }
        assertEquals(listOf("a", "great", "deal", "of"), blanks("a good[great] deal of", "He wasted a great deal of time."))
        assertEquals(listOf("five-year-old"), blanks("～-year-old", "My five-year-old son"))
        assertEquals(listOf("1960s"), blanks("1960s", "It was popular in the 1960s."))
        assertEquals(listOf("catch", "a", "glimpse", "of"), blanks("catch[get/have] a glimpse of", "hoping to catch a glimpse of Michael."))
        assertEquals(listOf("threefold"), blanks("～-fold", "our surplus has swelled threefold."))
        assertEquals(listOf("became", "aware", "of"), blanks("become aware of", "I became aware of someone"))
        assertEquals(listOf("make", "heads", "or", "tails", "of"), blanks("cannot make heads or tails of ～", "they couldn't make heads or tails of them."))
        assertEquals(listOf("damage", "to"), blanks("do[cause] ～ damage toA", "The drought did severe damage to the crops."))
        assertEquals(listOf("looking", "forward", "to"), blanks("look forward to ～ing", "I'm looking forward to seeing you."))
        assertEquals(listOf("We'd", "better"), blanks("had better do", "We'd better make a reservation."))
        assertEquals(listOf("headache"), blanks("ache", "It will cure you of your headache."))
        assertEquals(listOf("Flies"), blanks("fly", "Flies and mosquitoes interfered."))
        assertEquals(listOf("The", "more", "the", "more"), blanks("the 比較級 S+V、the 比較級 S+V", "The more stubborn you are, the more isolated you become."))
        assertEquals(listOf("as", "many", "as"), blanks("as ～ as…（～=much/many/recently/high/farなど）", "The motel can accommodate as many as 400 guests."))
    }

    @Test fun clozeBlanksKeywords() {
        val deck = DeckParser.parse(sample)
        val s = deck.sentence(1)!!
        val c = Cloze.build(s, s.wordIds.mapNotNull(deck::word))
        assertEquals(listOf("borrow", "umbrella"), c.blanks.map { it.answer })
        val rebuilt = c.parts.joinToString("") { if (it is Cloze.Text) it.text else (it as Cloze.Blank).answer }
        assertEquals(s.en, rebuilt)
    }

    @Test fun diffIgnoresCaseAndContractions() {
        val r = TextUtil.diff("I'm looking forward to the trip.", "i am looking forward to the trip")
        assertTrue(r.isPerfect)
        val r2 = TextUtil.diff("Never give up your dreams.", "Never give your dream")
        assertTrue(r2.score < 0.9f)
        assertTrue(r2.parts.any { it.kind == TextUtil.DiffKind.MISSING && it.text == "up" })
    }

    @Test fun diffAcceptsBothFormsOfContractions() {
        // he's = he is / he has、I'd = I would / I had、let's = let us、it's = it is
        assertTrue(TextUtil.diff("He's a good student.", "He is a good student.").isPerfect)
        assertTrue(TextUtil.diff("He is a good student.", "He's a good student.").isPerfect)
        assertTrue(TextUtil.diff("She's been to Paris twice.", "She has been to Paris twice.").isPerfect)
        assertTrue(TextUtil.diff("It's raining.", "It is raining.").isPerfect)
        assertTrue(TextUtil.diff("That's right.", "That is right.").isPerfect)
        assertTrue(TextUtil.diff("There's a cat.", "There is a cat.").isPerfect)
        assertTrue(TextUtil.diff("Let's go.", "Let us go.").isPerfect)
        assertTrue(TextUtil.diff("I'd like some tea.", "I would like some tea.").isPerfect)
        assertTrue(TextUtil.diff("You'd better hurry.", "You had better hurry.").isPerfect)
        assertTrue(TextUtil.diff("He doesn't know.", "He does not know.").isPerfect)
        assertTrue(TextUtil.diff("You're late.", "You are late.").isPerfect)
        // 所有格はそのまま（John's を John is にはしない）
        assertTrue(!TextUtil.diff("John's car is red.", "John is car is red.").isPerfect)
        // 表示は is / has のどちらか 1 語
        val miss = TextUtil.diff("He's been busy.", "He been busy.")
        assertTrue(miss.parts.any { it.kind == TextUtil.DiffKind.MISSING && it.text == "has" })
        assertTrue(TextUtil.onlyMinorErrors(miss))
        assertTrue(TextUtil.sameWord("it's", "it is"))
    }

    @Test fun diffHandlesTyposAndSpeech() {
        val e = "After making sure she was sound asleep, he crept out of the room and set off."
        assertTrue(TextUtil.diff(e, "after making sure she was sound asleep he crept out of the room and set off").isPerfect)
        // 音声入力で off が of と認識されても正解
        assertTrue(TextUtil.diff(e, "after making sure she was sound asleep he crept out of the room and set of", spoken = true).isPerfect)
        // 手で打った of は「つづり違い of→off」1 つにまとまる（余分＋抜けにならない）
        val typed = TextUtil.diff(e, "after making sure she was sound asleep he crept out of the room and set of")
        assertEquals(1, typed.parts.count { it.kind == TextUtil.DiffKind.TYPO })
        assertTrue(typed.parts.none { it.kind == TextUtil.DiffKind.EXTRA || it.kind == TextUtil.DiffKind.MISSING })
    }

    @Test fun srsGrowsLittleByLittle() {
        // 毎回「得意」: 1 日 → 3 日 → 約 1 週間 → 約 2〜3 週間 → 約 1〜2 か月
        var p: Progress? = null
        var day = 0L
        val gaps = mutableListOf<Long>()
        repeat(5) {
            val n = Srs.review(p, Rating.GOOD, day)
            gaps += n.due - day; day = n.due; p = n
        }
        assertEquals(listOf(1L, 3L), gaps.take(2))
        assertTrue(gaps[2] in 6L..9L)
        assertTrue(gaps.zipWithNext().all { (a, b) -> b > a })
        assertTrue(gaps[4] in 30L..80L)
    }

    @Test fun srsWeakResetsAndSlowsDown() {
        val good = Srs.review(Srs.review(null, Rating.GOOD, 0), Rating.GOOD, 1)
        val weak = Srs.review(good, Rating.WEAK, 4)
        assertEquals(5, weak.due)
        assertTrue(weak.ease < good.ease)
        // 苦手のあと思い出せたら 3 日後（いきなり長くはしない）
        assertEquals(8, Srs.review(weak, Rating.GOOD, 5).due)
    }

    @Test fun srsHardGrowsSlowly() {
        val p8 = Progress(interval = 8, due = 0, last = Rating.GOOD, reps = 3)
        val hard = Srs.review(p8, Rating.HARD, 0)
        val good = Srs.review(p8, Rating.GOOD, 0)
        val weak = Srs.review(p8, Rating.WEAK, 0)
        assertEquals(10, hard.due)              // 8 × 1.2 ≈ 10 日
        assertTrue(weak.due < hard.due && hard.due < good.due)
        assertTrue(hard.ease < p8.ease)
        assertEquals(1, Srs.review(null, Rating.HARD, 0).due)
        assertEquals(4, Srs.review(Progress(interval = 3), Rating.HARD, 0).due)
    }

    @Test fun minorErrorsSuggestHard() {
        val e = "He crept out of the room and set off."
        assertTrue(TextUtil.onlyMinorErrors(TextUtil.diff(e, "He crept out the room and set off")))    // of 抜け
        assertTrue(TextUtil.onlyMinorErrors(TextUtil.diff(e, "He crep out of the room and set off")))  // つづり
        assertTrue(!TextUtil.onlyMinorErrors(TextUtil.diff(e, "He walked out of the room and set off"))) // 内容語
    }

    @Test fun earlyReviewDoesNotInflateInterval() {
        // day 0 に正解して次は day 8 の文を、day 2 にもう一度正解した
        val p = Progress(interval = 8, due = 8, last = Rating.GOOD, reps = 3, lastDay = 0)
        val early = Srs.review(p, Rating.GOOD, 2)
        assertEquals(8, early.due)                       // 予定日より前には戻さないし、20 日に飛ばしもしない
        val sameDay = Srs.review(p.copy(lastDay = 2, due = 10), Rating.GOOD, 2)
        assertEquals(10, sameDay.due)                    // その日のうちのやり直しは予定そのまま
        val weak = Srs.review(p, Rating.WEAK, 2)
        assertEquals(3, weak.due)                        // 苦手なら早くても明日に戻す
    }

    @Test fun sameDaySecondTryKeepsWeak() {
        val weak = Srs.review(null, Rating.WEAK, 5)          // 5 日目に苦手
        val again = Srs.review(weak, Rating.GOOD, 5)         // 同じ日にもう一度正解
        assertEquals(Rating.WEAK, again.last)                                // 色は苦手のまま
        assertEquals(6, again.due)                                           // 予定も明日のまま
        assertEquals(Rating.GOOD, Srs.review(weak, Rating.GOOD, 6).last)  // 翌日なら正解になる
        // 今日苦手にした文は、同じ日のセクション学習には出さない
        val deck = DeckParser.parse(sample)
        val p = mapOf(Keys.sentence(1) to weak, Keys.sentence(2) to Progress(due = 9, last = Rating.GOOD, lastDay = 4))
        assertTrue(Planner(deck, p, 5).sectionPending(1).isEmpty())
        assertEquals(listOf(1), Planner(deck, p, 6).sectionPending(1).map { it.id })
    }

    @Test fun sectionShowsOnlyPending() {
        val deck = DeckParser.parse(sample)   // Section 1 = 例文 1, 2
        val progress = mapOf(
            Keys.sentence(1) to Progress(due = 9, last = Rating.GOOD, interval = 8, lastDay = 1),
        )
        val qs = Planner(deck, progress, 2).build(Scope.Section(1), StudyMode.SELF, 20, 10)
        assertEquals(listOf("s:2"), qs.map { it.key })   // 正解して予定がまだ先の文は出さない
        val all = mapOf(Keys.sentence(1) to progress.getValue(Keys.sentence(1)), Keys.sentence(2) to Progress(due = 9, last = Rating.GOOD, lastDay = 1))
        assertEquals(2, Planner(deck, all, 2).build(Scope.Section(1), StudyMode.SELF, 20, 10).size)   // 何もなければ全部
    }

    @Test fun oldMasteredCountsAsGood() {
        // 以前の「簡単」の記録は「正解」として扱う（仕分けは 苦手・難しい・正解 の 3 つ）
        val old = Progress(interval = 8, due = 8, last = Rating.MASTERED, reps = 3, lastDay = 0)
        assertEquals(Category.GOOD, old.category())
        assertEquals(Srs.review(old.copy(last = Rating.GOOD), Rating.GOOD, 8).due, Srs.review(old, Rating.GOOD, 8).due)
        assertEquals(setOf(Category.NEW, Category.WEAK, Category.HARD, Category.GOOD), Category.entries.toSet())
    }

    @Test fun listenPatternsAndShuffle() {
        // プレイリスト（流し方）は 英日英・英日・日英・英だけ
        assertEquals(listOf("英日英", "英日", "日英", "英"), ListenPattern.entries.map { it.short })
        assertEquals(listOf(ListenStep.EN, ListenStep.JA), ListenPattern.EN_JA.steps)
        assertEquals(ListenStep.THINK, ListenPattern.JA_EN.steps[1])      // 日本語のあとに考える間
        assertTrue(ListenOrder.thinkMs(1500, "a long sentence") > 1500)
    }

    @Test fun listenTracksAreSections() {
        // 文ごとのセクション：Section 1 が 3 文、Section 2 が 2 文、Section 3 が 4 文
        val secs = listOf(1, 1, 1, 2, 2, 3, 3, 3, 3)
        val t = ListenOrder.tracks(secs)
        assertEquals(listOf(1, 2, 3), t.map { it.section })
        assertEquals(listOf(0, 3, 5), t.map { it.start })
        // 次へ：次のセクションの頭、最後なら最初へ
        assertEquals(3, ListenOrder.nextTrackStart(secs, 1))
        assertEquals(0, ListenOrder.nextTrackStart(secs, 7))
        // 前へ：途中なら今のセクションの頭、頭なら前のセクション
        assertEquals(3, ListenOrder.prevTrackStart(secs, 4))
        assertEquals(0, ListenOrder.prevTrackStart(secs, 3))
        assertEquals(5, ListenOrder.prevTrackStart(secs, 0))
        // シャッフルはセクションの順番だけ。今のセクションが先頭、中の文の順番はそのまま
        val items = secs.indices.map { "s${secs[it]}-$it" }
        val sh = ListenOrder.shuffleTracks(items, secs, 4, kotlin.random.Random(2))
        assertEquals(listOf("s2-3", "s2-4"), sh.take(2))
        assertEquals(items.toSet(), sh.toSet())
        val shSecs = sh.map { it.substringBefore('-').drop(1).toInt() }
        assertEquals(3, ListenOrder.tracks(shSecs).size)   // セクションはばらばらにならない
    }

    @Test fun listenQueuePlaysFirstThenResumes() {
        // Section 1(0,1) 2(2,3) 3(4) 4(5,6)
        val secs = listOf(1, 1, 2, 2, 3, 4, 4)
        fun adv(c: ListenCursor, skip: Boolean = false, loop: Boolean = true) = ListenOrder.advance(secs, c, skip, loop)
        // キューが空なら、セクションの中は 1 文ずつ、終わったら次のセクション
        assertEquals(1, adv(ListenCursor(0))!!.index)
        assertEquals(2, adv(ListenCursor(1))!!.index)
        // Section 1 を聞いている途中で Section 4 をキューに入れる → Section 1 が終わったら Section 4、そのあと Section 2 に戻る
        var c = ListenCursor(1, queue = listOf(4))
        c = adv(c)!!; assertEquals(5, c.index); assertEquals(2, c.resume)
        c = adv(c)!!; assertEquals(6, c.index)
        c = adv(c)!!; assertEquals(2, c.index); assertEquals(null, c.resume)
        // キューに 2 つ → 入れた順に流してから元の続き
        c = ListenCursor(0, queue = listOf(4, 3))
        c = adv(c, skip = true)!!; assertEquals(5, c.index)
        c = adv(c, skip = true)!!; assertEquals(4, c.index)
        c = adv(c, skip = true)!!; assertEquals(2, c.index)
        // 最後のセクションで繰り返しオフなら止まる。キューがあればそれを流してから止まる
        assertNull(adv(ListenCursor(6), loop = false))
        c = adv(ListenCursor(6, queue = listOf(2)), loop = false)!!
        assertEquals(2, c.index)
        assertEquals(3, adv(c, loop = false)!!.index)
        assertNull(adv(ListenCursor(3, resume = -1), loop = false))   // キューを流し終わったら止まる
    }

    @Test fun masteryTrend() {
        val deck = DeckParser.parse(sample)   // 例文 3 つ
        val p = mapOf(
            Keys.sentence(1) to Progress(last = Rating.GOOD),
            Keys.sentence(2) to Progress(last = Rating.MASTERED),   // 以前の「簡単」も正解に数える
            Keys.sentence(3) to Progress(last = Rating.WEAK),
        )
        assertEquals(2 to 3, Stats.mastery(deck.sentences.map { it.id }, p))
        // 10 日に 1/4、12 日に 2/4、15 日に 3/4。記録のない日は前の値のまま、最初の記録より前は null
        val logs = mapOf(
            10L to DayLog(good = 1, total = 4), 11L to DayLog(answered = 3),   // 古い形式の記録（習得率なし）は飛ばす
            12L to DayLog(good = 2, total = 4), 15L to DayLog(good = 3, total = 4),
        )
        assertEquals(listOf(null, 25f, 25f, 50f, 50f, 50f, 75f, 75f), Stats.masterySeries(logs, (9L..16L).toList()))
        assertEquals(10L, Stats.firstMasteryDay(logs))
        assertNull(Stats.firstMasteryDay(mapOf(1L to DayLog(answered = 5))))
    }

    @Test fun srsReadsOldRecords() {
        val old = Progress(stage = 2, due = 10, last = Rating.GOOD, reps = 2)
        assertTrue(Srs.review(old, Rating.GOOD, 10).due - 10 >= 14)
    }

    @Test fun interleaveAlternatesSections() {
        val deck = DeckParser.parse(sample)
        val p = Planner(deck, emptyMap(), 0, kotlin.random.Random(1))
        val out = p.interleave(deck.sentences)
        assertEquals(3, out.size)
        assertTrue(out.zipWithNext().any { (x, y) -> x.section != y.section })
    }

    @Test fun freeTranslationFromFirstTime() {
        val deck = DeckParser.parse(sample)
        val fresh = Planner(deck, emptyMap(), 0).build(Scope.Today, StudyMode.FREE, 10, 10)
        assertTrue(fresh.isNotEmpty())
        assertTrue(fresh.all { it.mode == StudyMode.FREE && it.key.startsWith("s:") })
        // 和文英訳以外は練習用の記録に分ける（「覚えた」に影響しない）
        val cloze = Planner(deck, emptyMap(), 0).build(Scope.Section(1), StudyMode.CLOZE, 10, 10)
        assertTrue(cloze.all { it.key.startsWith("p:CLOZE:") })
    }

    @Test fun forecastCountsDueDays() {
        val p = mapOf(
            "s:1" to Progress(due = 8), "s:2" to Progress(due = 10), "s:3" to Progress(due = 11),
            "s:4" to Progress(due = 30), "p:CLOZE:1" to Progress(due = 10), "w:1" to Progress(due = 10),
        )
        // 今日=10。期限切れ(8)は今日に含める。練習・単語の記録は数えない
        assertEquals(listOf(2, 1, 0, 0, 0, 0, 0), Stats.forecast(p, 10))
    }

    @Test fun customScopeUsesGivenSentences() {
        val deck = DeckParser.parse(sample)
        val qs = Planner(deck, emptyMap(), 0).build(Scope.Custom("★", listOf(3, 1)), StudyMode.SELF, 10, 10)
        assertEquals(setOf("s:1", "s:3"), qs.map { it.key }.toSet())
        val words = Planner(deck, emptyMap(), 0).build(Scope.Custom("★", listOf(3)), StudyMode.WORD, 10, 10)
        assertEquals(setOf("w:4", "w:5"), words.map { it.key }.toSet())
    }

    @Test fun streakCounts() {
        val d = mapOf(8L to DayLog(answered = 3), 9L to DayLog(answered = 1), 10L to DayLog(answered = 2))
        assertEquals(3, Stats.streak(d, 10))
        assertEquals(3, Stats.streak(d, 11))
        assertEquals(0, Stats.streak(d, 12))
    }

    @Test fun segmenterSplitsOnLongestGaps() {
        // 発話 3 かたまり。1 文目と 2 文目の間は短い間（会話文の中）、2 文目と 3 文目の間は長い間。
        val frames = FloatArray(400) { 0.001f }
        fun speak(a: Int, b: Int) { for (i in a until b) frames[i] = 0.5f }
        speak(10, 60); speak(80, 140); speak(220, 300)
        val env = Envelope(10, frames)
        val runs = Segmenter.speechRuns(env, Segmenter.Options(minGapMs = 150))
        assertEquals(3, runs.size)
        val two = Segmenter.split(env, 2, Segmenter.Options(minGapMs = 150))
        assertEquals(2, two.size)
        // 文末は 0.7 秒延ばすが、次の文の手前（間の無音の中）で止める
        assertTrue(two[0].endMs in 1900L..2100L)
        assertTrue(two[1].startMs in 1900L..2200L)
        assertTrue(two[0].endMs <= two[1].startMs)
    }

    @Test fun segmenterSkipsSectionTitle() {
        // 先頭に短い「Section 1」、そのあと 2 文
        val frames = FloatArray(500) { 0.001f }
        fun speak(a: Int, b: Int) { for (i in a until b) frames[i] = 0.5f }
        speak(5, 40); speak(120, 200); speak(300, 420)
        val env = Envelope(10, frames)
        val segs = Segmenter.split(env, 2, Segmenter.Options(skip = 1))
        assertEquals(2, segs.size)
        assertTrue(segs[0].startMs >= 1000L)
        assertTrue(segs[1].endMs >= 4200L + 600L)
    }

    /** 手元に本物のデータがあるときだけ動く確認用テスト（-Dduo.file=path）。 */
    @Test fun realDeckIfAvailable() {
        val path = System.getProperty("duo.file")?.takeIf { it.isNotBlank() } ?: return
        val deck = DeckParser.parse(File(path).readText())
        println("sentences=${deck.sentences.size} words=${deck.words.size} sections=${deck.sections.size}")
        val linked = deck.words.count { it.sentenceId != null }
        println("words linked to a sentence: $linked / ${deck.words.size}")
        println("sentences without keywords: ${deck.sentences.count { it.wordIds.isEmpty() }}")
        println("per section: " + deck.sections.map { deck.sentencesIn(it).size })
        deck.sentences.take(3).forEach { s ->
            val c = Cloze.build(s, s.wordIds.mapNotNull(deck::word))
            println(c.parts.joinToString("") { if (it is Cloze.Text) it.text else "[${(it as Cloze.Blank).answer}]" })
        }
        assertTrue(deck.sections.size == 45)
    }

    @Test fun sentencesInRangeKeepsSectionOrder() {
        val deck = Deck(
            sentences = listOf(
                Sentence(1, "I like tea.", "紅茶が好き。", 1),
                Sentence(2, "She runs fast.", "彼女は速く走る。", 3),
                Sentence(3, "We met here.", "ここで会った。", 2),
                Sentence(4, "It is cold.", "寒い。", 1),
                Sentence(5, "He left early.", "彼は早く出た。", 4),
            ),
            words = emptyList(),
        )
        assertEquals(listOf(1, 4, 3, 2), deck.sentencesInRange(1, 3).map { it.id })
        assertEquals(listOf(3, 2), deck.sentencesInRange(3, 2).map { it.id })
        assertEquals(listOf(5), deck.sentencesInRange(4, 4).map { it.id })
    }

    @Test
    fun masteryChartFitsData() {
        // 記録は 3 日前から。3か月を選んでも、記録の前の日は出さない（線が右端に押しつぶされない）
        val today = 20000L
        assertEquals((today - 3..today).toList(), Stats.masteryWindow(today - 3, today, 90))
        assertEquals((today - 3..today).toList(), Stats.masteryWindow(today - 3, today, 0))
        assertEquals((today - 13..today).toList(), Stats.masteryWindow(today - 100, today, 14))
        assertEquals(listOf(today), Stats.masteryWindow(null, today, 30))

        // 縦軸は値に合わせる
        val (lo, hi, step) = Stats.chartRange(listOf(null, 30f, 31f, 34f))
        assertTrue(lo <= 30f && hi >= 34f && hi - lo <= 20f, "$lo..$hi")
        assertEquals(0f, (lo / step) % 1f)
        val (lo0, hi0, _) = Stats.chartRange(listOf(0f))
        assertEquals(0f, lo0); assertTrue(hi0 > 0f)
        val (lo1, hi1, _) = Stats.chartRange(listOf(100f))
        assertEquals(100f, hi1); assertTrue(lo1 < 100f)
        assertEquals(Triple(0f, 100f, 50f), Stats.chartRange(listOf(null)))
        val (loW, hiW, _) = Stats.chartRange(listOf(5f, 90f))
        assertTrue(loW <= 5f && hiW >= 90f)
    }
}
