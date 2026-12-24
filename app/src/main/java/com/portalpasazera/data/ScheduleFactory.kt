package com.portalpasazera.data

import android.content.Context
import com.portalpasazera.BuildConfig
import java.io.File

fun scheduleRepository(context: Context) = RemoteScheduleRepository(
    baseUrl = BuildConfig.SCHEDULE_API_BASE_URL,
    apiToken = BuildConfig.SCHEDULE_API_TOKEN,
    tokenHeader = BuildConfig.SCHEDULE_API_TOKEN_HEADER,
    userAgent = BuildConfig.SCHEDULE_API_USER_AGENT,
    extraHeaders = RemoteScheduleRepository.parseHeaders(BuildConfig.SCHEDULE_API_HEADERS),
    adapterId = BuildConfig.SCHEDULE_API_ADAPTER,
    cacheDir = File(context.filesDir, "schedule_cache")
)
