package com.snakelive.tiktok.game

// ---- Ayarlanabilir sabitler ----
/** Tahta kenarı (hücre). ÇİFT sayı olmalı. Büyütürsen kareler küçülür (ör. 24), tahta ekran boyutu aynı kalır. */
const val BOARD_SIZE = 20
/** Normal adım süresi (ms). */
const val SPEED_MS = 80L
/** Açılışta üretilecek rota sayısı. */
const val ROUTE_COUNT = 200
/** İlk yemin rota üzerindeki indeksi. */
const val FOOD_START_INDEX = 15
/** Yemler arası tercih edilen adım aralığı (±%50 pencere içinde kaydırılır). */
const val FOOD_INTERVAL = 25
const val START_LENGTH = 3
const val POINTS_PER_FOOD = 10

// ---- Canlı yayın etkileri ----
const val GIFT_BOOST_MS = 3000L
const val GIFT_SPEED_FACTOR = 1.5
const val MIN_STEP_MS = 30L
const val ROUND_BANNER_MS = 1000L
const val DEFAULT_TIKFINITY_URL = "ws://127.0.0.1:21213/"

// ---- Hediye yemleri (TikTok'tan gelen hediyeler tahtaya düşer) ----
/** Tahtada aynı anda bulunabilecek en fazla hediye yemi. */
const val MAX_GIFT_ITEMS = 8
/** Hediye, yılanın başının en fazla kaç adım ilerisine düşer. */
const val GIFT_MAX_AHEAD = 60
/** Hediye yemi yenince taban puan (+ elmas değeri). Yılan UZAMAZ, rota bozulmaz. */
const val GIFT_BONUS_POINTS = 50
