package com.snakelive.tiktok.game

import kotlin.random.Random

/**
 * Bir rota = tahtadaki 144 hücrenin kapalı Hamilton halkası sırası (hücre = y*size + x)
 * + önceden hesaplanmış yem adımları (başın o yemi yiyeceği mutlak adım numarası).
 */
class Route(val cells: IntArray, val foodSteps: IntArray)

/**
 * Tüm üretim uygulama açılışında BİR KEZ yapılır. Çalışma zamanında arama/AI yoktur.
 *
 * Çeşitlilik yöntemi: (size/2)x(size/2) iri ızgarada rastgele bir kapsayan ağaç (spanning tree)
 * seçilir ve ağacın etrafı dolaşılarak size x size ızgarada Hamilton halkası elde edilir.
 * Her ağaç farklı, kıvrımlı bir halka verir; halka her hücreyi tam bir kez gezdiği için
 * yılan gövdesi ne kadar uzarsa uzasın asla kendine çarpmaz.
 */
object RouteGenerator {

    /** Klasik satır-satır (boustrophedon) Hamilton halkası. Yedek rota olarak kullanılır. */
    fun buildHamiltonianCycle(size: Int = BOARD_SIZE): IntArray {
        require(size >= 2 && size % 2 == 0) { "size çift olmalı" }
        val out = ArrayList<Int>(size * size)
        for (x in 0 until size) out.add(x)                       // üst satır soldan sağa
        for (y in 1 until size) {                                // kalan satırlar x=1..size-1 yılan gibi
            if (y % 2 == 1) for (x in size - 1 downTo 1) out.add(y * size + x)
            else for (x in 1 until size) out.add(y * size + x)
        }
        for (y in size - 1 downTo 1) out.add(y * size)           // sol sütundan yukarı dönüş
        return out.toIntArray()
    }

    fun defaultRoute(size: Int = BOARD_SIZE): Route {
        val cells = buildHamiltonianCycle(size)
        return Route(cells, buildFoodSchedule(cells, size, Random(1)))
    }

    fun generateRoutes(count: Int = ROUTE_COUNT, size: Int = BOARD_SIZE, seed: Long = 20240607L): List<Route> {
        val rng = Random(seed)
        val routes = ArrayList<Route>(count)
        val seen = HashSet<Int>()
        var attempts = 0
        while (routes.size < count && attempts < count * 20) {
            attempts++
            val cycle = buildTreeCycleOrNull(size, rng) ?: continue
            if (!seen.add(cycle.contentHashCode())) continue     // aynı rotayı tekrar alma
            val cells = rotateAndMaybeReverse(cycle, rng)
            val route = Route(cells, buildFoodSchedule(cells, size, rng))
            if (RouteValidator.validateRoute(route, size)) routes.add(route)
        }
        if (routes.isEmpty()) routes.add(defaultRoute(size))     // hata durumunda varsayılan Hamilton rotası
        return routes
    }

    /**
     * Yem adımlarını önceden belirler. Yem, başın [FOOD_INTERVAL] civarı ilerisine konur;
     * pencere içinde kenar/köşe (dar geçit) hücreleri tercih edilir. Aralık, yem hiçbir zaman
     * yılanın gövdesinin üstüne düşmeyecek şekilde (gap <= n - uzunluk) sınırlanır.
     */
    fun buildFoodSchedule(cells: IntArray, size: Int, rng: Random): IntArray {
        val n = cells.size
        val total = n - START_LENGTH
        val steps = IntArray(total)
        var p = 0
        var length = START_LENGTH
        for (k in 0 until total) {
            val maxGap = n - length
            val gap = if (k == 0) minOf(FOOD_START_INDEX, maxGap) else {
                val hi = minOf(maxGap, FOOD_INTERVAL * 3 / 2)
                val lo = minOf(maxOf(1, FOOD_INTERVAL / 2), hi)
                var best = lo
                var bestScore = Int.MIN_VALUE
                for (g in lo..hi) {
                    val c = cells[(p + g) % n]
                    val x = c % size
                    val y = c / size
                    val tight = (if (x == 0 || x == size - 1) 1 else 0) + (if (y == 0 || y == size - 1) 1 else 0)
                    val score = tight * 10 + rng.nextInt(10)
                    if (score > bestScore) { bestScore = score; best = g }
                }
                best
            }
            p += gap
            steps[k] = p
            length++
        }
        return steps
    }

    // ---------------- iç yardımcılar ----------------

    private fun rotateAndMaybeReverse(cycle: IntArray, rng: Random): IntArray {
        val n = cycle.size
        val off = rng.nextInt(n)
        val out = IntArray(n) { cycle[(it + off) % n] }
        if (rng.nextBoolean()) out.reverse()
        return out
    }

    private class Edge(val a: Int, val b: Int, val horizontal: Boolean, val w: Double)

    private fun buildTreeCycleOrNull(size: Int, rng: Random): IntArray? = try {
        buildTreeCycle(size, rng)
    } catch (e: Exception) {
        null
    }

    private fun buildTreeCycle(size: Int, rng: Random): IntArray? {
        require(size >= 2 && size % 2 == 0)
        val c = size / 2
        // 1) Rastgele ağırlıklı Kruskal -> rastgele kapsayan ağaç (yatay/dikey yanlılık = çeşitlilik)
        val hBias = 0.3 + rng.nextDouble() * 1.4
        val edges = ArrayList<Edge>()
        for (cy in 0 until c) for (cx in 0 until c) {
            val a = cy * c + cx
            if (cx < c - 1) edges.add(Edge(a, a + 1, true, rng.nextDouble() * hBias))
            if (cy < c - 1) edges.add(Edge(a, a + c, false, rng.nextDouble()))
        }
        edges.sortBy { it.w }
        val parent = IntArray(c * c) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) { parent[r] = parent[parent[r]]; r = parent[r] }
            return r
        }
        val right = BooleanArray(c * c)
        val down = BooleanArray(c * c)
        for (e in edges) {
            val ra = find(e.a)
            val rb = find(e.b)
            if (ra != rb) {
                parent[ra] = rb
                if (e.horizontal) right[e.a] = true else down[e.a] = true
            }
        }
        fun linked(cx: Int, cy: Int, nx: Int, ny: Int): Boolean {
            if (nx !in 0 until c || ny !in 0 until c) return false
            return when {
                nx == cx + 1 -> right[cy * c + cx]
                nx == cx - 1 -> right[ny * c + nx]
                ny == cy + 1 -> down[cy * c + cx]
                else -> down[ny * c + nx]
            }
        }
        // 2) İnce ızgara kenarı halkada mı?
        fun inCycle(ax: Int, ay: Int, bx: Int, by: Int): Boolean {
            val cax = ax / 2; val cay = ay / 2; val cbx = bx / 2; val cby = by / 2
            return if (cax != cbx || cay != cby) linked(cax, cay, cbx, cby)          // hücreler arası geçiş
            else if (ay == by) !linked(cax, cay, cax, if (ay % 2 == 0) cay - 1 else cay + 1) // hücre içi yatay
            else !linked(cax, cay, if (ax % 2 == 0) cax - 1 else cax + 1, cay)              // hücre içi dikey
        }
        fun neighbors(i: Int): IntArray {
            val x = i % size; val y = i / size
            val r = ArrayList<Int>(2)
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val nx = x + dx; val ny = y + dy
                if (nx in 0 until size && ny in 0 until size && inCycle(x, y, nx, ny)) r.add(ny * size + nx)
            }
            return r.toIntArray()
        }
        // 3) Halkayı dolaş
        val n = size * size
        val out = IntArray(n)
        var cur = 0
        var prev = -1
        var count = 0
        do {
            if (count >= n) return null
            out[count++] = cur
            val nb = neighbors(cur)
            if (nb.size != 2) return null
            val next = if (nb[0] != prev) nb[0] else nb[1]
            prev = cur
            cur = next
        } while (cur != 0)
        return if (count == n) out else null
    }
}
