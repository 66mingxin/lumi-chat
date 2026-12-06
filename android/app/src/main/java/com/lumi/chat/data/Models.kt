package com.lumi.chat.data

/** 与 Node 服务端返回结构一一对应 */
data class User(
    val id: Int = 0,
    val phone: String = "",
    val nickname: String = "",
    val avatar: String? = null,
    val bio: String = "",
    val gender: Int = 0,
    val online: Boolean = false,
    val lastSeen: Long = 0L,
    val isFriend: Boolean = false,
    val friendCount: Int = 0
)

data class Message(
    val id: Long = 0L,
    val chatId: Int = 0,
    val senderId: Int = 0,
    val senderName: String = "",
    val senderAvatar: String? = null,
    val type: String = "text",
    val content: String? = null,
    val mediaUrl: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Int? = null,
    val createdAt: Long = 0L,
    val pending: Boolean = false
)

data class Chat(
    val id: Int = 0,
    val type: String = "direct",
    val name: String = "",
    val avatar: String? = null,
    val ownerId: Int? = null,
    val memberCount: Int = 0,
    val unread: Int = 0,
    val lastMessage: Message? = null,
    val updatedAt: Long = 0L,
    val members: List<User> = emptyList()
) {
    fun peer(myId: Int): User? = members.firstOrNull { it.id != myId }
    fun displayName(myId: Int): String =
        if (type == "direct") peer(myId)?.nickname ?: name else name
    fun isOnline(myId: Int): Boolean =
        type == "direct" && peer(myId)?.online == true
}

/* ---------------- 请求体 ---------------- */
data class LoginReq(val phone: String, val password: String)
data class RegisterReq(val phone: String, val password: String, val nickname: String)
data class UpdateReq(val nickname: String, val bio: String)
data class UserIdReq(val userId: Int)
data class GroupReq(val name: String, val memberIds: List<Int>)
data class SendReq(
    val type: String,
    val content: String? = null,
    val mediaUrl: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Int? = null
)
data class UploadReq(val dataUrl: String, val filename: String)

/* ---------------- 响应体 ---------------- */
data class AuthRes(val token: String = "", val user: User = User())
data class MeRes(val user: User = User())
data class FriendsRes(val friends: List<User> = emptyList(), val users: List<User> = emptyList())
data class ChatsRes(val chats: List<Chat> = emptyList())
data class ChatRes(val chat: Chat = Chat())
data class MessagesRes(val messages: List<Message> = emptyList(), val hasMore: Boolean = false)
data class MsgRes(val message: Message = Message())
data class UploadRes(val url: String = "", val size: Long = 0, val mime: String = "", val kind: String = "image")
data class OkRes(val ok: Boolean = true)
data class AddFriendRes(val friend: User = User(), val chat: Chat = Chat())
