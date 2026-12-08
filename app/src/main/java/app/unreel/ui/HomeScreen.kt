package app.unreel.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.DayStat
import app.unreel.data.Kind
import app.unreel.data.Mode
import app.unreel.data.Repo
import app.unreel.data.Settings
import app.unreel.data.Stats
import app.unreel.data.TargetApp
import app.unreel.data.formatDuration
import java.time.format.TextStyle
import java.util.Locale

data class AppRow(val app: TargetApp, val pkg: String?)

@Composable
fun HomeScreen(resumeTick: Int, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val settings by Repo.settings.collectAsState()
    val stats by Repo.stats.collectAsState()
    val enabled = remember(resumeTick) { Sys.isServiceEnabled(ctx) }
    val rows = remember(resumeTick) { AppCatalog.apps.map { AppRow(it, Sys.installedPackage(ctx, it)) } }
    val installed = rows.filter { it.pkg != null }
    val missing = rows.filter { it.pkg == null }
    var showDisclosure by remember { mutableStateOf(false) }
    var showMissing by rememberSaveable { mutableStateOf(false) }
    var notifGranted by remember(resumeTick) { mutableStateOf(Sys.canNotify(ctx)) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifGranted = granted
        Repo.notifAsked = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header(onSettings) }
        item {
            ProtectionCard(
                enabled = enabled,
                watching = installed.count { settings.modeOf(it.app) != Mode.FREE },
                onEnable = { showDisclosure = true },
                onAppInfo = { Sys.openAppInfo(ctx) },
            )
        }
        if (enabled && settings.alertWhenOff && !notifGranted) {
            item {
                AlertCard(
                    onAllow = {
                        // After a permanent "deny" Android won't show the prompt again: open settings instead.
                        if (Repo.notifAsked && Build.VERSION.SDK_INT >= 33) Sys.openNotificationSettings(ctx)
                        else askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onDismiss = { Repo.setAlertWhenOff(false) },
                )
            }
        }
        item { StatsCard(stats, settings) }
        item { SectionTitle(stringResource(R.string.section_apps)) }
        items(installed, key = { it.app.id }) { AppCard(it, settings) }
        if (missing.isNotEmpty()) {
            item {
                val rot by animateFloatAsState(if (showMissing) 180f else 0f, label = "arrow")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { showMissing = !showMissing }.padding(vertical = 10.dp, horizontal = 4.dp),
                ) {
                    Text(
                        stringResource(R.string.section_other_apps_count, missing.size),
                        color = TextDim, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = TextDim, modifier = Modifier.rotate(rot))
                }
            }
            if (showMissing) items(missing, key = { it.app.id }) { AppCard(it, settings) }
        }
        item {
            Text(
                stringResource(R.string.privacy_note),
                color = TextDim, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
        }
    }

    if (showDisclosure) {
        DisclosureDialog(
            onAgree = { showDisclosure = false; Sys.openAccessibilitySettings(ctx) },
            onDismiss = { showDisclosure = false },
        )
    }
}

@Composable
private fun AlertCard(onAllow: () -> Unit, onDismiss: () -> Unit) {
    Card(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, null, tint = Brand, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.alert_card_title), fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.alert_card_body), color = TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onAllow) { Text(stringResource(R.string.allow)) }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.no_thanks), color = TextDim) }
        }
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        AppLogo(40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.tagline), color = TextDim, fontSize = 13.sp)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = TextDim)
        }
    }
}

@Composable
private fun ProtectionCard(enabled: Boolean, watching: Int, onEnable: () -> Unit, onAppInfo: () -> Unit) {
    val bg = if (enabled) Brush.linearGradient(listOf(Color(0xFF123B2C), Surface1))
    else Brush.linearGradient(listOf(Color(0xFF4A1620), Surface1))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (enabled) Good else Brand))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(if (enabled) R.string.protection_on_title else R.string.protection_off_title),
                fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (enabled) pluralStringResource(R.plurals.protection_on_body, watching, watching)
            else stringResource(R.string.protection_off_body),
            color = TextDim, fontSize = 14.sp,
        )
        if (!enabled) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onEnable) { Text(stringResource(R.string.enable_button)) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onAppInfo) { Text(stringResource(R.string.open_app_info), color = TextDim) }
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.restricted_hint), color = TextDim, fontSize = 12.sp)
        }
    }
}

/** A tangible comparison for the time saved ("≈ 4 films"), or null when it's too little. */
@Composable
private fun equivalent(seconds: Long): String? {
    val min = (seconds / 60).toInt()
    return when {
        min < 10 -> null
        min < 90 -> (min / 2).let { pluralStringResource(R.plurals.eq_pages, it, it) }
        min < 360 -> (min / 45).let { pluralStringResource(R.plurals.eq_episodes, it, it) }
        else -> (min / 120).let { pluralStringResource(R.plurals.eq_films, it, it) }
    }
}

@Composable
private fun StatsCard(stats: Stats, settings: Settings) {
    val today = stats.today
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface1).padding(18.dp)) {
        if (stats.totalReels + stats.totalApps == 0) {
            Text(stringResource(R.string.stats_time), color = TextDim, fontSize = 13.sp)
            Text("0 min", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Good.copy(alpha = 0.5f))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.stats_empty_title), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.stats_empty_body), color = TextDim, fontSize = 14.sp)
            return@Column
        }
        Text(stringResource(R.string.stats_time), color = TextDim, fontSize = 13.sp)
        Text(formatDuration(stats.totalSeconds), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Good)
        equivalent(stats.totalSeconds)?.let { Text(it, color = Color.White, fontSize = 14.sp) }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.today), formatDuration(today?.seconds ?: 0), null, Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_reels), "${stats.totalReels}", today?.reels, Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_apps), "${stats.totalApps}", today?.apps, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.last_7_days), color = TextDim, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        WeekChart(stats.week)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.estimate_note, settings.minutesPerReel, settings.minutesPerApp),
            color = TextDim, fontSize = 11.sp,
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, today: Int?, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Surface2).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (today != null) Text("+$today ${stringResource(R.string.today).lowercase()}", color = TextDim, fontSize = 12.sp, maxLines = 1)
    }
}

private fun shortMinutes(seconds: Long): String {
    val m = seconds / 60
    return if (m < 60) "${m}m" else "${m / 60}h${if (m % 60 >= 10) " ${m % 60}" else ""}"
}

@Composable
private fun WeekChart(week: List<DayStat>) {
    val max = (week.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(60L)
    val barMax = 76
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        week.forEachIndexed { i, day ->
            val isToday = i == week.lastIndex
            val frac = day.seconds.toFloat() / max
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (day.seconds >= 60) {
                    Text(shortMinutes(day.seconds), fontSize = 10.sp, color = if (isToday) Good else TextDim, maxLines = 1)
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

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp).semantics { heading() },
    )
}

@Composable
fun AppCard(row: AppRow, settings: Settings, interactive: Boolean = true) {
    val ctx = LocalContext.current
    val app = row.app
    val installed = row.pkg != null
    val icon = remember(row.pkg) { row.pkg?.let { Sys.icon(ctx, it) } }
    val mode = settings.modeOf(app)
    val textAlpha = if (installed) 1f else 0.55f

    Card(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Image(icon, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
            } else {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Surface2),
                    contentAlignment = Alignment.Center,
                ) { Text(app.name.take(1), fontWeight = FontWeight.Bold, color = TextDim) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Color.White.copy(alpha = textAlpha))
                    if (app.beta) {
                        Spacer(Modifier.width(6.dp))
                        Badge(stringResource(R.string.beta), TextDim)
                    }
                }
                Text(
                    when {
                        mode == Mode.BLOCKED -> stringResource(R.string.state_blocked)
                        mode == Mode.NO_REELS -> stringResource(R.string.state_no_reels, app.sectionName)
                        app.kind == Kind.SHORT_FORM_ONLY -> stringResource(R.string.whole_app_feed)
                        else -> stringResource(R.string.state_free)
                    },
                    color = when (mode) { Mode.BLOCKED -> Brand; Mode.NO_REELS -> Good; else -> TextDim },
                    fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val options = buildList {
            add(Mode.FREE to stringResource(R.string.mode_free))
            if (app.kind == Kind.SHORTS_SECTION) add(Mode.NO_REELS to stringResource(R.string.mode_no_reels, app.sectionName))
            add(Mode.BLOCKED to stringResource(R.string.mode_blocked))
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (m, label) ->
                val active = when (m) { Mode.FREE -> Surface2.copy(alpha = 1f); Mode.NO_REELS -> Good; Mode.BLOCKED -> Brand }
                SegmentedButton(
                    selected = mode == m,
                    onClick = { if (interactive) Repo.setMode(app, m) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = if (m == Mode.FREE) Color(0xFF3A3D48) else active,
                        activeContentColor = if (m == Mode.NO_REELS) Bg else Color.White,
                        activeBorderColor = Color.Transparent,
                        inactiveContainerColor = Surface2,
                        inactiveContentColor = TextDim,
                        inactiveBorderColor = Color.Transparent,
                    ),
                    icon = {},
                ) {
                    Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (mode == m) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}
