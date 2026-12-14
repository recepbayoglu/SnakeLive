package com.snakelive.tiktok

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snakelive.tiktok.game.*
import com.snakelive.tiktok.tiktok.LiveEvent
import com.snakelive.tiktok.tiktok.TikTokBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val PREFS = "snake_live"
private const val KEY_URL = "tikfinity_url"

private val BgColor = Color(0xFF0F172A)
private val GridColor = Color(0xFF1E293B)
private val HeadColor = Color(0xFF22C55E)
private val FoodColor = Color(0xFFEF4444)
private val BodyTail = Color(0xFF14532D)
private val BodyNeck = Color(0xFF4ADE80)
private val TextColor = Color(0xFFE2E8F0)

class MainActivity : ComponentActivity() {
    private lateinit var bridge: TikTokBridge

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // yayın boyunca ekran açık kalsın
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        bridge = TikTokBridge(prefs.getString(KEY_URL, DEFAULT_TIKFINITY_URL) ?: DEFAULT_TIKFINITY_URL)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { SnakeApp(bridge, prefs) } }
    }

    override fun onStart() { super.onStart(); bridge.start() }
    override fun onStop() { super.onStop(); bridge.stop() }
}

@Composable
fun SnakeApp(bridge: TikTokBridge, prefs: SharedPreferences) {
    // Rotalar açılışta BİR KEZ, arka plan iş parçacığında üretilir.
    val routes by produceState<List<Route>?>(initialValue = null) {
        value = withContext(Dispatchers.Default) { RouteGenerator.generateRoutes() }
    }
    Box(
        Modifier.fillMaxSize().background(BgColor).padding(12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val r = routes
        if (r == null) Text("Rotalar hazırlanıyor…", color = TextColor, modifier = Modifier.padding(top = 80.dp))
        else GameScreen(r, bridge, prefs)
    }
}

private class Sparkle(val x: Float, val y: Float, val born: Long)

@Composable
private fun GameScreen(routes: List<Route>, bridge: TikTokBridge, prefs: SharedPreferences) {
    val game = remember(routes) { SnakeGame(routes) }
    val speed = remember { SpeedController() }
    val connected by bridge.connected.collectAsState()
    var banner by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    val sparkles = remember { mutableStateListOf<Sparkle>() }
    // Tek kare saati: yem nabzı ve parıltılar için (ms)
    val now by produceState(0L) { while (true) withFrameNanos { value = it / 1_000_000L } }

    LaunchedEffect(bridge) {
        bridge.events.collect { ev ->
            when (ev) {
                LiveEvent.Gift -> speed.onGift()
                LiveEvent.Like -> {
                    sparkles.removeAll { now - it.born > 900L }
                    if (sparkles.size < 60) repeat(6) { sparkles.add(Sparkle(Random.nextFloat(), Random.nextFloat(), now)) }
                }
                is LiveEvent.Comment -> speed.onComment(ev.text)
            }
        }
    }
    LaunchedEffect(game) {
        while (true) {
            if (game.step() == StepResult.ROUND_COMPLETE) {
                banner = true
                delay(ROUND_BANNER_MS)
                banner = false
                game.startNewRound()
            } else {
                delay(speed.stepDelayMs())
            }
        }
    }

    val snap = game.snapshot
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SKOR: ${snap.score}", color = TextColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("TUR: ${snap.round}", color = TextColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val cell = size.width / BOARD_SIZE
                val s = game.snapshot
                // grid
                for (i in 0..BOARD_SIZE) {
                    drawLine(GridColor, Offset(i * cell, 0f), Offset(i * cell, size.height), 1.dp.toPx())
                    drawLine(GridColor, Offset(0f, i * cell), Offset(size.width, i * cell), 1.dp.toPx())
                }
                // yem (nabız 0.9–1.1)
                if (s.food >= 0) {
                    val pulse = 1f + 0.1f * sin((now % 800L) / 800f * 2f * PI.toFloat())
                    val d = cell * 0.7f * pulse
                    val cx = (s.food % BOARD_SIZE + 0.5f) * cell
                    val cy = (s.food / BOARD_SIZE + 0.5f) * cell
                    drawRoundRect(FoodColor, Offset(cx - d / 2, cy - d / 2), Size(d, d), CornerRadius(d / 2))
                }
                // yılan: kuyruk -> baş
                val pad = cell * 0.07f
                val last = s.snake.size - 1
                s.snake.forEachIndexed { i, c ->
                    val color = if (i == last) HeadColor else lerp(BodyTail, BodyNeck, i / last.coerceAtLeast(1).toFloat())
                    drawRoundRect(
                        color,
                        Offset((c % BOARD_SIZE) * cell + pad, (c / BOARD_SIZE) * cell + pad),
                        Size(cell - 2 * pad, cell - 2 * pad),
                        CornerRadius(cell * 0.28f)
                    )
                }
                // parıltılar (beğeni)
                for (sp in sparkles) {
                    val age = now - sp.born
                    if (age in 0..900) {
                        val a = 1f - age / 900f
                        val c = Color(1f, 0.92f, 0.45f, a)
                        val px = sp.x * size.width
                        val py = sp.y * size.height - age * 0.03f
                        val r = cell * 0.18f
                        drawLine(c, Offset(px - r, py), Offset(px + r, py), 2.dp.toPx())
                        drawLine(c, Offset(px, py - r), Offset(px, py + r), 2.dp.toPx())
                        drawCircle(c, r * 0.35f, Offset(px, py))
                    }
                }
            }
            if (banner) {
                Text(
                    "TUR TAMAMLANDI", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.background(Color(0xCC0F172A)).padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hız: ${speed.label}", color = TextColor, fontSize = 18.sp)
            Row(Modifier.clickable { showDialog = true }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(if (connected) HeadColor else FoodColor, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(if (connected) "TikFinity bağlı" else "bağlantı yok", color = TextColor, fontSize = 14.sp)
            }
        }
    }

    if (showDialog) {
        var urlText by remember { mutableStateOf(bridge.url) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("TikFinity adresi") },
            text = {
                OutlinedTextField(urlText, { urlText = it }, singleLine = true,
                    label = { Text("ws://PC-IP:21213/") })
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putString(KEY_URL, urlText.trim()).apply()
                    bridge.reconnect(urlText)
                    showDialog = false
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("İptal") } }
        )
    }
}
