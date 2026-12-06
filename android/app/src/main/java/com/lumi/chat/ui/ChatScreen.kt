package com.lumi.chat.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.lumi.chat.ChatViewModel
import com.lumi.chat.data.ApiClient
import com.lumi.chat.data.Chat
import com.lumi.chat.data.Message
import com.lumi.chat.data.User
import com.lumi.chat.util.dayLabel
import com.lumi.chat.util.isSameDay
import com.lumi.chat.util.messageTime

@Composable
fun ChatScreen(vm: ChatViewModel, chat: Chat, onBack: () -> Unit) {
    val me = vm.me ?: return
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var showAttach by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<String?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { vm.sendMedia(it, false) }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { vm.sendMedia(it, true) }
    }

    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) {
            listState.animateScrollToItem(vm.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .imePadding()
    ) {
        /* 顶部栏 */
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.94f))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Ink, modifier = Modifier.size(21.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = chat.displayName(me.id),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink
                )
                val status = when {
                    vm.typingName != null -> "${vm.typingName} 正在输入…"
                    chat.type == "group" -> "${chat.memberCount} 位成员"
                    chat.isOnline(me.id) -> "在线"
                    else -> "离线"
                }
                Text(
                    text = status,
                    fontSize = 10.5.sp,
                    color = if (chat.isOnline(me.id) || vm.typingName != null) Online else Muted
                )
            }
            Box(modifier = Modifier.size(40.dp))
        }

        /* 消息列表 */
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(vm.messages, key = { _, m -> m.id }) { index, m ->
                val prev = vm.messages.getOrNull(index - 1)
                Column {
                    if (prev == null || !isSameDay(prev.createdAt, m.createdAt)) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayLabel(m.createdAt),
                                fontSize = 10.5.sp,
                                color = Muted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.75f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    MessageRow(
                        message = m,
                        me = me,
                        showSender = chat.type == "group" && m.senderId != me.id,
                        onImageClick = { preview = ApiClient.mediaUrl(m.mediaUrl) },
                        onVideoClick = {
                            ApiClient.mediaUrl(m.mediaUrl)?.let { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    )
                }
            }
        }

        if (vm.typingName != null) {
            Text(
                text = "对方正在输入…",
                fontSize = 11.sp,
                color = Muted,
                modifier = Modifier.padding(start = 18.dp, bottom = 6.dp)
            )
        }

        /* 输入区 */
        AnimatedVisibility(visible = showAttach) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                AttachButton("图片") {
                    showAttach = false
                    pickImage.launch("image/*")
                }
                AttachButton("视频") {
                    showAttach = false
                    pickVideo.launch("video/*")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showAttach = !showAttach },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "更多", tint = Ink, modifier = Modifier.size(23.dp))
            }

            BasicTextField(
                value = text,
                onValueChange = {
                    text = it
                    vm.sendTyping()
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .heightIn(min = 38.dp, max = 96.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(Color(0xFFF2F3F8))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                textStyle = TextStyle(fontSize = 14.5.sp, color = Ink),
                cursorBrush = SolidColor(Brand),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) {
                            Text("说点什么…", fontSize = 14.5.sp, color = Muted)
                        }
                        inner()
                    }
                }
            )

            val enabled = text.isNotBlank() && !vm.uploading
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (enabled) Brush.linearGradient(listOf(Brand, Brand2))
                        else SolidColor(Color(0xFFDFE1EA))
                    )
                    .clickable(enabled = enabled) {
                        vm.sendText(text)
                        text = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Send,
                    contentDescription = "发送",
                    tint = if (enabled) Color.White else Color(0xFFA8ADBD),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (preview != null) {
        Dialog(onDismissRequest = { preview = null }) {
            AsyncImage(
                model = preview,
                contentDescription = "图片预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            )
        }
    }
}

@Composable
private fun MessageRow(
    message: Message,
    me: User,
    showSender: Boolean,
    onImageClick: () -> Unit,
    onVideoClick: () -> Unit
) {
    val mine = message.senderId == me.id
    val sender = if (mine) me else User(
        id = message.senderId,
        nickname = message.senderName,
        avatar = message.senderAvatar
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        if (!mine) {
            Avatar(sender, size = 34.dp, corner = 11.dp)
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 260.dp)
        ) {
            if (showSender) {
                Text(
                    message.senderName,
                    fontSize = 10.sp,
                    color = Muted,
                    modifier = Modifier.padding(start = 3.dp, bottom = 3.dp)
                )
            }

            when (message.type) {
                "image" -> {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (mine) Brush.linearGradient(listOf(Brand, Brand2))
                                else SolidColor(Color.White)
                            )
                            .padding(3.dp)
                            .clickable { onImageClick() }
                    ) {
                        val ratio = if ((message.width ?: 0) > 0 && (message.height ?: 0) > 0) {
                            message.width!!.toFloat() / message.height!!
                        } else 1.33f
                        AsyncImage(
                            model = ApiClient.mediaUrl(message.mediaUrl),
                            contentDescription = "图片消息",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio.coerceIn(0.6f, 1.8f))
                                .clip(RoundedCornerShape(13.dp))
                        )
                    }
                }

                "video" -> {
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .aspectRatio(1.33f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1F2433))
                            .clickable { onVideoClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.9f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "播放视频",
                                tint = Brand,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            "视频",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                        )
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .clip(
                                RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomEnd = if (mine) 5.dp else 16.dp,
                                    bottomStart = if (mine) 16.dp else 5.dp
                                )
                            )
                            .background(
                                if (mine) Brush.linearGradient(listOf(Brand, Brand2))
                                else SolidColor(Color.White)
                            )
                            .padding(horizontal = 13.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = message.content ?: "",
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            color = if (mine) Color.White else Ink
                        )
                    }
                }
            }

            Text(
                text = if (message.pending) "发送中…" else messageTime(message.createdAt),
                fontSize = 9.5.sp,
                color = Muted,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(top = 4.dp, start = 3.dp, end = 3.dp)
            )
        }

        if (mine) {
            Spacer(Modifier.width(8.dp))
            Avatar(me, size = 34.dp, corner = 11.dp)
        }
    }
}

@Composable
private fun AttachButton(label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF2F3F8)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (label == "图片") Icons.Outlined.Image else Icons.Outlined.Videocam,
                contentDescription = label,
                tint = Brand,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = Ink2)
    }
}
