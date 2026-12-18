package com.snakelive.tiktok

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snakelive.tiktok.game.*
import com.snakelive.tiktok.tiktok.LiveEvent
import com.snakelive.tiktok.tiktok.TikTokBridge
import com.snakelive.tiktok.ui.GIFT_TYPE_COUNT
import com.snakelive.tiktok.ui.drawGiftIcon
import com.snakelive.tiktok.ui.giftTypeFromName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val PREFS = "snake_live"
private const val KEY_URL = "tikfinity_url"

// Neon palet
private val ScreenBg = Color(0xFF050816)
private val BoardBg = Color(0xFF0A1030)
private val GridColor = Color(0xFF16205A)
private val Cyan = Color(0xFF00F0FF)
private val Pink = Color(0xFFFF2E93)
private val Yellow = Color(0xFFFFE600)
private val Orange = Color(0xFFFF7A00)
private val Lime = Color(0xFF39FF14)
private val Danger = Color(0xFFFF3B3B)
private val TextColor = Color(0xFFF1F5FF)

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
        Modifier.fillMaxSize().background(ScreenBg).padding(12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val r = routes
        if (r == null) Text("Rotalar hazırlanıyor…", color = Cyan, fontSize = 18.sp, modifier = Modifier.padding(top = 80.dp))
        else GameScreen(r, bridge, prefs)
    }
}

/** kind 0 = beğeni parıltısı, kind 1 = yem/hediye yeme patlaması. x,y tahtanın 0..1 oranı. */
private class Fx(val x: Float, val y: Float, val born: Long, val kind: Int, val hue: Float)

/** Arka plana serpiştirilmiş soluk hediye resimleri. */
private class Decor(val x: Float, val y: Float, val type: Int)

private fun buildDecor(round: Int): List<Decor> {
    val rng = Random(round * 7919L + 17L)
    val block = 5
    val blocks = (BOARD_SIZE + block - 1) / block
    val out = ArrayList<Decor>()
    for (by in 0 until blocks) for (bx in 0 until blocks) {
        if (rng.nextFloat() > 0.8f) continue
        val cx = (bx * block + 1.5f + rng.nextFloat() * 2f).coerceAtMost(BOARD_SIZE - 1.5f)
        val cy = (by * block + 1.5f + rng.nextFloat() * 2f).coerceAtMost(BOARD_SIZE - 1.5f)
        out.add(Decor(cx / BOARD_SIZE, cy / BOARD_SIZE, rng.nextInt(GIFT_TYPE_COUNT)))
    }
    return out
}

private val TEST_GIFTS = listOf("Rose", "Heart", "Diamond", "Crown", "Star", "Ice Cream", "Balloon", "Gift")

@Composable
private fun GameScreen(routes: List<Route>, bridge: TikTokBridge, prefs: SharedPreferences) {
    val game = remember(routes) { SnakeGame(routes) }
    val speed = remember { SpeedController() }
    val connected by bridge.connected.collectAsState()
    var banner by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var giftBanner by remember { mutableStateOf<String?>(null) }
    var giftSeq by remember { mutableIntStateOf(0) }
    val fx = remember { mutableStateListOf<Fx>() }
    val textMeasurer = rememberTextMeasurer()
    // Tek kare saati (ms): yem nabzı, gökkuşağı ve efektler için. Sadece çizim aşamasında okunur.
    val now by produceState(0L) { while (true) withFrameNanos { value = it / 1_000_000L } }

    fun addBurst(cell: Int, hue: Float) {
        fx.removeAll { now - it.born > 900L }
        if (fx.size < 80) {
            fx.add(Fx((cell % BOARD_SIZE + 0.5f) / BOARD_SIZE, (cell / BOARD_SIZE + 0.5f) / BOARD_SIZE, now, 1, hue))
        }
    }

    fun onGiftReceived(name: String, nick: String, diamonds: Int) {
        val who = nick.ifBlank { "Anonim" }
        game.spawnGift(giftTypeFromName(name), who, GIFT_BONUS_POINTS + diamonds)
        speed.onGift()
        giftBanner = "🎁 $who: ${name.ifBlank { "Hediye" }}"
        giftSeq++
    }

    LaunchedEffect(bridge) {
        bridge.events.collect { ev ->
            when (ev) {
                is LiveEvent.Gift -> onGiftReceived(ev.giftName, ev.nickname, ev.diamonds)
                LiveEvent.Like -> {
                    fx.removeAll { now - it.born > 900L }
                    if (fx.size < 60) repeat(6) { fx.add(Fx(Random.nextFloat(), Random.nextFloat(), now, 0, 0f)) }
                }
                is LiveEvent.Comment -> speed.onComment(ev.text)
            }
        }
    }
    LaunchedEffect(giftSeq) {
        if (giftSeq > 0) {
            delay(2500)
            giftBanner = null
        }
    }
    LaunchedEffect(game) {
        while (true) {
            val result = game.step()
            if (game.lastEatenFood >= 0) addBurst(game.lastEatenFood, Random.nextFloat() * 360f)
            for (g in game.lastEatenGifts) { addBurst(g.cell, 50f); addBurst(g.cell, 190f) }
            if (result == StepResult.ROUND_COMPLETE) {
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
    val decor = remember(snap.round) { buildDecor(snap.round) }
    val total = BOARD_SIZE * BOARD_SIZE

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SKOR: ${snap.score}", color = Cyan, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("TUR: ${snap.round}", color = Pink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        // Hediye bildirimi (yer sabit kalsın diye sabit yükseklikli kutu)
        Box(Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.Center) {
            giftBanner?.let {
                Text(
                    it, color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.background(Yellow, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 3.dp)
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(BoardBg, RoundedCornerShape(14.dp))
                .border(3.dp, Brush.linearGradient(listOf(Pink, Cyan)), RoundedCornerShape(14.dp))
                // Uzun basış = test hediyesi (canlı yayın olmadan denemek için)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onGiftReceived(TEST_GIFTS.random(), "Test", 5) })
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                val n = BOARD_SIZE
                val cell = size.width / n
                val s = game.snapshot
                fun center(c: Int) = Offset((c % n + 0.5f) * cell, (c / n + 0.5f) * cell)

                // 1) ızgara
                val gw = 1.dp.toPx() * 0.6f
                for (i in 0..n) {
                    drawLine(GridColor, Offset(i * cell, 0f), Offset(i * cell, size.height), gw)
                    drawLine(GridColor, Offset(0f, i * cell), Offset(size.width, i * cell), gw)
                }
                // 2) dekor: soluk hediye resimleri (yılanın ve yemlerin ARKASINDA)
                for (d in decor) {
                    drawGiftIcon(d.type, Offset(d.x * size.width, d.y * size.height), cell * 3.4f, 0.22f)
                }
                // 3) TikTok hediye yemleri (altın halka + zıplama + gönderen adı)
                for (g in s.gifts) {
                    val bounce = sin((now % 900L) / 900f * 2f * PI.toFloat()) * cell * 0.18f
                    val c = center(g.cell) + Offset(0f, bounce)
                    drawCircle(Yellow.copy(alpha = 0.22f), cell * 1.7f, c)
                    drawCircle(Yellow.copy(alpha = 0.9f), cell * 1.35f, c, style = Stroke(cell * 0.1f))
                    drawGiftIcon(g.type, c, cell * 2.5f)
                }
                // 4) normal yem: hediye simgesi + nabız
                if (s.food >= 0) {
                    val pulse = 1f + 0.1f * sin((now % 800L) / 800f * 2f * PI.toFloat())
                    val type = (s.round * 3 + s.foodIndex * 5) % GIFT_TYPE_COUNT
                    val c = center(s.food)
                    drawCircle(Color.hsv((type * 45f) % 360f, 0.8f, 1f, 0.35f), cell * 1.0f * pulse, c)
                    drawGiftIcon(type, c, cell * 1.8f * pulse)
                }
                // 5) yılan: gökkuşağı neon gövde (ince) + belirgin baş
                val snake = s.snake
                if (snake.size >= 2) {
                    val last = snake.size - 1
                    for (i in 0 until last) {
                        val t = i / last.toFloat()
                        val hue = (now * 0.08f + i * 3.5f) % 360f
                        drawLine(Color.hsv(hue, 0.9f, 1f, 0.22f), center(snake[i]), center(snake[i + 1]),
                            cell * (0.34f + 0.2f * t) * 1.9f, StrokeCap.Round)
                    }
                    for (i in 0 until last) {
                        val t = i / last.toFloat()
                        val hue = (now * 0.08f + i * 3.5f) % 360f
                        drawLine(Color.hsv(hue, 0.85f, 1f), center(snake[i]), center(snake[i + 1]),
                            cell * (0.34f + 0.2f * t), StrokeCap.Round)
                    }
                    // baş
                    val hc = center(snake[last])
                    val dx = ((snake[last] % n) - (snake[last - 1] % n)).toFloat().coerceIn(-1f, 1f)
                    val dy = ((snake[last] / n) - (snake[last - 1] / n)).toFloat().coerceIn(-1f, 1f)
                    val r = cell * 0.66f
                    if ((now / 250L) % 2L == 0L) { // dil
                        val a = hc + Offset(dx * r * 0.9f, dy * r * 0.9f)
                        val b = hc + Offset(dx * r * 1.8f, dy * r * 1.8f)
                        drawLine(Danger, a, b, cell * 0.12f, StrokeCap.Round)
                        drawLine(Danger, b, b + Offset((dx + -dy) * r * 0.3f, (dy + dx) * r * 0.3f), cell * 0.1f, StrokeCap.Round)
                        drawLine(Danger, b, b + Offset((dx - -dy) * r * 0.3f, (dy - dx) * r * 0.3f), cell * 0.1f, StrokeCap.Round)
                    }
                    drawCircle(Yellow.copy(alpha = 0.3f), r * 1.6f, hc)
                    drawCircle(Yellow, r, hc)
                    drawCircle(Orange, r, hc, style = Stroke(cell * 0.14f))
                    val px = -dy
                    val py = dx
                    for (side in listOf(-1f, 1f)) {
                        val e = hc + Offset(dx * r * 0.25f + px * side * r * 0.48f, dy * r * 0.25f + py * side * r * 0.48f)
                        drawCircle(Color.White, r * 0.32f, e)
                        drawCircle(Color.Black, r * 0.16f, e + Offset(dx * r * 0.1f, dy * r * 0.1f))
                    }
                }
                // 6) efektler
                for (f in fx) {
                    val age = now - f.born
                    if (age !in 0L..900L) continue
                    val p = age / 900f
                    if (f.kind == 0) {
                        val c = Color(1f, 0.92f, 0.45f, 1f - p)
                        val px = f.x * size.width
                        val py = f.y * size.height - age * 0.03f
                        val rr = cell * 0.4f
                        drawLine(c, Offset(px - rr, py), Offset(px + rr, py), 2.dp.toPx())
                        drawLine(c, Offset(px, py - rr), Offset(px, py + rr), 2.dp.toPx())
                        drawCircle(c, rr * 0.35f, Offset(px, py))
                    } else {
                        val c0 = Offset(f.x * size.width, f.y * size.height)
                        for (j in 0 until 10) {
                            val a = j * 2f * PI.toFloat() / 10f
                            val d0 = cell * (0.5f + 1.6f * p)
                            val d1 = d0 + cell * 0.8f * (1f - p)
                            val col = Color.hsv((f.hue + j * 36f) % 360f, 0.9f, 1f, 1f - p)
                            drawLine(col,
                                c0 + Offset(kotlin.math.cos(a) * d0, sin(a) * d0),
                                c0 + Offset(kotlin.math.cos(a) * d1, sin(a) * d1),
                                cell * 0.16f, StrokeCap.Round)
                        }
                    }
                }
                // 7) hediye gönderen adı (en üstte)
                val labelStyle = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                for (g in s.gifts) {
                    val layout = textMeasurer.measure(g.nick.take(12), labelStyle)
                    val w = layout.size.width.toFloat()
                    val h = layout.size.height.toFloat()
                    val c = center(g.cell)
                    val tx = (c.x - w / 2f).coerceIn(2f, (size.width - w - 2f).coerceAtLeast(2f))
                    val ty = (c.y - cell * 2.2f - h).coerceAtLeast(2f)
                    drawRoundRect(Color(0xCC000000), Offset(tx - 4f, ty - 2f), Size(w + 8f, h + 4f), CornerRadius(8f))
                    drawText(layout, topLeft = Offset(tx, ty))
                }
            }
            if (banner) {
                Text(
                    "TUR TAMAMLANDI", color = Lime, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.background(Color(0xDD050816), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
        // Tur ilerlemesi
        LinearProgressIndicator(
            progress = { snap.snake.size / total.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp),
            color = Lime,
            trackColor = GridColor
        )
        Text("Uzunluk: ${snap.snake.size}/$total", color = TextColor, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hız: ${speed.label}", color = Yellow, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.clickable { showDialog = true }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(if (connected) Lime else Danger, CircleShape))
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
