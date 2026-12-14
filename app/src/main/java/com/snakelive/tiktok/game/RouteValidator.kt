package com.snakelive.tiktok.game

import kotlin.math.abs

/** Rotaları, oyunun kendisiyle aynı kurallarla simüle edip güvenli olduklarını garanti eder. */
object RouteValidator {

    fun validateRoute(route: Route, size: Int = BOARD_SIZE): Boolean {
        val n = size * size
        val cells = route.cells
        val foods = route.foodSteps
        if (cells.size != n || foods.isEmpty()) return false

        // Her hücre tam bir kez, hepsi tahta içinde
        val seen = BooleanArray(n)
        for (c in cells) {
            if (c !in 0 until n || seen[c]) return false
            seen[c] = true
        }
        // Ardışık hücreler komşu olmalı (son -> ilk dahil)
        for (i in 0 until n) {
            val a = cells[i]
            val b = cells[(i + 1) % n]
            if (abs(a % size - b % size) + abs(a / size - b / size) != 1) return false
        }
        // Yem adımları artan olmalı
        for (k in 1 until foods.size) if (foods[k] <= foods[k - 1]) return false

        // Tam simülasyon
        val body = ArrayDeque<Int>()
        val occ = BooleanArray(n)
        for (i in START_LENGTH - 1 downTo 0) {
            val c = cells[(n - i) % n]
            body.addLast(c); occ[c] = true
        }
        var k = 0
        if (occ[cells[foods[0] % n]]) return false           // yem gövde üstünde doğmamalı
        var s = 0
        while (k < foods.size) {
            s++
            val next = cells[s % n]
            val eats = s == foods[k]
            if (!eats) occ[body.removeFirst()] = false       // kuyruk çekilir
            if (occ[next]) return false                      // gövdeye çarpma
            body.addLast(next); occ[next] = true
            if (eats) {
                k++
                if (k < foods.size && occ[cells[foods[k] % n]]) return false
            }
        }
        return body.size == n                                 // tahta tamamen dolmalı
    }
}
