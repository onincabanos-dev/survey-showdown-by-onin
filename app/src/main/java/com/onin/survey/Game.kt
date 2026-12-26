package com.onin.survey

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.*

class Ans(val keys: List<String>, val pts: Int)
class Q(val text: String, val answers: List<Ans>) {
    fun find(input: String) = answers.indexOfFirst { norm(input) in it.keys.map(::norm) }
}
fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
private fun q(s: String) = s.split("|").let { p ->
    Q(p[0], p.drop(1).map { val (k, v) = it.split("="); Ans(k.split("/"), v.toInt()) })
}

// Simulated survey data. Format: Question|answer/accepted variation=points (highest first)
val bank = listOf(
 listOf("Name something you do right after waking up|check phone/check my phone=34|pee/use the toilet=22|brush teeth/brush my teeth=17|stretch=11|drink water=8|make the bed=5",
        "Name a popular pet|dog/dogs=45|cat/cats=30|fish=10|bird/birds=7|hamster=5"),
 listOf("Name something you take to the beach|towel=31|sunscreen/sunblock=24|swimsuit=15|umbrella=12|food/snacks=9|sunglasses=6",
        "Name a place where you must be quiet|library=48|church=19|hospital=13|movie theater/cinema=10|classroom=6"),
 listOf("Name a reason someone is late|traffic=38|overslept/woke up late=29|car trouble=12|lost keys=8|weather/rain=6|kids=4|forgot=2",
        "Name something people lose often|keys=33|phone=24|wallet=17|remote/tv remote=11|socks/sock=7|glasses=4|pen=3"),
 listOf("Name something that has a lock|door=30|car=20|safe=16|phone=12|locker=9|bike/bicycle=6|diary=4|suitcase/luggage=2",
        "Name a job that requires a uniform|police/police officer=32|nurse=21|soldier=15|firefighter=13|pilot=9|chef=6|guard/security guard=3"),
 listOf("Name something that gets better with age|wine=44|cheese=21|people=12|whiskey/whisky=9|friendship=7|furniture=3",
        "Name something you can fold|paper=29|clothes/laundry=26|chair=14|umbrella=10|arms=8|map=6|towel=4")
)
val fastBank = listOf(
 "Name a breakfast food|eggs/egg=36|cereal=22|bread/toast=18|pancakes=12|rice=8",
 "Name a color in a rainbow|red=35|blue=28|yellow=15|green=10|violet/purple=7|orange=4",
 "Name something cold|ice=42|ice cream=25|snow=18|water=8|fridge/refrigerator=5",
 "Name a fruit|apple=40|banana=26|mango=16|orange=9|grapes=6",
 "Name something in a classroom|chair=28|desk=25|board/blackboard/whiteboard=23|teacher=15|books/book=7",
 "Name an animal at the zoo|lion=39|elephant=24|monkey=18|giraffe=11|tiger=7",
 "Name a sport with a ball|basketball=41|soccer/football=29|volleyball=15|baseball=9|tennis=5"
)

class Sound {
    var on by mutableStateOf(true)
    var volume by mutableStateOf(0.8f)
    private var gen: ToneGenerator? = null
    private var level = -1
    fun play(tone: Int, ms: Int = 250) {
        if (!on) return
        runCatching {
            val v = (volume * 100).toInt()
            if (v != level) { gen?.release(); gen = ToneGenerator(AudioManager.STREAM_MUSIC, v); level = v }
            gen?.startTone(tone, ms)
        }
    }
    fun release() { gen?.release(); gen = null; level = -1 }
}

enum class S { MENU, HOW, SETTINGS, SETUP, INTRO, FACEOFF, PLAYPASS, BOARD, STEAL, RESULT, FM_PASS, FM, FM_RESULT, FINAL }

class Game {
    val sound = Sound()
    var screen by mutableStateOf(S.MENU)
    val names = mutableStateListOf("Team Gold", "Team Blue")
    val colors = mutableStateListOf(0, 1)
    val score = mutableStateListOf(0, 0)
    var round by mutableStateOf(0)
    var turn by mutableStateOf(0)
    var strikes by mutableStateOf(0)
    var pot by mutableStateOf(0)
    var msg by mutableStateOf("")
    var wrongPending by mutableStateOf(false)
    val shown = mutableStateListOf<Int>()
    var correct by mutableStateOf(0)
    var wrong by mutableStateOf(0)
    private var questions = emptyList<Q>()
    val question get() = questions[round]
    val mult get() = listOf(1, 1, 2, 1, 3)[round]
    private var face = intArrayOf(-1, -1)
    private var tried = 0

    var fmTeam = 0
    var fmQs = emptyList<Q>()
    var player by mutableStateOf(0)
    var fmIndex by mutableStateOf(0)
    var fmPick by mutableStateOf<Int?>(null)
    val fmScore = mutableStateListOf(0, 0)
    private val used = mutableMapOf<Int, Int>()

    fun start() {
        questions = bank.map { q(it.random()) }
        score[0] = 0; score[1] = 0; fmScore[0] = 0; fmScore[1] = 0
        round = 0; correct = 0; wrong = 0; player = 0; fmIndex = 0; fmPick = null; used.clear()
        newRound()
    }
    private fun newRound() {
        shown.clear(); strikes = 0; pot = 0; msg = ""; wrongPending = false
        face = intArrayOf(-1, -1); tried = 0; turn = round % 2; screen = S.INTRO
    }
    private fun playing() = screen == S.FACEOFF || screen == S.BOARD || screen == S.STEAL

    fun submit(text: String) {
        if (!playing() || wrongPending || text.isBlank()) return
        val i = question.find(text)
        when {
            i in shown -> msg = "Already on the board. Try another."
            i >= 0 -> hit(i)
            else -> { msg = "WRONG"; wrongPending = true; sound.play(ToneGenerator.TONE_PROP_NACK) }
        }
    }
    // Also used by the host override.
    fun hit(i: Int) {
        if (!playing() || i in shown) return
        wrongPending = false; shown.add(i); correct++
        val a = question.answers[i]
        pot += a.pts
        msg = "CORRECT: \${a.keys[0]} (+\${a.pts})"
        sound.play(if (i == 0) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK)
        when {
            screen == S.FACEOFF -> { face[turn] = i; nextFace() }
            screen == S.STEAL || shown.size == question.answers.size -> award(turn)
        }
    }
    fun miss() {
        if (!playing()) return
        wrongPending = false; wrong++; msg = "WRONG"
        when (screen) {
            S.FACEOFF -> nextFace()
            S.STEAL -> award(1 - turn)
            else -> {
                strikes++; sound.play(ToneGenerator.TONE_SUP_ERROR, 400)
                if (strikes == 3) { turn = 1 - turn; screen = S.STEAL; msg = "Steal chance!" }
            }
        }
    }
    private fun nextFace() {
        tried++
        if (tried < 2) { turn = 1 - turn; return }
        val (a, b) = face.toList()
        if (a < 0 && b < 0) { tried = 0; turn = 1 - turn; msg = "Both missed. Face off again."; return }
        turn = if (b < 0 || (a >= 0 && a < b)) 0 else 1
        screen = S.PLAYPASS
    }
    fun choose(play: Boolean) {
        if (screen != S.PLAYPASS) return
        if (!play) turn = 1 - turn
        msg = ""; screen = S.BOARD
        if (shown.size == question.answers.size) award(turn)
    }
    private fun award(team: Int) {
        score[team] += pot * mult
        msg = "\${names[team]} wins \${pot * mult} points"
        screen = S.RESULT
        sound.play(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
    }
    fun next() {
        if (screen != S.RESULT) return
        if (round < 4) { round++; newRound() } else {
            fmTeam = when { score[0] > score[1] -> 0; score[1] > score[0] -> 1; else -> (0..1).random() }
            fmQs = fastBank.shuffled().take(5).map(::q)
            screen = S.FM_PASS
        }
    }
    fun fmSubmit(text: String) {
        if (fmPick != null || text.isBlank()) return
        val i = fmQs[fmIndex].find(text)
        if (player == 1 && i >= 0 && used[fmIndex] == i) { msg = "Already said. Try another."; return }
        fmPick = i; msg = ""
        sound.play(if (i >= 0) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK)
    }
    fun fmOverride(i: Int) { if (player == 0 || used[fmIndex] != i) fmPick = i }
    fun fmNext() {
        val i = fmPick ?: return
        fmPick = null; msg = ""
        if (i >= 0) { fmScore[player] += fmQs[fmIndex].answers[i].pts; correct++ } else wrong++
        if (player == 0) used[fmIndex] = i
        if (fmIndex < 4) fmIndex++
        else if (player == 0) { player = 1; fmIndex = 0; screen = S.FM_PASS }
        else { screen = S.FM_RESULT; sound.play(ToneGenerator.TONE_CDMA_ABBR_ALERT, 800) }
    }
}
