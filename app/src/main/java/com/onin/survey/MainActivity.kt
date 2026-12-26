package com.onin.survey

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val gold = Color(0xFFFFC928)
val teamColors = listOf(Color(0xFFFFC928), Color(0xFF42A5F5), Color(0xFFEF5350), Color(0xFF66BB6A), Color(0xFFAB47BC))

class MainActivity : ComponentActivity() {
    private val game = Game()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = gold, background = Color(0xFF0D0D10), surface = Color(0xFF1B1B20))) {
                Surface(Modifier.fillMaxSize()) { App(game) }
            }
        }
    }
    override fun onDestroy() { game.sound.release(); super.onDestroy() }
}

@Composable fun Title(t: String, c: Color = gold) =
    Text(t, color = c, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
@Composable fun Btn(t: String, on: () -> Unit) =
    Button(on, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(t, fontSize = 18.sp) }

@Composable fun Entry(key: Any, onSubmit: (String) -> Unit) {
    var text by remember(key) { mutableStateOf("") }
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Host: type the answer") }, singleLine = true)
    Btn("Submit") { onSubmit(text); text = "" }
}

@Composable fun Scores(g: Game) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
    for (t in 0..1) Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(g.names[t], color = teamColors[g.colors[t]]); Title("\${g.score[t]}", teamColors[g.colors[t]])
    }
}

@Composable fun Board(g: Game, all: Boolean = false) = g.question.answers.forEachIndexed { i, a ->
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
            val open = all || i in g.shown
            Text("\${i + 1}. " + if (open) a.keys[0].uppercase() else "• • • • •", fontSize = 18.sp)
            Text(if (open) "\${a.pts}" else "", color = gold, fontSize = 18.sp)
        }
    }
}

@Composable fun SoundControls(s: Sound) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text("Sound effects  "); Switch(s.on, { s.on = it }) }
    Text("Volume")
    Slider(s.volume, { s.volume = it }, onValueChangeFinished = { s.play(android.media.ToneGenerator.TONE_PROP_ACK) })
}

@Composable fun App(g: Game) {
    var paused by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val inGame = g.screen !in listOf(S.MENU, S.HOW, S.SETTINGS, S.SETUP, S.FINAL)
    BackHandler(g.screen != S.MENU) { if (inGame) paused = true else g.screen = S.MENU }

    Crossfade(g.screen, label = "screen") { s ->
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            if (inGame) TextButton({ paused = true }) { Text("❚❚ PAUSE") }
            when (s) {
                S.MENU -> { Spacer(Modifier.height(80.dp)); Title("SURVEY SHOWDOWN\nBY ONIN")
                    Btn("Play") { g.screen = S.SETUP }; Btn("How to Play") { g.screen = S.HOW }; Btn("Settings") { g.screen = S.SETTINGS } }
                S.HOW -> { Title("How to Play")
                    Text("Players answer aloud; the host types.\n\nFace-off: both teams answer, the higher-ranked answer wins and chooses Play or Pass.\n\nThree strikes give the other team one steal. A correct steal takes the bank.\n\nRounds 3 and 5 score x2 and x3.\n\nFast Money: the winning team's two players answer five questions each. Target 200. Player 2 must not hear Player 1.")
                    Btn("Back") { g.screen = S.MENU } }
                S.SETTINGS -> { Title("Settings"); SoundControls(g.sound); Btn("Back") { g.screen = S.MENU } }
                S.SETUP -> { Title("Team Setup")
                    for (t in 0..1) {
                        OutlinedTextField(g.names[t], { g.names[t] = it.take(18) }, label = { Text("Team \${t + 1} name") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            teamColors.forEachIndexed { i, c -> Box(Modifier.size(44.dp).background(c)
                                .border(if (g.colors[t] == i) 4.dp else 0.dp, if (g.colors[t] == i) Color.White else c)
                                .clickable { g.colors[t] = i }) }
                        }
                    }
                    Btn("Start Match") { for (t in 0..1) if (g.names[t].isBlank()) g.names[t] = "Team \${t + 1}"; g.start() }
                    Btn("Back") { g.screen = S.MENU } }
                S.INTRO -> { Spacer(Modifier.height(100.dp)); Title("ROUND \${g.round + 1}")
                    Title(listOf("EASY", "NORMAL", "MEDIUM", "HARD", "VERY HARD")[g.round] + "  x\${g.mult}", Color.White)
                    Btn("Face-Off") { g.screen = S.FACEOFF } }
                S.FACEOFF, S.BOARD, S.STEAL -> {
                    Scores(g); Text("Round \${g.round + 1} · Bank \${g.pot} · x\${g.mult}")
                    Title(g.question.text, Color.White)
                    Title((if (s == S.FACEOFF) "Face-off: " else if (s == S.STEAL) "STEAL: " else "") + g.names[g.turn], teamColors[g.colors[g.turn]])
                    if (s == S.FACEOFF && g.shown.isEmpty()) TextButton({ g.turn = 1 - g.turn }) { Text("Switch who answers first") }
                    if (s == S.BOARD) Title("✖ ".repeat(g.strikes), Color.Red)
                    Text(g.msg, color = gold, fontSize = 20.sp)
                    if (g.wrongPending) {
                        Btn("Confirm WRONG") { g.miss() }
                        Text("Host override, accept as:")
                        g.question.answers.forEachIndexed { i, a -> if (i !in g.shown) OutlinedButton({ g.hit(i) }) { Text(a.keys[0]) } }
                    } else {
                        Entry("\${g.round}-\${g.turn}", g::submit)
                        TextButton({ g.miss() }) { Text("No answer (counts as wrong)") }
                        Board(g)
                    }
                }
                S.PLAYPASS -> { Title("\${g.names[g.turn]} wins the face-off", teamColors[g.colors[g.turn]])
                    Board(g); Btn("Play") { g.choose(true) }; Btn("Pass") { g.choose(false) } }
                S.RESULT -> { Title(g.msg); Board(g, true); Title("Leaderboard"); Scores(g)
                    Btn(if (g.round < 4) "Next Round" else "Fast Money") { g.next() } }
                S.FM_PASS -> { Title("FAST MONEY"); Title(g.names[g.fmTeam], teamColors[g.colors[g.fmTeam]])
                    Text("Player \${g.player + 1} only. The other player must be out of sight and earshot.")
                    Btn("Player \${g.player + 1} ready") { g.screen = S.FM } }
                S.FM -> { val q = g.fmQs[g.fmIndex]
                    Text("Player \${g.player + 1} · Question \${g.fmIndex + 1} of 5")
                    Title(q.text, Color.White); Text(g.msg, color = gold)
                    val pick = g.fmPick
                    if (pick == null) Entry("\${g.player}-\${g.fmIndex}", g::fmSubmit).also { TextButton({ g.fmSubmit("-") }) { Text("Skip") } }
                    else {
                        Title(if (pick >= 0) "CORRECT +\${q.answers[pick].pts}" else "WRONG")
                        Btn("Next") { g.fmNext() }
                        if (pick < 0) { Text("Host override:")
                            q.answers.forEachIndexed { i, a -> OutlinedButton({ g.fmOverride(i) }) { Text(a.keys[0]) } }
                        }
                    } }
                S.FM_RESULT -> { val total = g.fmScore.sum()
                    Title("Player 1: \${g.fmScore[0]}"); Title("Player 2: \${g.fmScore[1]}"); Title("Combined: $total / 200")
                    Title(if (total >= 200) "TARGET REACHED!" else "Just short!", Color.White)
                    Btn("Final Results") { g.screen = S.FINAL } }
                S.FINAL -> { val a = g.score[0]; val b = g.score[1]
                    Title(if (a == b) "IT'S A TIE" else "\${g.names[if (a > b) 0 else 1]} WINS"); Scores(g)
                    Text("Correct: \${g.correct}\nWrong: \${g.wrong}\nFast Money: \${g.fmScore.sum()}\nTotal points earned: \${a + b + g.fmScore.sum()}", fontSize = 20.sp)
                    Btn("Play Again") { g.start() }; Btn("Main Menu") { g.screen = S.MENU } }
            }
        }
    }
    if (paused) AlertDialog({ paused = false; confirm = null }, confirmButton = {}, title = { Text(confirm?.let { "$it?" } ?: "Paused") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val c = confirm
            if (c == null) {
                Btn("Resume") { paused = false }; Btn("Restart Game") { confirm = "Restart Game" }; Btn("Main Menu") { confirm = "Main Menu" }
                SoundControls(g.sound)
            } else {
                Text("Current progress will be lost.")
                Btn("Yes") { paused = false; confirm = null; if (c == "Main Menu") g.screen = S.MENU else g.start() }
                Btn("Cancel") { confirm = null }
            }
        }
    })
}
