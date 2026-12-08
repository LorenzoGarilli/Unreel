package app.unreel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.DayStat
import app.unreel.data.Repo
import app.unreel.data.formatDuration
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsScreen(onBack: () -> Unit) {
    val stats by Repo.stats.collectAsState()
    val settings by Repo.settings.collectAsState()
    val today = stats.today
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(stringResource(R.string.stats_title), onBack)
        Spacer(Modifier.height(8.dp))
        Card(padding = 18.dp) {
            Text(stringResource(R.string.stats_time_total), color = TextDim, fontSize = 13.sp)
            Text(formatDuration(stats.totalSeconds), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Good)
            if (stats.totalReels + stats.totalApps == 0) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.stats_empty_body), color = TextDim, fontSize = 14.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(stringResource(R.string.today), formatDuration(today?.seconds ?: 0), null, Modifier.weight(1f))
                StatTile(stringResource(R.string.stats_reels), "${stats.totalReels}", today?.reels, Modifier.weight(1f))
                StatTile(stringResource(R.string.stats_apps), "${stats.totalApps}", today?.apps, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(padding = 18.dp) {
            Text(stringResource(R.string.last_7_days), color = TextDim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            WeekChart(stats.week)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.estimate_note, settings.secondsPerReel, settings.minutesPerApp),
            color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, today: Int?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Surface2).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // Durations like "3 min 20 s" may need two lines in a narrow tile: never cut them.
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
        if (today != null) Text("+$today ${stringResource(R.string.today).lowercase()}", color = TextDim, fontSize = 12.sp, maxLines = 1)
    }
}

/** Compact labels for the bars: "40s", "3m", "1h 20". */
private fun shortDuration(seconds: Long): String {
    val m = seconds / 60
    return when {
        m == 0L -> "${seconds}s"
        m < 60 -> "${m}m"
        else -> "${m / 60}h${if (m % 60 >= 10) " ${m % 60}" else ""}"
    }
}

@Composable
private fun WeekChart(week: List<DayStat>) {
    val max = (week.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(60L)
    val barMax = 96
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        week.forEachIndexed { i, day ->
            val isToday = i == week.lastIndex
            val frac = day.seconds.toFloat() / max
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (day.seconds > 0) {
                    Text(shortDuration(day.seconds), fontSize = 10.sp, color = if (isToday) Good else TextDim, maxLines = 1)
                    Spacer(Modifier.height(2.dp))
                }
                Box(
                    Modifier.fillMaxWidth(0.62f)
                        .height((barMax * frac).coerceAtLeast(3f).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(if (isToday) Good else Good.copy(alpha = 0.35f)),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    color = if (isToday) Color.White else TextDim, fontSize = 11.sp,
                )
            }
        }
    }
}
