package com.lumi.chat.ws

import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.lumi.chat.data.ApiClient
import com.lumi.chat.data.Chat
import com.lumi.chat.data.Message
import com.lumi.chat.data.User
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

sealed class WsEvent {
    data class Ready(val user: User, val chats: List<Chat>) : WsEvent()
    data class NewMessage(val message: Message) : WsEvent()
    data class Sent(val message: Message) : WsEvent()
    data class Typing(val chatId: Int, val nickname: String) : WsEvent()
    data class Presence(val userId: Int, val online: Boolean) : WsEvent()
    data class Failed(val message: String) : WsEvent()
    data class Disconnected(val reason: String) : WsEvent()
}

/**
 * OkHttp WebSocket 客户端：自动重连 + 心跳
 */
class ChatSocket(private val listener: (WsEvent) -> Unit) {

    private val gson = Gson()
    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var token: String? = null
    private var stopped = false
    private var retry = 0

    fun connect(token: String) {
        this.token = token
        stopped = false
        open()
    }

    private fun open() {
        val tk = token ?: return
        val request = Request.Builder().url(ApiClient.wsUrl(tk)).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                retry = 0
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = parse(text) ?: return
                main.post { listener(event) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (stopped) return
                main.post { listener(WsEvent.Disconnected(t.message ?: "连接断开")) }
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (stopped) return
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (stopped) return
        retry = (retry + 1).coerceAtMost(8)
        main.postDelayed({
            if (!stopped) open()
        }, 1000L * retry)
    }

    private fun parse(text: String): WsEvent? = try {
        val root = JsonParser.parseString(text).asJsonObject
        when (root.get("type")?.asString) {
            "ready" -> WsEvent.Ready(
                user = gson.fromJson(root.get("user"), User::class.java),
                chats = gson.fromJson(root.get("chats"), Array<Chat>::class.java)?.toList() ?: emptyList()
            )
            "message" -> WsEvent.NewMessage(
                gson.fromJson(root.get("message"), Message::class.java)
            )
            "sent" -> WsEvent.Sent(
                gson.fromJson(root.get("message"), Message::class.java)
            )
            "typing" -> WsEvent.Typing(
                chatId = root.get("chatId")?.asInt ?: 0,
                nickname = root.get("nickname")?.asString ?: ""
            )
            "presence" -> WsEvent.Presence(
                userId = root.get("userId")?.asInt ?: 0,
                online = root.get("online")?.asBoolean ?: false
            )
            "error" -> WsEvent.Failed(root.get("message")?.asString ?: "发送失败")
            else -> null
        }
    } catch (e: Exception) {
        null
    }

    private fun send(obj: JsonObject) {
        socket?.send(obj.toString())
    }

    fun sendMessage(chatId: Int, type: String, content: String?, mediaUrl: String? = null,
                    width: Int? = null, height: Int? = null) {
        val o = JsonObject().apply {
            addProperty("type", "message")
            addProperty("chatId", chatId)
            addProperty("msgType", type)
            addProperty("content", content ?: "")
            if (mediaUrl != null) addProperty("mediaUrl", mediaUrl)
            if (width != null) addProperty("width", width)
            if (height != null) addProperty("height", height)
        }
        send(o)
    }

    fun typing(chatId: Int) {
        send(JsonObject().apply {
            addProperty("type", "typing")
            addProperty("chatId", chatId)
        })
    }

    fun read(chatId: Int) {
        send(JsonObject().apply {
            addProperty("type", "read")
            addProperty("chatId", chatId)
        })
    }

    fun close() {
        stopped = true
        socket?.close(1000, "bye")
        socket = null
    }
}
