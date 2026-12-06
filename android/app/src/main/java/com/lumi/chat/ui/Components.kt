package com.lumi.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumi.chat.data.ApiClient
import com.lumi.chat.data.User

private val PALETTE = listOf(
    listOf(Color(0xFF5B6CFF), Color(0xFF8B5CF6)),
    listOf(Color(0xFFF97316), Color(0xFFF43F5E)),
    listOf(Color(0xFF06B6D4), Color(0xFF3B82F6)),
    listOf(Color(0xFF10B981), Color(0xFF14B8A6)),
    listOf(Color(0xFFEAB308), Color(0xFFF97316)),
    listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)),
    listOf(Color(0xFF6366F1), Color(0xFF0EA5E9)),
    listOf(Color(0xFFF43F5E), Color(0xFFFB923C))
)

private fun colorsFor(id: Int): List<Color> = PALETTE[Math.abs(id) % PALETTE.size]

private fun labelOf(name: String): String {
    val n = name.trim().ifBlank { "?" }
    val ascii = n.all { it.code < 128 }
    return if (ascii) n.take(2).uppercase() else n.takeLast(2)
}

@Composable
fun Avatar(
    user: User,
    size: Dp = 48.dp,
    corner: Dp = 16.dp,
    showOnline: Boolean = false
) {
    val bg = colorsFor(user.id)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(bg)),
        contentAlignment = Alignment.Center
    ) {
        val avatar = ApiClient.mediaUrl(user.avatar)
        if (!avatar.isNullOrBlank()) {
            AsyncImage(
                model = avatar,
                contentDescription = user.nickname,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = labelOf(user.nickname),
                color = Color.White,
                fontSize = (size.value * 0.33f).sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (showOnline && user.online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 1.dp, y = 1.dp)
                    .size(size * 0.26f)
                    .clip(CircleShape)
                    .background(Online)
                    .border(2.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    onClick: () -> Unit
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(Brand, Brand2))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFE3E5EE), Color(0xFFE3E5EE)))
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else Color(0xFFA8ADBD),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .height(18.dp)
            .background(Danger, CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot() {
    Row(horizontalArrangement = Arrangement.Center) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Muted)
        )
    }
}
