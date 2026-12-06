package com.lumi.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumi.chat.ChatViewModel

@Composable
fun LoginScreen(vm: ChatViewModel) {
    var register by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF5B6CFF), Color(0xFF7B5CFF), Color(0xFFA45CFF))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 30.dp)
        ) {
            Spacer(Modifier.height(72.dp))

            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("✦", fontSize = 28.sp, color = Color.White)
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (register) "创建账号" else "欢迎回来",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (register) "只要 10 秒，开始遇见同频的人" else "登录后继续和朋友们聊天",
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.78f)
            )

            Spacer(Modifier.height(32.dp))

            GlassField(
                value = phone,
                onValueChange = { if (it.length <= 11) phone = it },
                placeholder = "手机号",
                icon = { Icon(Icons.Outlined.Phone, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(18.dp)) },
                keyboardType = KeyboardType.Phone
            )

            if (register) {
                Spacer(Modifier.height(12.dp))
                GlassField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    placeholder = "给自己起个昵称",
                    icon = { Icon(Icons.Outlined.Person, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(18.dp)) }
                )
            }

            Spacer(Modifier.height(12.dp))
            GlassField(
                value = password,
                onValueChange = { password = it },
                placeholder = "密码（至少 6 位）",
                icon = { Icon(Icons.Outlined.Lock, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(18.dp)) },
                isPassword = true
            )

            Spacer(Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .clickable(enabled = !vm.authLoading) {
                        vm.login(phone.trim(), password, nickname.trim(), register)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (vm.authLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Brand, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (register) "注册并进入" else "登 录",
                        color = Brand,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (register) "已有账号？直接登录" else "没有账号？注册一个",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.clickable { register = !register }
                )
                Text(
                    text = "用演示账号进入",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.clickable { vm.demoLogin("13800000001") }
                )
            }

            Spacer(Modifier.height(34.dp))
            Text("演示账号，点一下直接登录", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DemoChip("林小满") { vm.demoLogin("13800000001") }
                DemoChip("陈屿") { vm.demoLogin("13800000002") }
                DemoChip("Aki") { vm.demoLogin("13800000003") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DemoChip("老周") { vm.demoLogin("13800000004") }
                DemoChip("苏喂喂") { vm.demoLogin("13800000005") }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun DemoChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 11.5.sp, color = Color.White)
    }
}

@Composable
private fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: @Composable () -> Unit,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
