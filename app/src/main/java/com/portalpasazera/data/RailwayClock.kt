package com.portalpasazera.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Polish railway time. Station boards, live positions and "today" checks all
 * use Europe/Warsaw, independent of the phone's time zone.
 */
object RailwayClock {
    val zone: ZoneId = ZoneId.of("Europe/Warsaw")

    fun today(): LocalDate = LocalDate.now(zone)

    fun now(): LocalTime = LocalTime.now(zone)

    fun nowDateTime(): LocalDateTime = LocalDateTime.now(zone)
}
