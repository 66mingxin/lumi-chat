package com.lumi.chat

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.chat.data.ApiClient
import com.lumi.chat.data.ApiException
import com.lumi.chat.data.Chat
import com.lumi.chat.data.GroupReq
import com.lumi.chat.data.LoginReq
import com.lumi.chat.data.Message
import com.lumi.chat.data.RegisterReq
import com.lumi.chat.data.SendReq
import com.lumi.chat.data.Session
import com.lumi.chat.data.UpdateReq
import com.lumi.chat.data.UploadReq
import com.lumi.chat.data.User
import com.lumi.chat.data.UserIdReq
import com.lumi.chat.util.MediaUtils
import com.lumi.chat.ws.ChatSocket
import com.lumi.chat.ws.WsEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val session = Session(app)
    private val api = ApiClient.api
    private var socket: ChatSocket? = null

    var token by mutableStateOf<String?>(session.token)
        private set
    var me by mutableStateOf<User?>(null)
        private set
    var chats by mutableStateOf<List<Chat>>(emptyList())
        private set
    var friends by mutableStateOf<List<User>>(emptyList())
        private set
    var suggestions by mutableStateOf<List<User>>(emptyList())
        private set
    var current by mutableStateOf<Chat?>(null)
        private set
    var messages by mutableStateOf<List<Message>>(emptyList())
        private set

    var booting by mutableStateOf(false)
        private set
    var authLoading by mutableStateOf(false)
        private set
    var uploading by mutableStateOf(false)
        private set
    var connected by mutableStateOf(false)
        private set
    var typingName by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        ApiClient.token = token
        if (token != null) bootstrap()
    }

    /* ---------------- 登录 ---------------- */
    fun login(phone: String, password: String, nickname: String, register: Boolean) {
        if (phone.length != 11) { error = "请输入 11 位手机号"; return }
        if (password.length < 6) { error = "密码至少 6 位"; return }
        if (register && nickname.isBlank()) { error = "给自己起个昵称吧"; return }

        viewModelScope.launch {
            authLoading = true
            try {
                val res = if (register) {
                    api.register(RegisterReq(phone, password, nickname))
                } else {
                    api.login(LoginReq(phone, password))
                }
                token = res.token
                session.token = res.token
                session.userId = res.user.id
                ApiClient.token = res.token
                bootstrap()
            } catch (e: Exception) {
                error = e.message ?: "登录失败"
            } finally {
                authLoading = false
            }
        }
    }

    fun demoLogin(phone: String) = login(phone, "123456", "", false)

    fun bootstrap() {
        viewModelScope.launch {
            booting = true
            try {
                me = api.me().user
                chats = api.chats().chats
                friends = api.friends().friends
                connectSocket()
            } catch (e: Exception) {
                if (e is ApiException) logout() else error = e.message
            } finally {
                booting = false
            }
        }
    }

    fun logout() {
        socket?.close()
        socket = null
        session.token = null
        ApiClient.token = null
        token = null
        me = null
        chats = emptyList()
        friends = emptyList()
        current = null
        messages = emptyList()
        connected = false
    }

    /* ---------------- WebSocket ---------------- */
    private fun connectSocket() {
        val tk = token ?: return
        socket?.close()
        socket = ChatSocket { event -> onWsEvent(event) }.also { it.connect(tk) }
    }

    private fun onWsEvent(event: WsEvent) {
        when (event) {
            is WsEvent.Ready -> {
                connected = true
                me = event.user
                if (chats.isEmpty()) chats = event.chats
            }

            is WsEvent.NewMessage -> {
                val m = event.message
                val open = current
                if (open != null && open.id == m.chatId) {
                    if (messages.none { it.id == m.id }) {
                        messages = messages.filterNot {
                            it.pending && it.type == m.type && it.content == m.content
                        } + m
                    }
                    socket?.read(m.chatId)
                    markReadLocally(m.chatId)
                } else {
                    chats = chats.map {
                        if (it.id == m.chatId) it.copy(
                            unread = it.unread + 1,
                            lastMessage = m,
                            updatedAt = m.createdAt
                        ) else it
                    }.sortedByDescending { it.updatedAt }
                    if (chats.none { it.id == m.chatId }) refreshChats()
                }
            }

            is WsEvent.Sent -> {
                val m = event.message
                if (current?.id == m.chatId && messages.none { it.id == m.id }) {
                    messages = messages.filterNot { it.pending } + m
                }
            }

            is WsEvent.Typing -> {
                if (current?.id == event.chatId) {
                    typingName = event.nickname
                    viewModelScope.launch {
                        delay(1800)
                        typingName = null
                    }
                }
            }

            is WsEvent.Presence -> {
                friends = friends.map { if (it.id == event.userId) it.copy(online = event.online) else it }
                chats = chats.map { c ->
                    c.copy(members = c.members.map {
                        if (it.id == event.userId) it.copy(online = event.online) else it
                    })
                }
                current = current?.let { c ->
                    c.copy(members = c.members.map {
                        if (it.id == event.userId) it.copy(online = event.online) else it
                    })
                }
            }

            is WsEvent.Failed -> error = event.message
            is WsEvent.Disconnected -> connected = false
        }
    }

    /* ---------------- 会话 ---------------- */
    fun refreshChats() {
        viewModelScope.launch {
            try {
                chats = api.chats().chats
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun refreshFriends() {
        viewModelScope.launch {
            try {
                friends = api.friends().friends
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun openChat(chat: Chat) {
        current = chat
        typingName = null
        messages = emptyList()
        viewModelScope.launch {
            try {
                messages = api.messages(chat.id).messages
                markReadLocally(chat.id)
                api.read(chat.id)
                socket?.read(chat.id)
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun closeChat() {
        current = null
        messages = emptyList()
        typingName = null
    }

    private fun markReadLocally(chatId: Int) {
        chats = chats.map { if (it.id == chatId) it.copy(unread = 0) else it }
        current = current?.let { if (it.id == chatId) it.copy(unread = 0) else it }
    }

    fun startDirect(userId: Int, onReady: (Chat) -> Unit) {
        viewModelScope.launch {
            try {
                val chat = api.direct(UserIdReq(userId)).chat
                if (chats.none { it.id == chat.id }) chats = (chats + chat).sortedByDescending { it.updatedAt }
                onReady(chat)
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    /* ---------------- 发消息 ---------------- */
    fun sendText(text: String) {
        val chat = current ?: return
        val body = text.trim()
        if (body.isEmpty()) return

        val temp = Message(
            id = -System.currentTimeMillis(),
            chatId = chat.id,
            senderId = me?.id ?: 0,
            senderName = me?.nickname ?: "",
            type = "text",
            content = body,
            createdAt = System.currentTimeMillis(),
            pending = true
        )
        messages = messages + temp

        viewModelScope.launch {
            try {
                val saved = api.send(chat.id, SendReq("text", body)).message
                messages = messages.filterNot { it.id == temp.id }
                if (messages.none { it.id == saved.id }) messages = messages + saved
            } catch (e: Exception) {
                messages = messages.filterNot { it.id == temp.id }
                error = e.message
            }
        }
    }

    fun sendMedia(uri: Uri, isVideo: Boolean) {
        val chat = current ?: return
        viewModelScope.launch {
            uploading = true
            try {
                val ctx = getApplication<Application>()
                val payload = withContext(Dispatchers.IO) {
                    if (isVideo) {
                        Triple(MediaUtils.videoDataUrl(ctx, uri), 0, 0)
                    } else {
                        MediaUtils.imageDataUrl(ctx, uri)
                    }
                }
                val up = api.upload(UploadReq(payload.first, "upload"))
                val req = SendReq(
                    type = if (isVideo) "video" else "image",
                    mediaUrl = up.url,
                    width = if (isVideo) null else payload.second,
                    height = if (isVideo) null else payload.third
                )
                val saved = api.send(chat.id, req).message
                if (messages.none { it.id == saved.id }) messages = messages + saved
            } catch (e: Exception) {
                error = e.message ?: "发送失败"
            } finally {
                uploading = false
            }
        }
    }

    fun sendTyping() {
        current?.let { socket?.typing(it.id) }
    }

    /* ---------------- 好友 / 群聊 ---------------- */
    fun addFriend(userId: Int, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                api.addFriend(UserIdReq(userId))
                friends = api.friends().friends
                chats = api.chats().chats
                onDone()
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun searchUsers(keyword: String, onResult: (List<User>) -> Unit) {
        viewModelScope.launch {
            try {
                onResult(api.search(keyword).users)
            } catch (e: Exception) {
                error = e.message
                onResult(emptyList())
            }
        }
    }

    fun loadSuggestions() {
        viewModelScope.launch {
            try {
                suggestions = api.suggest().users
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun createGroup(name: String, memberIds: List<Int>, onReady: (Chat) -> Unit) {
        if (name.isBlank()) { error = "给群聊起个名字"; return }
        if (memberIds.isEmpty()) { error = "至少选择 1 位好友"; return }
        viewModelScope.launch {
            try {
                val chat = api.group(GroupReq(name, memberIds)).chat
                refreshChats()
                onReady(chat)
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun updateProfile(nickname: String, bio: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                me = api.updateMe(UpdateReq(nickname, bio)).user
                onDone()
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun clearError() {
        error = null
    }
}
