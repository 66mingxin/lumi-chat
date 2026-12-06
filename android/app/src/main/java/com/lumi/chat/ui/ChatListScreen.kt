package com.lumi.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumi.chat.ChatViewModel
import com.lumi.chat.data.Chat
import com.lumi.chat.data.Message
import com.lumi.chat.data.User
import com.lumi.chat.util.chatTime

@Composable
fun ChatListScreen(
    vm: ChatViewModel,
    onOpen: (Chat) -> Unit,
    onNewGroup: () -> Unit
) {
    val me = vm.me ?: return
    val unreadChats = vm.chats.count { it.unread > 0 }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("消息", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${vm.chats.size} 个会话 · $unreadChats 个待回复",
                    fontSize = 11.5.sp,
                    color = Muted
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onNewGroup() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "发起群聊", tint = Ink, modifier = Modifier.size(22.dp))
            }
        }

        if (vm.chats.isEmpty()) {
            EmptyState("还没有会话\n去通讯录找个人聊聊吧")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(vm.chats, key = { it.id }) { chat ->
                    ChatRow(chat, me.id) { onOpen(chat) }
                }
            }
        }
    }
}

@Composable
private fun ChatRow(chat: Chat, myId: Int, onClick: () -> Unit) {
    val peer = chat.peer(myId)
    val displayUser = if (chat.type == "direct" && peer != null) {
        peer
    } else {
        User(id = chat.id + 1000, nickname = chat.name)
    }
    val last = chat.lastMessage

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(displayUser, size = 48.dp, corner = 16.dp, showOnline = chat.type == "direct")

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chat.displayName(myId),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (chat.type == "group") {
                    Text(
                        "  (${chat.memberCount})",
                        fontSize = 10.sp,
                        color = Muted
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(chatTime(chat.updatedAt), fontSize = 10.5.sp, color = Muted)
            }

            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = previewText(chat, last, myId),
                    fontSize = 12.5.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (chat.unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    UnreadBadge(chat.unread)
                }
            }
        }
    }
}

private fun previewText(chat: Chat, last: Message?, myId: Int): String {
    if (last == null) return "开始聊天吧"
    val prefix =
        if (chat.type == "group" && last.senderId != myId) "${last.senderName}：" else ""
    val body = when (last.type) {
        "image" -> "[图片]"
        "video" -> "[视频]"
        else -> last.content ?: ""
    }
    return prefix + body
}
