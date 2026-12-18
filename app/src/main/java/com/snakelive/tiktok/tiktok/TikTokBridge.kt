package com.snakelive.tiktok.tiktok

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface LiveEvent {
    data class Gift(val giftName: String, val nickname: String, val diamonds: Int) : LiveEvent
    data object Like : LiveEvent
    data class Comment(val text: String) : LiveEvent
}

/**
 * TikFinity (PC) WebSocket köprüsüne bağlanır. Beklenen mesaj: {"event":"gift|like|chat","data":{...}}.
 * Bağlantı koparsa 3 sn'de bir yeniden dener; bağlantı yokken oyun normal hızda çalışmaya devam eder.
 */
class TikTokBridge(initialUrl: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _events = MutableSharedFlow<LiveEvent>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<LiveEvent> = _events.asSharedFlow()

    @Volatile var url: String = initialUrl
        private set
    private var job: Job? = null
    @Volatile private var socket: WebSocket? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch { connectLoop() }
    }

    fun stop() {
        job?.cancel(); job = null
        socket?.cancel(); socket = null
        _connected.value = false
    }

    fun reconnect(newUrl: String) {
        url = newUrl.trim()
        stop(); start()
    }

    private suspend fun connectLoop() {
        while (currentCoroutineContext().isActive) {
            val closed = CompletableDeferred<Unit>()
            try {
                val request = Request.Builder().url(url).build()
                socket = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) { _connected.value = true }
                    override fun onMessage(webSocket: WebSocket, text: String) = handle(text)
                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { _connected.value = false; closed.complete(Unit) }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { _connected.value = false; closed.complete(Unit) }
                })
                closed.await()
            } catch (e: CancellationException) {
                socket?.cancel()
                throw e
            } catch (e: IllegalArgumentException) {
                _connected.value = false                      // geçersiz adres
            }
            delay(3000)
        }
    }

    private fun handle(text: String) {
        try {
            val o = JSONObject(text)
            val data = o.optJSONObject("data")
            when (o.optString("event").lowercase()) {
                "gift" -> {
                    val diamonds = if (data == null) 0 else data.optInt("diamondCount", data.optInt("diamond_count", 0))
                    _events.tryEmit(
                        LiveEvent.Gift(
                            giftName = data.str("giftName", "gift_name", "name"),
                            nickname = data.str("nickname", "uniqueId", "user"),
                            diamonds = diamonds
                        )
                    )
                }
                "like" -> _events.tryEmit(LiveEvent.Like)
                "chat", "comment" -> {
                    val c = data?.optString("comment").orEmpty().ifEmpty { data?.optString("text").orEmpty() }
                    if (c.isNotEmpty()) _events.tryEmit(LiveEvent.Comment(c))
                }
            }
        } catch (_: JSONException) { /* tanınmayan mesaj: yok say */ }
    }
}

/** JSON nesnesinden verilen anahtarlardan ilk dolu olanı okur. */
private fun JSONObject?.str(vararg keys: String): String {
    if (this == null) return ""
    for (k in keys) {
        val v = optString(k, "")
        if (v.isNotEmpty() && v != "null") return v
    }
    return ""
}
