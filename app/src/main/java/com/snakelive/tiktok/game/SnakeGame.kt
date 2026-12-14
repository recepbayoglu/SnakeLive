package com.snakelive.tiktok.game

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlin.random.Random

enum class StepResult { MOVED, ROUND_COMPLETE }

/** Çizim için değişmez görüntü. snake: kuyruktan başa doğru hücre indeksleri. food: -1 = yok. */
class GameSnapshot(val snake: IntArray, val food: Int, val score: Int, val round: Int)

/** Rotayı adım adım izleyen oyun. Karar/arama yok; yılan yalnızca rotadaki sıradaki hücreye gider. */
class SnakeGame(
    routeList: List<Route>,
    private val size: Int = BOARD_SIZE,
    private val rng: Random = Random.Default
) {
    private val routes = routeList.ifEmpty { listOf(RouteGenerator.defaultRoute(size)) }
    private val body = ArrayDeque<Int>()
    private var route: Route = routes[0]
    private var stepIdx = 0
    private var foodK = 0
    private var score = 0
    private var round = 1

    var snapshot by mutableStateOf(GameSnapshot(IntArray(0), -1, 0, 1))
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
        for (i in START_LENGTH - 1 downTo 0) body.addLast(route.cells[(n - i) % n])
        stepIdx = 0
        foodK = 0
        publish()
    }

    fun step(): StepResult {
        if (foodK >= route.foodSteps.size) return StepResult.ROUND_COMPLETE
        val n = route.cells.size
        stepIdx++
        val next = route.cells[stepIdx % n]
        val eats = stepIdx == route.foodSteps[foodK]
        if (!eats) body.removeFirst()
        body.addLast(next)
        if (eats) { foodK++; score += POINTS_PER_FOOD }
        publish()
        return if (foodK >= route.foodSteps.size) StepResult.ROUND_COMPLETE else StepResult.MOVED
    }

    private fun publish() {
        val food = if (foodK < route.foodSteps.size) route.cells[route.foodSteps[foodK] % route.cells.size] else -1
        snapshot = GameSnapshot(body.toIntArray(), food, score, round)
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
