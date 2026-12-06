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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lumi.chat.ChatViewModel
import com.lumi.chat.data.Chat
import com.lumi.chat.data.User

@Composable
fun ContactsScreen(vm: ChatViewModel, onOpenChat: (Chat) -> Unit) {
    val me = vm.me ?: return
    var showSearch by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("通讯录", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(3.dp))
                Text("${vm.friends.size} 位好友", fontSize = 11.5.sp, color = Muted)
            }
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable { showSearch = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Search, contentDescription = "添加好友", tint = Ink, modifier = Modifier.size(21.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .clickable { showSearch = true },
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                Icon(Icons.Outlined.Search, null, tint = Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("搜索昵称或手机号添加好友", fontSize = 13.sp, color = Muted)
            }
        }

        if (vm.friends.isEmpty()) {
            EmptyState("还没有好友\n点右上角搜索添加")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    Text(
                        "好友",
                        fontSize = 11.sp,
                        color = Muted,
                        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 6.dp)
                    )
                }
                items(vm.friends, key = { it.id }) { friend ->
                    FriendRow(friend) {
                        vm.startDirect(friend.id) { chat -> onOpenChat(chat) }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showSearch) {
        SearchDialog(vm, onDismiss = { showSearch = false }, onOpenChat = onOpenChat)
    }
}

@Composable
private fun FriendRow(user: User, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(user, size = 44.dp, corner = 14.dp, showOnline = true)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(user.nickname, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = Ink)
            Spacer(Modifier.height(2.dp))
            Text(
                text = user.bio.ifBlank { if (user.online) "在线" else "离线" },
                fontSize = 11.5.sp,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchDialog(
    vm: ChatViewModel,
    onDismiss: () -> Unit,
    onOpenChat: (Chat) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<User>>(emptyList()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .padding(18.dp)
        ) {
            Text("添加好友", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFFF2F3F8))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = keyword,
                    onValueChange = {
                        keyword = it
                        if (it.isNotBlank()) vm.searchUsers(it) { list -> results = list }
                    },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.5.sp, color = Ink),
                    cursorBrush = SolidColor(Brand),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (keyword.isEmpty()) Text("输入昵称或手机号", fontSize = 13.5.sp, color = Muted)
                            inner()
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            Column(modifier = Modifier.height(300.dp)) {
                if (results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (keyword.isBlank()) "搜索你想认识的人" else "没有找到这个人",
                            fontSize = 12.5.sp,
                            color = Muted
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(results, key = { it.id }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Avatar(user, size = 38.dp, corner = 12.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.nickname, fontSize = 14.sp, color = Ink)
                                    Text(
                                        user.bio.ifBlank { user.phone },
                                        fontSize = 11.sp,
                                        color = Muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val label = if (user.isFriend) "发消息" else "添加"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (user.isFriend) Color(0xFFF2F3F8) else Brand)
                                        .clickable {
                                            if (user.isFriend) {
                                                vm.startDirect(user.id) { chat ->
                                                    onDismiss()
                                                    onOpenChat(chat)
                                                }
                                            } else {
                                                vm.addFriend(user.id) {
                                                    vm.startDirect(user.id) { chat ->
                                                        onDismiss()
                                                        onOpenChat(chat)
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (user.isFriend) Ink2 else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF2F3F8))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text("关闭", fontSize = 13.5.sp, color = Ink2)
            }
        }
    }
}
