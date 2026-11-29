package com.joonsby.travelmate.feature.trips.detail

import android.content.ContentResolver
import android.content.ContentValues
import android.provider.CalendarContract
import com.joonsby.travelmate.core.model.CalendarExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.util.TimeZone

/** 기기 캘린더에 일정을 넣는다. 캘린더 권한(READ·WRITE_CALENDAR)을 받은 뒤에 부른다. */
object CalendarWriter {
    class NoCalendar : Exception("일정을 넣을 캘린더가 없어요")

    /** 넣은 개수를 돌려준다. */
    suspend fun add(resolver: ContentResolver, entries: List<CalendarExport.Entry>): Int = withContext(Dispatchers.IO) {
        val calendarId = targetCalendar(resolver) ?: throw NoCalendar()
        entries.forEach { entry ->
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, entry.title)
                put(CalendarContract.Events.EVENT_LOCATION, entry.location)
                put(CalendarContract.Events.DESCRIPTION, entry.notes)
                put(CalendarContract.Events.DTSTART, entry.start)
                put(CalendarContract.Events.DTEND, entry.end)
                put(CalendarContract.Events.ALL_DAY, if (entry.isAllDay) 1 else 0)
                // 종일 일정은 UTC 로 저장해야 캘린더가 날짜를 밀리지 않고 보여 준다.
                put(CalendarContract.Events.EVENT_TIMEZONE, if (entry.isAllDay) "UTC" else TimeZone.getDefault().id)
                put(CalendarContract.Events.HAS_ALARM, if (entry.reminderMinutes != null) 1 else 0)
            }
            val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values) ?: error("일정을 넣지 못했어요")
            entry.reminderMinutes?.let { minutes ->
                resolver.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, uri.lastPathSegment?.toLong())
                    put(CalendarContract.Reminders.MINUTES, minutes)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                })
            }
        }
        entries.size
    }

    /** 쓸 수 있는 캘린더 중 기본(primary)을 먼저, 없으면 첫 번째 */
    private fun targetCalendar(resolver: ContentResolver): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY)
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}"
        resolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, null, null)?.use { cursor ->
            var first: Long? = null
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                if (cursor.getInt(1) == 1) return id
                if (first == null) first = id
            }
            return first
        }
        return null
    }
}

/**
 * 캘린더에 넣기: 권한을 물은 뒤 넣는다. 돌려준 함수에 item 을 주면 그 일정만, null 이면 여행 기간과 모든 일정.
 */
@androidx.compose.runtime.Composable
fun rememberCalendarExport(viewModel: TripDetailViewModel): (com.joonsby.travelmate.core.model.ItineraryItem?) -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<com.joonsby.travelmate.core.model.ItineraryItem?, Boolean>?>(null) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val target = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (result.values.all { it }) scope.launch { viewModel.addToCalendar(context.contentResolver, target.first) }
        else viewModel.notice = "캘린더 접근이 꺼져 있어요. 설정 > 앱 > 여행짜자에서 캘린더를 허용해 주세요."
    }
    return { item ->
        val permissions = arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR)
        val granted = permissions.all {
            androidx.core.content.ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (granted) scope.launch { viewModel.addToCalendar(context.contentResolver, item) }
        else {
            pending = item to true
            launcher.launch(permissions)
        }
    }
}
