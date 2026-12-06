package com.lumi.chat.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumi.chat.ChatViewModel
import com.lumi.chat.data.Chat

@Composable
fun AppRoot(vm: ChatViewModel = viewModel()) {
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current

    LaunchedEffect(vm.token) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = vm.token != null
    }

    LaunchedEffect(vm.error) {
        val message = vm.error
        if (!message.isNullOrBlank()) {
            snackbar.showSnackbar(message)
            vm.clearError()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Bg)) {
        if (vm.token == null) {
            LoginScreen(vm)
        } else {
            MainScreen(vm)
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun MainScreen(vm: ChatViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var showGroup by remember { mutableStateOf(false) }
    val me = vm.me
    val current = vm.current

    if (me == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Brand)
        }
        return
    }

    val unread = vm.chats.sumOf { it.unread }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                    TabItem(
                        selected = tab == 0,
                        label = "消息",
                        badge = unread,
                        icon = { Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "消息") }
                    ) { tab = 0 }
                    TabItem(
                        selected = tab == 1,
                        label = "通讯录",
                        icon = { Icon(Icons.Outlined.People, contentDescription = "通讯录") }
                    ) { tab = 1 }
                    TabItem(
                        selected = tab == 2,
                        label = "发现",
                        icon = { Icon(Icons.Outlined.Explore, contentDescription = "发现") }
                    ) { tab = 2 }
                    TabItem(
                        selected = tab == 3,
                        label = "我",
                        icon = { Icon(Icons.Outlined.Person, contentDescription = "我") }
                    ) { tab = 3 }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> ChatListScreen(
                        vm = vm,
                        onOpen = { chat -> vm.openChat(chat) },
                        onNewGroup = { showGroup = true }
                    )
                    1 -> ContactsScreen(vm) { chat ->
                        tab = 0
                        vm.openChat(chat)
                    }
                    2 -> DiscoverScreen(vm) { chat ->
                        tab = 0
                        vm.openChat(chat)
                    }
                    else -> ProfileScreen(vm)
                }
            }
        }

        if (current != null) {
            ChatScreen(vm, current, onBack = { vm.closeChat() })
        }
    }

    if (showGroup) {
        GroupDialog(
            vm = vm,
            onDismiss = { showGroup = false },
            onCreated = { chat ->
                showGroup = false
                tab = 0
                vm.openChat(chat)
            }
        )
    }
}

@Composable
private fun TabItem(
    selected: Boolean,
    label: String,
    badge: Int = 0,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            if (badge > 0) {
                BadgedBox(badge = {
                    Badge(containerColor = Danger) {
                        Text(if (badge > 99) "99+" else badge.toString(), fontSize = 9.sp)
                    }
                }) { icon() }
            } else {
                icon()
            }
        },
        label = { Text(label, fontSize = 10.sp) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Brand,
            selectedTextColor = Brand,
            indicatorColor = Brand.copy(alpha = 0.10f),
            unselectedIconColor = Muted,
            unselectedTextColor = Muted
        )
    )
}

@Composable
private fun GroupDialog(
    vm: ChatViewModel,
    onDismiss: () -> Unit,
    onCreated: (Chat) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<Int>() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .padding(18.dp)
        ) {
            Text("发起群聊", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(12.dp))

            if (vm.friends.isEmpty()) {
                Text("还没有好友，先去通讯录添加", fontSize = 12.5.sp, color = Muted)
            } else {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(vm.friends, key = { it.id }) { friend ->
                        val checked = picked.contains(friend.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (checked) picked.remove(friend.id) else picked.add(friend.id)
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(friend, size = 38.dp, corner = 12.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                friend.nickname,
                                fontSize = 14.sp,
                                color = Ink,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) picked.add(friend.id) else picked.remove(friend.id)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Brand)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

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
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.5.sp, color = Ink),
                    cursorBrush = SolidColor(Brand),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                Text("群聊名称，例如：周末爬山搭子", fontSize = 13.5.sp, color = Muted)
                            }
                            inner()
                        }
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            GradientButton(
                text = "创建群聊",
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && picked.isNotEmpty(),
                height = 44.dp
            ) {
                vm.createGroup(name.trim(), picked.toList()) { chat -> onCreated(chat) }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text("取消", fontSize = 13.sp, color = Ink2)
            }
        }
    }
}
