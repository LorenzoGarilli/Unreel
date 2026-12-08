package app.unreel.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.Kind
import app.unreel.data.Repo
import app.unreel.data.Settings
import app.unreel.data.Stats
import app.unreel.data.TargetApp
import app.unreel.data.formatDuration
import app.unreel.service.Diagnostics
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        setContent {
            UnreelTheme {
                Box(Modifier.fillMaxSize().background(Bg).systemBarsPadding()) {
                    App(resumeTick.intValue)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Repo.refresh()
        resumeTick.intValue++
    }
}

private enum class Screen { Home, Settings, Diagnostics }

@Composable
private fun App(resumeTick: Int) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    BackHandler(enabled = screen != Screen.Home) {
        screen = if (screen == Screen.Diagnostics) Screen.Settings else Screen.Home
    }
    when (screen) {
        Screen.Home -> HomeScreen(resumeTick, onSettings = { screen = Screen.Settings })
        Screen.Settings -> SettingsScreen(
            onBack = { screen = Screen.Home },
            onDiagnostics = { screen = Screen.Diagnostics },
        )
        Screen.Diagnostics -> DiagnosticsScreen(onBack = { screen = Screen.Settings })
    }
}

// ---------------------------------------------------------------- Home

private data class AppRow(val app: TargetApp, val pkg: String?)

@Composable
private fun HomeScreen(resumeTick: Int, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val settings by Repo.settings.collectAsState()
    val stats by Repo.stats.collectAsState()
    val enabled = remember(resumeTick) { Sys.isServiceEnabled(ctx) }
    val rows = remember(resumeTick) { AppCatalog.apps.map { AppRow(it, Sys.installedPackage(ctx, it)) } }
    val installed = rows.filter { it.pkg != null }
    val missing = rows.filter { it.pkg == null }
    var showDisclosure by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header(onSettings) }
        item {
            ProtectionCard(
                enabled = enabled,
                watching = installed.count { settings.isReelBlocked(it.app) || settings.isAppBlocked(it.app) },
                onEnable = { showDisclosure = true },
                onAppInfo = { Sys.openAppInfo(ctx) },
            )
        }
        item { StatsCard(stats, settings) }
        item { SectionTitle(stringResource(R.string.section_apps)) }
        items(installed, key = { it.app.id }) { AppCard(it, settings) }
        if (missing.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.section_other_apps)) }
            items(missing, key = { it.app.id }) { AppCard(it, settings) }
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
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = {
                Text(
                    stringResource(R.string.disclosure_body),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDisclosure = false
                    Sys.openAccessibilitySettings(ctx)
                }) { Text(stringResource(R.string.agree)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = Surface1,
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Brand, BrandDeep))),
            contentAlignment = Alignment.Center,
        ) { Text("U", fontWeight = FontWeight.Black, fontSize = 22.sp, color = Color.White) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.tagline), color = TextDim, fontSize = 13.sp)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = TextDim)
        }
    }
}

@Composable
private fun ProtectionCard(enabled: Boolean, watching: Int, onEnable: () -> Unit, onAppInfo: () -> Unit) {
    val bg = if (enabled) Brush.linearGradient(listOf(Color(0xFF123B2C), Color(0xFF17181E)))
    else Brush.linearGradient(listOf(Color(0xFF4A1620), Color(0xFF17181E)))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).padding(18.dp),
    ) {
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
            if (enabled) stringResource(R.string.protection_on_body, watching)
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

@Composable
private fun StatsCard(stats: Stats, settings: Settings) {
    val today = stats.today
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface1).padding(18.dp)) {
        Text(stringResource(R.string.stats_time), color = TextDim, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatDuration(stats.totalSeconds),
                fontSize = 40.sp, fontWeight = FontWeight.Black, color = Good,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${stringResource(R.string.today).lowercase()} +${formatDuration(today?.seconds ?: 0)}",
                color = TextDim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 9.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.stats_reels), stats.totalReels, today?.reels ?: 0, Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_apps), stats.totalApps, today?.apps ?: 0, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.last_7_days), color = TextDim, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        WeekChart(stats)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.estimate_note, settings.minutesPerReel, settings.minutesPerApp),
            color = TextDim, fontSize = 11.sp,
        )
    }
}

@Composable
private fun StatTile(label: String, total: Int, today: Int, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Surface2).padding(12.dp)) {
        Text(label, color = TextDim, fontSize = 12.sp)
        Text("$total", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("${stringResource(R.string.today)}: $today", color = TextDim, fontSize = 12.sp)
    }
}

@Composable
private fun WeekChart(stats: Stats) {
    val max = (stats.week.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(60L)
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.week.forEachIndexed { i, day ->
            val isToday = i == stats.week.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    val frac = day.seconds.toFloat() / max
                    val h = (size.height * frac).coerceAtLeast(if (day.seconds > 0) 6f else 3f)
                    drawRoundRect(
                        color = if (isToday) Good else Good.copy(alpha = 0.35f),
                        topLeft = Offset(size.width * 0.2f, size.height - h),
                        size = Size(size.width * 0.6f, h),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                }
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
    Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
}

@Composable
private fun AppCard(row: AppRow, settings: Settings) {
    val ctx = LocalContext.current
    val app = row.app
    val installed = row.pkg != null
    val icon = remember(row.pkg) { row.pkg?.let { Sys.icon(ctx, it) } }
    val alpha = if (installed) 1f else 0.5f
    val appBlocked = settings.isAppBlocked(app)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface1).padding(14.dp),
    ) {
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
                    Text(app.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Color.White.copy(alpha = alpha))
                    if (app.beta) {
                        Spacer(Modifier.width(6.dp))
                        Badge(stringResource(R.string.beta), TextDim)
                    }
                    if (appBlocked) {
                        Spacer(Modifier.width(6.dp))
                        Badge(stringResource(R.string.app_blocked_badge), Brand)
                    }
                }
                Text(
                    if (app.kind == Kind.SHORT_FORM_ONLY) stringResource(R.string.whole_app_feed)
                    else stringResource(R.string.block_section, app.sectionName),
                    color = TextDim, fontSize = 13.sp,
                )
            }
            if (app.kind == Kind.SHORTS_SECTION) {
                Switch(
                    checked = settings.isReelBlocked(app) || appBlocked,
                    enabled = !appBlocked,
                    onCheckedChange = { Repo.setReelBlocked(app, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Brand),
                )
            } else {
                Switch(
                    checked = appBlocked,
                    onCheckedChange = { Repo.setAppBlocked(app, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Brand),
                )
            }
        }
        if (app.kind == Kind.SHORTS_SECTION) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Surface2)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { Repo.setAppBlocked(app, !appBlocked) },
            ) {
                Icon(Icons.Filled.Lock, null, tint = if (appBlocked) Brand else TextDim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.block_app), color = if (appBlocked) Brand else TextDim, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = appBlocked,
                    onCheckedChange = { Repo.setAppBlocked(app, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Brand),
                )
            }
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text.uppercase(),
        color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------- Settings

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit, onDiagnostics: () -> Unit) {
    val s by Repo.settings.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(stringResource(R.string.settings), onBack)
        Spacer(Modifier.height(8.dp))
        Card {
            Text(stringResource(R.string.minutes_per_reel, s.minutesPerReel))
            Slider(
                value = s.minutesPerReel.toFloat(), onValueChange = { Repo.setMinutesPerReel(it.roundToInt()) },
                valueRange = 1f..15f, steps = 13,
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.minutes_per_app, s.minutesPerApp))
            Slider(
                value = s.minutesPerApp.toFloat(), onValueChange = { Repo.setMinutesPerApp(it.roundToInt()) },
                valueRange = 1f..30f, steps = 28,
            )
        }
        Spacer(Modifier.height(12.dp))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.show_toast), modifier = Modifier.weight(1f))
                Switch(checked = s.showToast, onCheckedChange = { Repo.setShowToast(it) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.clickable(onClick = onDiagnostics)) {
            Text(stringResource(R.string.diagnostics))
            Text(stringResource(R.string.diagnostics_sub), color = TextDim, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.reset_stats), color = Brand)
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.privacy_note), color = TextDim, fontSize = 12.sp)
        Text("v${appVersion()}", color = TextDim, fontSize = 12.sp)
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_confirm)) },
            confirmButton = {
                Button(
                    onClick = { Repo.resetStats(); confirmReset = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand),
                ) { Text(stringResource(R.string.reset)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
            containerColor = Surface1,
        )
    }
}

@Composable
private fun appVersion(): String {
    val ctx = LocalContext.current
    return remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface1).then(modifier).padding(16.dp),
    ) { content() }
}

// ---------------------------------------------------------------- Diagnostics

@Composable
private fun DiagnosticsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by Repo.settings.collectAsState()
    val snapshots by Diagnostics.snapshots.collectAsState()
    val log by Diagnostics.log.collectAsState()

    fun report(): String = buildString {
        appendLine("Unreel ${ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName} · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        appendLine()
        appendLine("== Events ==")
        log.forEach { appendLine(it) }
        snapshots.values.forEach { snap ->
            appendLine()
            val ver = try { ctx.packageManager.getPackageInfo(snap.pkg, 0).versionName } catch (_: Exception) { "?" }
            appendLine("== ${snap.pkg} $ver · detected=${snap.detected ?: "no"} ==")
            snap.lines.forEach { appendLine(it) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(stringResource(R.string.diag_title), onBack)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.diag_enable), modifier = Modifier.weight(1f))
                Switch(checked = s.diagnostics, onCheckedChange = {
                    Repo.setDiagnostics(it)
                    if (!it) Diagnostics.clear()
                })
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.diag_help), color = TextDim, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report())
                ctx.startActivity(Intent.createChooser(send, null))
            },
            enabled = snapshots.isNotEmpty() || log.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.diag_share))
        }
        Spacer(Modifier.height(12.dp))
        if (log.isNotEmpty()) {
            Card {
                Text(stringResource(R.string.diag_log), fontWeight = FontWeight.SemiBold)
                log.take(10).forEach { Text(it, color = TextDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (snapshots.isEmpty()) {
            Text(stringResource(R.string.diag_empty), color = TextDim)
        }
        snapshots.values.forEach { snap ->
            Card {
                val name = AppCatalog.forPackage(snap.pkg)?.name ?: snap.pkg
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(
                    snap.detected?.let { stringResource(R.string.diag_detected, it) } ?: stringResource(R.string.diag_not_detected),
                    color = if (snap.detected != null) Good else TextDim, fontSize = 13.sp,
                )
                Spacer(Modifier.height(6.dp))
                snap.lines.take(40).forEach {
                    Text(it, color = TextDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
