package com.lumi.chat.util

import java.util.Calendar

private fun cal(ts: Long): Calendar = Calendar.getInstance().apply { timeInMillis = ts }

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

private fun hm(c: Calendar): String =
    String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))

fun isSameDay(a: Long, b: Long): Boolean = sameDay(cal(a), cal(b))

/** 会话列表右上角时间 */
fun chatTime(ts: Long): String {
    if (ts <= 0) return ""
    val c = cal(ts)
    val now = Calendar.getInstance()
    if (sameDay(c, now)) return hm(c)

    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(c, yesterday)) return "昨天"

    val diffDays = (now.timeInMillis - ts) / 86_400_000L
    if (diffDays in 0..6) {
        val week = "日一二三四五六"
        return "周" + week[c.get(Calendar.DAY_OF_WEEK) - 1]
    }
    return "${c.get(Calendar.MONTH) + 1}/${c.get(Calendar.DAY_OF_MONTH)}"
}

/** 气泡下方时间 */
fun messageTime(ts: Long): String {
    if (ts <= 0) return ""
    val c = cal(ts)
    val now = Calendar.getInstance()
    if (sameDay(c, now)) return hm(c)
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(c, yesterday)) return "昨天 " + hm(c)
    return "${c.get(Calendar.MONTH) + 1}/${c.get(Calendar.DAY_OF_MONTH)} " + hm(c)
}

/** 消息列表中间的日期分割 */
fun dayLabel(ts: Long): String {
    val c = cal(ts)
    val now = Calendar.getInstance()
    if (sameDay(c, now)) return "今天"
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(c, yesterday)) return "昨天"
    return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日"
}
