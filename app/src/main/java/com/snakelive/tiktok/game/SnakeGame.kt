package com.snakelive.tiktok.game

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlin.random.Random

enum class StepResult { MOVED, ROUND_COMPLETE }

/** TikTok'tan gelen hediyenin tahtadaki yem hali. */
class GiftItem(val cell: Int, val type: Int, val nick: String, val bonus: Int)

/** Çizim için değişmez görüntü. snake: kuyruktan başa doğru hücre indeksleri. food: -1 = yok. */
class GameSnapshot(
    val snake: IntArray,
    val food: Int,
    val foodIndex: Int,
    val gifts: List<GiftItem>,
    val score: Int,
    val round: Int
)

/** Rotayı adım adım izleyen oyun. Karar/arama yok; yılan yalnızca rotadaki sıradaki hücreye gider. */
class SnakeGame(
    routeList: List<Route>,
    private val size: Int = BOARD_SIZE,
    private val rng: Random = Random.Default
) {
    private val routes = routeList.ifEmpty { listOf(RouteGenerator.defaultRoute(size)) }
    private val body = ArrayDeque<Int>()
    private val gifts = ArrayList<GiftItem>()
    private var route: Route = routes[0]
    private var stepIdx = 0
    private var foodK = 0
    private var score = 0
    private var round = 1

    /** Son adımda yenen normal yemin hücresi (-1 = yok) ve yenen hediye yemleri. UI efekt için okur. */
    var lastEatenFood = -1
        private set
    var lastEatenGifts: List<GiftItem> = emptyList()
        private set

    var snapshot by mutableStateOf(GameSnapshot(IntArray(0), -1, 0, emptyList(), 0, 1))
        private set

    init { beginRound() }

    fun startNewRound() {
        round++
        beginRound()
    }

    private fun beginRound() {
        route = routes[rng.nextInt(routes.size)]
        val n = route.cells.size
        body.clear()                                         // eski geçici veriler temizlenir
        gifts.clear()
        for (i in START_LENGTH - 1 downTo 0) body.addLast(route.cells[(n - i) % n])
        stepIdx = 0
        foodK = 0
        lastEatenFood = -1
        lastEatenGifts = emptyList()
        publish()
    }

    fun step(): StepResult {
        lastEatenFood = -1
        lastEatenGifts = emptyList()
        if (foodK >= route.foodSteps.size) return StepResult.ROUND_COMPLETE
        val n = route.cells.size
        stepIdx++
        val next = route.cells[stepIdx % n]
        val eats = stepIdx == route.foodSteps[foodK]
        if (!eats) body.removeFirst()
        body.addLast(next)
        if (eats) { foodK++; score += POINTS_PER_FOOD; lastEatenFood = next }
        if (gifts.isNotEmpty()) {
            // Baş bir hediye yemine geldiyse yer (puan verir, yılan UZAMAZ -> rota planı bozulmaz)
            val eaten = gifts.filter { it.cell == next }
            if (eaten.isNotEmpty()) {
                gifts.removeAll(eaten)
                for (g in eaten) score += g.bonus
                lastEatenGifts = eaten
            }
        }
        publish()
        return if (foodK >= route.foodSteps.size) StepResult.ROUND_COMPLETE else StepResult.MOVED
    }

    /**
     * Canlı yayında hediye gelince çağrılır. Hediye, yılanın başının [3..GIFT_MAX_AHEAD] adım ilerisindeki
     * (gövdeyle çakışmayan, rota üzerindeki) boş bir hücreye düşer. Yılan rotasından sapmaz;
     * oraya vardığında hediyeyi yer. Yer yoksa false döner.
     */
    fun spawnGift(type: Int, nick: String, bonus: Int): Boolean {
        if (gifts.size >= MAX_GIFT_ITEMS) return false
        if (foodK >= route.foodSteps.size) return false      // tur bitti
        val n = route.cells.size
        val maxGap = n - body.size                           // başın önündeki boş hücre sayısı
        if (maxGap < 2) return false
        val lo = minOf(3, maxGap)
        val hi = minOf(GIFT_MAX_AHEAD, maxGap)
        val reserved = HashSet<Int>()
        for (g in gifts) reserved.add(g.cell)
        for (k in foodK until minOf(foodK + 3, route.foodSteps.size)) {
            reserved.add(route.cells[route.foodSteps[k] % n])
        }
        repeat(16) {
            val gap = lo + rng.nextInt(hi - lo + 1)
            val cell = route.cells[(stepIdx + gap) % n]
            if (cell !in reserved) {
                gifts.add(GiftItem(cell, type, nick, bonus))
                publish()
                return true
            }
        }
        return false
    }

    private fun publish() {
        val hasFood = foodK < route.foodSteps.size
        val food = if (hasFood) route.cells[route.foodSteps[foodK] % route.cells.size] else -1
        snapshot = GameSnapshot(body.toIntArray(), food, foodK, gifts.toList(), score, round)
    }
}

/** Hız çarpanı: yorum ("hızlan"/"yavaşla"/"normal") kalıcı, hediye 3 sn geçici. Rotaya dokunmaz. */
class SpeedController(private val clock: () -> Long = { SystemClock.elapsedRealtime() }) {
    private var manualFactor = 1.0
    private var giftUntil = 0L

    var label by mutableStateOf("Normal")
        private set

    fun onGift() { giftUntil = clock() + GIFT_BOOST_MS }

    fun onComment(text: String) {
        val t = text.lowercase(Locale.forLanguageTag("tr"))
        when {
            "hızlan" in t || "hizlan" in t -> manualFactor = 1.5
            "yavaşla" in t || "yavasla" in t -> manualFactor = 0.75
            "normal" in t -> manualFactor = 1.0
        }
    }

    /** Bir sonraki adım için bekleme süresi (ms); göstergeyi de günceller. */
    fun stepDelayMs(): Long {
        val f = manualFactor * (if (clock() < giftUntil) GIFT_SPEED_FACTOR else 1.0)
        label = when {
            f > 1.05 -> "Hızlı"
            f < 0.95 -> "Yavaş"
            else -> "Normal"
        }
        return (SPEED_MS / f).toLong().coerceAtLeast(MIN_STEP_MS)
    }
}
