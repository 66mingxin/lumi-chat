package com.lumi.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumi.chat.ChatViewModel
import com.lumi.chat.data.Chat
import com.lumi.chat.data.User

@Composable
fun DiscoverScreen(vm: ChatViewModel, onOpenChat: (Chat) -> Unit) {
    LaunchedEffect(Unit) { vm.loadSuggestions() }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)) {
            Text("发现", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(3.dp))
            Text("可能认识的人", fontSize = 11.5.sp, color = Muted)
        }

        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Brand, Brand2)))
                .padding(18.dp)
        ) {
            Column {
                Text("TODAY'S MATCH", fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f), letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("今天也有人在等一句你好", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Text(
                    "基于好友关系推荐 · 点击直接开始聊天",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        if (vm.suggestions.isEmpty()) {
            EmptyState("暂时没有推荐\n多加点好友吧")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(vm.suggestions, key = { it.id }) { user ->
                    SuggestCard(user) {
                        vm.addFriend(user.id) {
                            vm.startDirect(user.id) { chat -> onOpenChat(chat) }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun SuggestCard(user: User, onGreet: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(user, size = 60.dp, corner = 20.dp, showOnline = true)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(user.nickname, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(3.dp))
            Text(
                text = user.bio.ifBlank { "这个人很神秘，什么都没写" },
                fontSize = 11.5.sp,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (user.online) "● 在线" else "○ 离线",
                fontSize = 10.5.sp,
                color = if (user.online) Online else Color(0xFFB6BCCD)
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Brand)
                .clickable { onGreet() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("打招呼", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}
