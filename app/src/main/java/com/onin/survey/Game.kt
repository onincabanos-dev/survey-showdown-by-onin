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
 listOf("Ano ang unang ginagawa ng marami pagkagising?|tumingin sa cellphone/check ng cellphone=34|umihi/mag-CR=22|magsipilyo=17|mag-unat/stretching=11|uminom ng tubig=8|ayusin ang higaan=5",
        "Anong alagang hayop ang karaniwang inaalagaan sa bahay?|aso=45|pusa=30|isda=10|ibon=7|hamster=5"),
 listOf("Ano ang dinadala kapag pupunta sa beach?|tuwalya=31|sunscreen/sunblock=24|swimsuit=15|payong=12|pagkain/snacks=9|salaming pang-araw=6",
        "Saan kailangang tahimik ang mga tao?|librarya/aklatan=48|simbahan=19|ospital=13|sinehan/cinema=10|silid-aralan=6"),
 listOf("Bakit nahuhuli ang isang tao?|trapiko/traffic=38|napasarap ang tulog=29|nasiraan ng sasakyan=12|nawala ang susi=8|masamang panahon/ulan=6|dahil sa mga anak=4|nakalimutan=2",
        "Anong gamit ang madalas mawala?|susi=33|cellphone/phone=24|pitaka/wallet=17|remote=11|medyas=7|salamin=4|ballpen=3"),
 listOf("Anong bagay ang may kandado?|pinto=30|kotse=20|vault/safe=16|cellphone=12|locker=9|bisikleta=6|talaarawan/diary=4|maleta=2",
        "Anong trabaho ang nangangailangan ng uniporme?|pulis=32|nars=21|sundalo=15|bumbero=13|piloto=9|kusinero/chef=6|guwardiya/security guard=3"),
 listOf("Anong bagay ang mas gumaganda habang tumatagal?|alak=44|keso=21|tao=12|whiskey=9|pagkakaibigan=7|muwebles=3",
        "Anong bagay ang puwedeng tupiin?|papel=29|damit=26|upuan=14|payong=10|braso=8|mapa=6|tuwalya=4")
)
val fastBank = listOf(
 "Anong pagkain ang karaniwang almusal?|itlog=36|cereal=22|tinapay/toast=18|pancake=12|kanin=8",
 "Anong kulay ang makikita sa bahaghari?|pula=35|asul/blue=28|dilaw=15|berde=10|lila/violet=7|kahel/orange=4",
 "Anong bagay ang malamig?|yelo=42|ice cream=25|niyebe/snow=18|tubig=8|refrigerator/ref=5",
 "Magbigay ng isang prutas.|mansanas=40|saging=26|mangga=16|dalandan/orange=9|ubas=6",
 "Anong bagay ang makikita sa silid-aralan?|upuan=28|mesa=25|pisara/whiteboard=23|guro/teacher=15|libro=7",
 "Anong hayop ang makikita sa zoo?|leon=39|elepante=24|unggoy=18|dyirap=11|tigre=7",
 "Anong isport ang gumagamit ng bola?|basketball=41|football/soccer=29|volleyball=15|baseball=9|tennis=5"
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
            i in shown -> msg = "Nasa board na ang sagot. Subukan ang iba."
            i >= 0 -> hit(i)
            else -> { msg = "MALI"; wrongPending = true; sound.play(ToneGenerator.TONE_PROP_NACK) }
        }
    }
    // Also used by the host override.
    fun hit(i: Int) {
        if (!playing() || i in shown) return
        wrongPending = false; shown.add(i); correct++
        val a = question.answers[i]
        pot += a.pts
        msg = "TAMA: ${a.keys[0]} (+${a.pts})"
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
                if (strikes == 3) { turn = 1 - turn; screen = S.STEAL; msg = "May pagkakataong umagaw ng puntos!" }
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
        msg = "${names[team]} ang nakakuha ng ${pot * mult} puntos!"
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
        if (player == 1 && i >= 0 && used[fmIndex] == i) { msg = "Nasabi na ito. Magbigay ng ibang sagot."; return }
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
