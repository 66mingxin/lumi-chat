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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lumi.chat.ChatViewModel

@Composable
fun ProfileScreen(vm: ChatViewModel) {
    val me = vm.me ?: return
    var editing by remember { mutableStateOf(false) }
    var nickname by remember(me.nickname) { mutableStateOf(me.nickname) }
    var bio by remember(me.bio) { mutableStateOf(me.bio) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "我",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Ink,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(Brush.linearGradient(listOf(Brand, Brand2)))
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(me, size = 64.dp, corner = 21.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(me.nickname, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(me.phone, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(5.dp))
                Text(
                    me.bio.ifBlank { "还没有个性签名" },
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable { editing = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text("编辑", fontSize = 11.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
        ) {
            MenuRow("个人资料", "昵称、个性签名") { editing = true }
            MenuRow("聊天记录", "服务端同步 · 本地缓存") {}
            MenuRow("设置", "通知、隐私、黑名单") {}
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .clickable { vm.logout() }
                .padding(horizontal = 16.dp, vertical = 15.dp)
        ) {
            Text("退出登录", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Danger)
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "微光 Lumi v1.0.0 · 服务端已连接",
            fontSize = 10.5.sp,
            color = Color(0xFFB6BCCD),
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (editing) {
        Dialog(onDismissRequest = { editing = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(18.dp)
            ) {
                Text("编辑资料", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Spacer(Modifier.height(14.dp))
                EditField("昵称", nickname) { nickname = it }
                Spacer(Modifier.height(10.dp))
                EditField("个性签名", bio) { bio = it }
                Spacer(Modifier.height(16.dp))
                GradientButton("保存", modifier = Modifier.fillMaxWidth()) {
                    vm.updateProfile(nickname.trim(), bio.trim()) { editing = false }
                }
            }
        }
    }
}

@Composable
private fun EditField(placeholder: String, value: String, onChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xFFF2F3F8))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.5.sp, color = Ink),
            cursorBrush = SolidColor(Brand),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, fontSize = 13.5.sp, color = Muted)
                    inner()
                }
            }
        )
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = Ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = Muted)
        }
        Text("›", fontSize = 18.sp, color = Color(0xFFC7CBD8))
    }
}
