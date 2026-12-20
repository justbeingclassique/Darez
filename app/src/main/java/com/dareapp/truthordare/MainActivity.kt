@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.dareapp.truthordare

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import kotlin.math.floor
import kotlin.random.Random

const val MIX = "Mix"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleRefresh(applicationContext)
        Thread { RemoteCards.refresh(applicationContext) }.start()
        setContent { Root() }
    }

    override fun onPause() {
        super.onPause()
        Audio.onPause()
    }

    override fun onResume() {
        super.onResume()
        Audio.onResume()
    }
}

fun loadList(p: SharedPreferences, key: String): List<String> = try {
    val a = JSONArray(p.getString(key, "[]"))
    List(a.length()) { a.getString(it) }
} catch (e: Exception) {
    emptyList()
}

fun saveList(p: SharedPreferences, key: String, v: List<String>) {
    p.edit().putString(key, JSONArray(v).toString()).apply()
}

class AppSettings(private val prefs: SharedPreferences) {
    var count by mutableIntStateOf(prefs.getInt("count", 2).coerceIn(2, 12))
    val names = mutableStateListOf<String>().apply {
        val saved = loadList(prefs, "names")
        for (i in 0 until 12) add(saved.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Player ${i + 1}")
    }
    var sfx by mutableStateOf(prefs.getBoolean("sfx", true))
    var music by mutableStateOf(prefs.getBoolean("music", true))
    var customTruths by mutableStateOf(loadList(prefs, "custom_truths"))
    var customDares by mutableStateOf(loadList(prefs, "custom_dares"))

    fun save() {
        prefs.edit().putInt("count", count).putBoolean("sfx", sfx).putBoolean("music", music).apply()
        saveList(prefs, "names", names.toList())
    }

    fun addCard(isTruth: Boolean, text: String) {
        if (isTruth) {
            customTruths = customTruths + text
            saveList(prefs, "custom_truths", customTruths)
        } else {
            customDares = customDares + text
            saveList(prefs, "custom_dares", customDares)
        }
    }
}

data class GameConfig(
    val level: String,
    val players: List<String>,
    val cats: List<String>,
    val customTruths: List<String>,
    val customDares: List<String>
)

enum class Screen { AGE, MENU, SETTINGS, GAME }

@Composable
fun Root() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("app", Context.MODE_PRIVATE) }
    val settings = remember { AppSettings(prefs) }
    var ageOk by remember { mutableStateOf(prefs.getBoolean("age_ok", false)) }
    var screen by remember { mutableStateOf(Screen.MENU) }
    var game by remember { mutableStateOf<GameConfig?>(null) }
    val lastGame = remember { arrayOfNulls<GameConfig>(1) }
    game?.let { lastGame[0] = it }
    var gameTier by remember { mutableStateOf<String?>(null) }

    val shown = if (!ageOk) Screen.AGE else screen
    val themeTier = if (shown == Screen.GAME) gameTier else null
    val musicTier = if (shown == Screen.GAME) game?.level?.takeIf { it != MIX } else null

    LaunchedEffect(settings.sfx) { Audio.sfxOn = settings.sfx }
    LaunchedEffect(settings.music) { Audio.setMusic(settings.music) }
    LaunchedEffect(musicTier) { Audio.setTier(musicTier) }

    fun start(level: String) {
        val n = settings.count
        val raw = settings.names.take(n).mapIndexed { i, s -> s.trim().ifEmpty { "Player ${i + 1}" } }
        val seen = mutableSetOf<String>()
        val names = raw.mapIndexed { i, s ->
            if (seen.add(s)) s else "$s ${i + 1}".also { seen.add(it) }
        }
        val hasCustom = settings.customTruths.isNotEmpty() || settings.customDares.isNotEmpty()
        val cats = when (level) {
            MIX -> Cards.categories + (if (hasCustom) listOf("Custom") else emptyList())
            else -> listOf(level)
        }
        game = GameConfig(level, names, cats, settings.customTruths, settings.customDares)
        gameTier = if (level == MIX) null else level
        screen = Screen.GAME
    }

    AppTheme(themeTier) {
        BackHandler(enabled = shown == Screen.GAME || shown == Screen.SETTINGS) {
            game = null
            gameTier = null
            screen = Screen.MENU
        }
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                val fwd = targetState.ordinal > initialState.ordinal
                if (fwd) {
                    (fadeIn(tween(380)) + slideInHorizontally(tween(380)) { it / 6 }) togetherWith
                        (fadeOut(tween(260)) + slideOutHorizontally(tween(380)) { -it / 8 })
                } else {
                    (fadeIn(tween(380)) + slideInHorizontally(tween(380)) { -it / 6 }) togetherWith
                        (fadeOut(tween(260)) + slideOutHorizontally(tween(380)) { it / 8 })
                }
            },
            label = "screen"
        ) { s ->
            when (s) {
                Screen.AGE -> AgeGate(
                    onConfirm = {
                        prefs.edit().putBoolean("age_ok", true).apply()
                        ageOk = true
                    },
                    onDecline = { (ctx as? ComponentActivity)?.finishAffinity() }
                )
                Screen.MENU -> MenuScreen(
                    settings = settings,
                    onLevel = { Audio.tap(); start(it) },
                    onSettings = { Audio.tap(); screen = Screen.SETTINGS }
                )
                Screen.SETTINGS -> SettingsScreen(settings, onBack = { screen = Screen.MENU })
                Screen.GAME -> {
                    val cfg = game ?: lastGame[0]
                    if (cfg != null) {
                        GameScreen(
                            cfg = cfg,
                            onTier = { gameTier = it },
                            onExit = {
                                game = null
                                gameTier = null
                                screen = Screen.MENU
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AgeGate(onConfirm: () -> Unit, onDecline: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("21+", fontSize = 72.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            "This game contains adult language and sexually explicit content. You must be 21 or older to play.",
            textAlign = TextAlign.Center,
            fontSize = 16.sp
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) {
            Text("I'm 21 or older", modifier = Modifier.padding(8.dp))
        }
        TextButton(onClick = onDecline) { Text("I'm under 21") }
    }
}

// ------------------------------------------------------------------ level menu
@Composable
fun MenuScreen(settings: AppSettings, onLevel: (String) -> Unit, onSettings: () -> Unit) {
    val hasCustom = settings.customTruths.isNotEmpty() || settings.customDares.isNotEmpty()
    val levels = buildList {
        addAll(Cards.categories)
        add(MIX)
        if (hasCustom) add("Custom")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Truth or Dare", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (settings.count == 2) "2 players  ·  couple mode" else "${settings.count} players  ·  group mode",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            OutlinedButton(onClick = onSettings) { Text("Settings") }
        }
        Spacer(Modifier.height(8.dp))
        Text("Choose a level", fontSize = 15.sp, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(14.dp))
        levels.forEachIndexed { index, level ->
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(70L * index)
                shown = true
            }
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 4 }
            ) {
                Column {
                    LevelCard(level, onClick = { onLevel(level) })
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun LevelCard(level: String, onClick: () -> Unit) {
    val t = if (level == MIX) Themes.default else Themes.of(level)
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(t.bgBottom, lerp(t.bgBottom, t.primary, 0.55f))))
            .border(1.dp, t.primary.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (level == MIX) "Mix It Up" else level,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(Cards.blurb(level), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
        }
        val heat = Cards.heat(level)
        Row {
            repeat(5) { i ->
                Box(
                    Modifier
                        .padding(2.dp)
                        .size(8.dp)
                        .background(if (i < heat) t.secondary else Color.White.copy(alpha = 0.18f), CircleShape)
                )
            }
        }
    }
}

// -------------------------------------------------------------------- settings
@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { settings.save() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.width(8.dp))
            Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))

        Text("Number of players", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 2..12) {
                FilterChip(
                    selected = settings.count == n,
                    onClick = {
                        settings.count = n
                        settings.save()
                        Audio.tap()
                    },
                    label = { Text("$n") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Crossfade(targetState = settings.count == 2, label = "mode") { two ->
            Text(
                if (two) "Two players: every card is written for the two of you."
                else "${settings.count} players: cards are written for a group.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("Player names", fontWeight = FontWeight.SemiBold)
        for (i in 0 until settings.count) {
            OutlinedTextField(
                value = settings.names[i],
                onValueChange = { settings.names[i] = it.take(14) },
                singleLine = true,
                label = { Text("Player ${i + 1}") },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("Sound", fontWeight = FontWeight.SemiBold)
        SwitchRow("Sound effects", settings.sfx) {
            settings.sfx = it
            settings.save()
        }
        SwitchRow("Music", settings.music) {
            settings.music = it
            settings.save()
        }

        Spacer(Modifier.height(20.dp))
        Text("Cards", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Add your own truth or dare")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                Thread {
                    val ok = RemoteCards.refresh(ctx.applicationContext)
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            ctx,
                            if (ok) "New cards downloaded" else "Couldn't reach your repo (check internet)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.start()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Refresh cards now") }
        Spacer(Modifier.height(24.dp))
    }

    if (showAdd) {
        AddCardDialog(
            onDismiss = { showAdd = false },
            onAdd = { isTruth, text ->
                settings.addCard(isTruth, text)
                showAdd = false
            }
        )
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun AddCardDialog(onDismiss: () -> Unit, onAdd: (Boolean, String) -> Unit) {
    var isTruth by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add your own card") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isTruth, onClick = { isTruth = true }, label = { Text("Truth") })
                    FilterChip(selected = !isTruth, onClick = { isTruth = false }, label = { Text("Dare") })
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("Type your truth or dare") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onAdd(isTruth, text.trim()) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------------------ game
enum class Phase { IDLE, SPINNING, PICKED, CARD }

@Composable
fun GameScreen(cfg: GameConfig, onTier: (String?) -> Unit, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val remote = remember { RemoteCards.load(ctx) }
    val seen = remember { mutableSetOf<String>() }
    val scores = remember { mutableStateMapOf<String, Int>().apply { cfg.players.forEach { put(it, 0) } } }
    val rot = remember { Animatable(0f) }
    val pair = cfg.players.size == 2

    var phase by remember { mutableStateOf(Phase.IDLE) }
    var current by remember { mutableIntStateOf(0) }
    var isTruth by remember { mutableStateOf(true) }
    var card by remember { mutableStateOf("") }
    var cardCat by remember { mutableStateOf<String?>(null) }
    var secs by remember { mutableIntStateOf(60) }
    var showScores by remember { mutableStateOf(false) }

    // A single level keeps its colours; Mix shifts to each card's level
    LaunchedEffect(phase, cardCat) {
        onTier(if (cfg.level == MIX) (if (phase == Phase.CARD) cardCat else null) else cfg.level)
    }

    // one click each time the bottle passes a player
    LaunchedEffect(phase) {
        if (phase == Phase.SPINNING) {
            val seg = 360f / cfg.players.size
            var last = floor(rot.value / seg).toInt()
            snapshotFlow { rot.value }.collect { v ->
                val k = floor(v / seg).toInt()
                if (k != last) {
                    last = k
                    Audio.tick()
                }
            }
        }
    }

    fun pool(truth: Boolean): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val keys = if (pair) listOf("both", "pair") else listOf("both", "group")
        for (k in keys) {
            val bank = remote[k] ?: continue
            val m = if (truth) bank.truths else bank.dares
            for (c in cfg.cats) m[c].orEmpty().forEach { out.add(c to it) }
        }
        if ("Custom" in cfg.cats) {
            (if (truth) cfg.customTruths else cfg.customDares).forEach { out.add("Custom" to it) }
        }
        return out
    }

    fun draw(truth: Boolean): Pair<String, String> {
        val fresh = pool(truth).filter { it.second !in seen }
        if (fresh.isNotEmpty() && Random.nextInt(100) < 70) {
            val c = fresh.random()
            seen.add(c.second)
            return c
        }
        val genCats = cfg.cats.filter { it != "Custom" }
        if (genCats.isNotEmpty()) {
            repeat(40) {
                val cat = genCats.random()
                val text = if (truth) Gen.truth(cat, pair) else Gen.dare(cat, pair)
                if (text.isNotEmpty() && text !in seen) {
                    seen.add(text)
                    return cat to text
                }
            }
        }
        if (fresh.isNotEmpty()) {
            val c = fresh.random()
            seen.add(c.second)
            return c
        }
        seen.clear()
        val all = pool(truth)
        return if (all.isEmpty()) {
            "Custom" to "No cards here yet. Add your own in Settings!"
        } else {
            all.random()
        }
    }

    fun spin() {
        if (phase != Phase.IDLE) return
        val n = cfg.players.size
        val next = Random.nextInt(n)
        val base = rot.value
        val target = next * 360f / n
        val delta = (((target - base) % 360f) + 360f) % 360f
        val end = base + 5 * 360f + delta
        phase = Phase.SPINNING
        Audio.whoosh()
        scope.launch {
            rot.animateTo(end, tween(4200, easing = CubicBezierEasing(0.12f, 0.6f, 0.18f, 1f)))
            current = next
            phase = Phase.PICKED
            Audio.thud()
        }
    }

    fun choose(truth: Boolean) {
        val (cat, text) = draw(truth)
        isTruth = truth
        card = text
        cardCat = cat
        phase = Phase.CARD
        Audio.chime()
    }

    fun finish(done: Boolean) {
        if (done) {
            val name = cfg.players[current]
            scores[name] = (scores[name] ?: 0) + (if (isTruth) 1 else 2)
            Audio.done()
        } else {
            Audio.tap()
        }
        phase = Phase.IDLE
    }

    LaunchedEffect(phase, card) {
        if (phase == Phase.CARD && !isTruth) {
            secs = 60
            while (secs > 0) {
                delay(1000)
                secs--
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cfg.players.forEach { p ->
                    AssistChip(onClick = {}, label = { Text("$p: ${scores[p] ?: 0}") })
                }
            }
            TextButton(onClick = { showScores = true }) { Text("End") }
        }

        TableScene(
            names = cfg.players,
            current = current,
            highlight = phase == Phase.PICKED || phase == Phase.CARD,
            rotation = { rot.value },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )

        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 5 }) togetherWith fadeOut(tween(150))
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            label = "panel"
        ) { ph ->
            val name = cfg.players[current]
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when (ph) {
                    Phase.IDLE -> Button(onClick = { spin() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Spin the bottle", modifier = Modifier.padding(8.dp))
                    }
                    Phase.SPINNING -> Text("Spinning...", fontSize = 18.sp)
                    Phase.PICKED -> {
                        Text("$name, truth or dare?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FilledTonalButton(onClick = { choose(true) }, modifier = Modifier.weight(1f)) {
                                Text("Truth (+1)", modifier = Modifier.padding(6.dp))
                            }
                            Button(onClick = { choose(false) }, modifier = Modifier.weight(1f)) {
                                Text("Dare (+2)", modifier = Modifier.padding(6.dp))
                            }
                        }
                    }
                    Phase.CARD -> {
                        Text(
                            "$name  ·  ${if (isTruth) "TRUTH" else "DARE"}  ·  ${cardCat.orEmpty()}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(8.dp))
                        AnimatedContent(
                            targetState = card,
                            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                            label = "cardText"
                        ) { t ->
                            Text(t, textAlign = TextAlign.Center, fontSize = 20.sp)
                        }
                        if (!isTruth) {
                            Spacer(Modifier.height(8.dp))
                            Text("0:${secs.toString().padStart(2, '0')}", fontSize = 22.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { choose(isTruth) }, modifier = Modifier.weight(1f)) { Text("Swap") }
                            OutlinedButton(onClick = { finish(false) }, modifier = Modifier.weight(1f)) { Text("Skip") }
                            Button(onClick = { finish(true) }, modifier = Modifier.weight(1f)) { Text("Done") }
                        }
                    }
                }
            }
        }
    }

    if (showScores) {
        val sorted = scores.entries.sortedByDescending { it.value }
        AlertDialog(
            onDismissRequest = { showScores = false },
            title = { Text("Scoreboard") },
            text = {
                Column {
                    sorted.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(e.key)
                            Text("${e.value}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onExit) { Text("Finish game") } },
            dismissButton = { TextButton(onClick = { showScores = false }) { Text("Keep playing") } }
        )
    }
}
