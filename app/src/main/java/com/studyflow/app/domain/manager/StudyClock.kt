package com.studyflow.app.domain.manager

import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

internal fun studyClock(now: () -> Long = System::currentTimeMillis) = flow {
    while (true) {
        val instant = now()
        emit(instant)
        delay(60_000 - Math.floorMod(instant,60_000L))
    }
}

internal fun civilDay(instant: Long, offset: Int = 0): Long = Calendar.getInstance().apply {
    timeInMillis = instant
    set(Calendar.HOUR_OF_DAY,0)
    set(Calendar.MINUTE,0)
    set(Calendar.SECOND,0)
    set(Calendar.MILLISECOND,0)
    add(Calendar.DATE,offset)
}.timeInMillis

internal fun consecutiveDays(dates: List<Long>, now: Long): Int {
    val days = dates.map { civilDay(it) }.toSet()
    var cursor = civilDay(now)
    if (cursor !in days) cursor = civilDay(cursor,-1)
    var count = 0
    while (cursor in days) {
        count++
        cursor = civilDay(cursor,-1)
    }
    return count
}
