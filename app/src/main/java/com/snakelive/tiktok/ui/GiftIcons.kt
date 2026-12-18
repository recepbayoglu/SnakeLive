package com.snakelive.tiktok.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Canlı yayın hediyelerinden esinlenen, tamamen kod ile çizilmiş ORİJİNAL simgeler
 * (TikTok'un kendi görselleri kullanılmaz). 0 gül, 1 kalp, 2 elmas, 3 hediye kutusu,
 * 4 taç, 5 yıldız, 6 dondurma, 7 balon.
 */
const val GIFT_TYPE_COUNT = 8

private fun col(v: Long, a: Float) = Color(v).copy(alpha = a)

private fun poly(vararg pts: Float): Path {
    val p = Path()
    p.moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) {
        p.lineTo(pts[i], pts[i + 1])
        i += 2
    }
    p.close()
    return p
}

/** Hediye adından (Rose, Heart, Diamond...) simge türü seçer; bilinmeyen adlar sabit bir türe düşer. */
fun giftTypeFromName(name: String): Int {
    val n = name.lowercase()
    return when {
        n.isBlank() -> 3
        "rose" in n || "gül" in n -> 0
        "heart" in n || "kalp" in n -> 1
        "diamond" in n || "elmas" in n || "gem" in n -> 2
        "crown" in n || "taç" in n -> 4
        "star" in n || "yıldız" in n -> 5
        "ice" in n || "dondurma" in n -> 6
        "balloon" in n || "balon" in n -> 7
        else -> Math.floorMod(n.hashCode(), GIFT_TYPE_COUNT)
    }
}

/** [c] merkez, [s] simgenin yaklaşık kenar uzunluğu. */
fun DrawScope.drawGiftIcon(type: Int, c: Offset, s: Float, alpha: Float = 1f) {
    val x = c.x
    val y = c.y
    when (((type % GIFT_TYPE_COUNT) + GIFT_TYPE_COUNT) % GIFT_TYPE_COUNT) {
        0 -> { // gül
            drawLine(col(0xFF22C55E, alpha), Offset(x, y + s * 0.05f), Offset(x, y + s * 0.45f), s * 0.08f, StrokeCap.Round)
            drawOval(col(0xFF16A34A, alpha), Offset(x + s * 0.02f, y + s * 0.2f), Size(s * 0.22f, s * 0.11f))
            drawCircle(col(0xFFFF5C7A, alpha), s * 0.17f, Offset(x - s * 0.15f, y - s * 0.08f))
            drawCircle(col(0xFFFF5C7A, alpha), s * 0.17f, Offset(x + s * 0.15f, y - s * 0.08f))
            drawCircle(col(0xFFFF2D55, alpha), s * 0.26f, Offset(x, y - s * 0.17f))
            drawCircle(col(0xFFB4102F, alpha), s * 0.1f, Offset(x, y - s * 0.2f))
        }
        1 -> { // kalp
            val pink = col(0xFFFF3D81, alpha)
            drawCircle(pink, s * 0.22f, Offset(x - s * 0.18f, y - s * 0.12f))
            drawCircle(pink, s * 0.22f, Offset(x + s * 0.18f, y - s * 0.12f))
            drawPath(poly(x - s * 0.39f, y - s * 0.03f, x, y + s * 0.4f, x + s * 0.39f, y - s * 0.03f), pink)
            drawCircle(col(0xFFFFFFFF, alpha * 0.7f), s * 0.05f, Offset(x - s * 0.24f, y - s * 0.19f))
        }
        2 -> { // elmas
            drawPath(poly(x - s * 0.4f, y - s * 0.12f, x - s * 0.22f, y - s * 0.38f, x + s * 0.22f, y - s * 0.38f,
                x + s * 0.4f, y - s * 0.12f, x, y + s * 0.4f), col(0xFF2DE2FF, alpha))
            drawPath(poly(x - s * 0.4f, y - s * 0.12f, x - s * 0.22f, y - s * 0.38f, x + s * 0.22f, y - s * 0.38f,
                x + s * 0.4f, y - s * 0.12f), col(0xFF9FF4FF, alpha))
            drawLine(col(0xFFFFFFFF, alpha * 0.8f), Offset(x - s * 0.4f, y - s * 0.12f), Offset(x + s * 0.4f, y - s * 0.12f), s * 0.03f)
            drawLine(col(0xFFFFFFFF, alpha * 0.8f), Offset(x - s * 0.12f, y - s * 0.12f), Offset(x, y + s * 0.4f), s * 0.03f)
            drawLine(col(0xFFFFFFFF, alpha * 0.8f), Offset(x + s * 0.12f, y - s * 0.12f), Offset(x, y + s * 0.4f), s * 0.03f)
        }
        3 -> { // hediye kutusu
            drawRoundRect(col(0xFFFF2E93, alpha), Offset(x - s * 0.32f, y - s * 0.05f), Size(s * 0.64f, s * 0.42f), CornerRadius(s * 0.05f))
            drawRoundRect(col(0xFFFF63B6, alpha), Offset(x - s * 0.38f, y - s * 0.2f), Size(s * 0.76f, s * 0.18f), CornerRadius(s * 0.04f))
            drawRect(col(0xFFFFD60A, alpha), Offset(x - s * 0.06f, y - s * 0.2f), Size(s * 0.12f, s * 0.57f))
            drawCircle(col(0xFFFFD60A, alpha), s * 0.1f, Offset(x - s * 0.1f, y - s * 0.28f))
            drawCircle(col(0xFFFFD60A, alpha), s * 0.1f, Offset(x + s * 0.1f, y - s * 0.28f))
        }
        4 -> { // taç
            drawPath(poly(x - s * 0.38f, y + s * 0.25f, x - s * 0.38f, y - s * 0.2f, x - s * 0.17f, y + s * 0.02f,
                x, y - s * 0.3f, x + s * 0.17f, y + s * 0.02f, x + s * 0.38f, y - s * 0.2f, x + s * 0.38f, y + s * 0.25f),
                col(0xFFFFC400, alpha))
            drawRect(col(0xFFFF9500, alpha), Offset(x - s * 0.38f, y + s * 0.14f), Size(s * 0.76f, s * 0.12f))
            drawCircle(col(0xFFFF2D55, alpha), s * 0.055f, Offset(x, y + s * 0.02f))
            drawCircle(col(0xFF2DE2FF, alpha), s * 0.045f, Offset(x - s * 0.22f, y + s * 0.06f))
            drawCircle(col(0xFF2DE2FF, alpha), s * 0.045f, Offset(x + s * 0.22f, y + s * 0.06f))
        }
        5 -> { // yıldız
            val p = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) s * 0.44f else s * 0.19f
                val a = -PI / 2 + i * PI / 5
                val px = x + (r * cos(a)).toFloat()
                val py = y + (r * sin(a)).toFloat()
                if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
            }
            p.close()
            drawPath(p, col(0xFFFFE600, alpha))
            drawCircle(col(0xFFFFFFFF, alpha * 0.6f), s * 0.06f, Offset(x - s * 0.08f, y - s * 0.08f))
        }
        6 -> { // dondurma
            drawPath(poly(x - s * 0.2f, y + s * 0.02f, x + s * 0.2f, y + s * 0.02f, x, y + s * 0.45f), col(0xFFE9A23B, alpha))
            drawCircle(col(0xFFFF7AB6, alpha), s * 0.23f, Offset(x, y - s * 0.07f))
            drawCircle(col(0xFFFFF1F7, alpha), s * 0.17f, Offset(x, y - s * 0.27f))
            drawCircle(col(0xFFFF2D55, alpha), s * 0.06f, Offset(x, y - s * 0.42f))
        }
        else -> { // balon
            drawLine(col(0xFFFFFFFF, alpha * 0.8f), Offset(x, y + s * 0.2f), Offset(x + s * 0.05f, y + s * 0.46f), s * 0.03f)
            drawOval(col(0xFF7C4DFF, alpha), Offset(x - s * 0.25f, y - s * 0.42f), Size(s * 0.5f, s * 0.62f))
            drawPath(poly(x, y + s * 0.18f, x - s * 0.06f, y + s * 0.27f, x + s * 0.06f, y + s * 0.27f), col(0xFF7C4DFF, alpha))
            drawOval(col(0xFFFFFFFF, alpha * 0.6f), Offset(x - s * 0.15f, y - s * 0.32f), Size(s * 0.1f, s * 0.17f))
        }
    }
}
