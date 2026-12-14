package com.nijatva.launcher.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * At a Glance.
 *
 * The block at the top of a Pixel home screen: the time, the date, and the next thing the phone
 * is going to do on its own.
 *
 * What it shows, and what it deliberately does not:
 *
 *   time and date    always, no permission
 *   next alarm       from AlarmManager.getNextAlarmClock, no permission
 *   calendar         NOT shown. It needs READ_CALENDAR, the launcher's permission class does not
 *                    allow it, and adding a permission to show a line of text is the wrong trade.
 *   weather          NOT shown. It needs a network call and a provider key.
 *
 * Tapping it opens the clock app, which is where an alarm is changed. A block that shows the next
 * alarm and does nothing when tapped is a block that will annoy people by the second week.
 */
@Composable
fun AtAGlance(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val context = LocalContext.current

    // Re-read on every recomposition rather than caching: the launcher recomposes when the clock
    // ticks, and a cached alarm would keep saying 07:00 after it was cancelled.
    val time = DateFormat.getTimeFormat(context).format(Date())
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
    val alarm = remember { nextAlarm(context) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = time,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = date,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (alarm != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Alarm",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = alarm,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * The next alarm, formatted the way the phone formats times, or null when there is none.
 *
 * getNextAlarmClock needs no permission and returns null on a phone that has no alarm set, which
 * is the common case — so the caller shows nothing rather than an empty slot.
 */
private fun nextAlarm(context: Context): String? = runCatching {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val info = manager.nextAlarmClock ?: return null
    val at = info.triggerTime
    // An alarm more than a day away is shown with its day; otherwise just the time.
    val withinADay = at - System.currentTimeMillis() < 24L * 60 * 60 * 1000
    val pattern = if (withinADay) "HH:mm" else "EEE HH:mm"
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(at))
}.getOrNull()

/** Opens the clock app, which is where an alarm is set or cancelled. */
fun openClock(context: Context) {
    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
