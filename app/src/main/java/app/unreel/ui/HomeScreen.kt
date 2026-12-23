package app.unreel.ui

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableLongStateOf
import java.util.Date
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import app.unreel.data.TargetApp
import app.unreel.data.formatDuration
import app.unreel.service.UnreelAccessibilityService
import kotlinx.coroutines.delay

data class AppRow(val app: TargetApp, val pkg: String?)

/** What the main button shows. */
enum class Power { ON, PAUSED, OFF, STOPPED }

@Composable
fun HomeScreen(
    resumeTick: Int,
    onSettings: () -> Unit,
    onStats: () -> Unit,
    onApp: (String) -> Unit,
    onReliability: () -> Unit,
) {
    val ctx = LocalContext.current
    val settings by Repo.settings.collectAsState()
    val stats by Repo.stats.collectAsState()
    val enabled = remember(resumeTick) { Sys.isServiceEnabled(ctx) }
    val running by UnreelAccessibilityService.runningState.collectAsState()
    // Enabled in settings but not bound: the system killed the service (battery saver, "clear
    // recents", a crash) and won't rebind it until it is toggled. Wait a moment before saying so,
    // since right after the app starts the system may still be binding it.
    var graceOver by remember(resumeTick) { mutableStateOf(false) }
    LaunchedEffect(resumeTick) { delay(1500); graceOver = true }
    // Ticks once a second only while paused, so the countdown moves and the button turns green
    // again by itself when the pause ends.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.pausedUntil, resumeTick) {
        now = System.currentTimeMillis()
        while (now < settings.pausedUntil) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val power = when {
        !enabled -> Power.OFF
        !running && graceOver -> Power.STOPPED
        settings.isPaused(now) -> Power.PAUSED
        else -> Power.ON
    }
    var showPause by remember { mutableStateOf(false) }
    // A switch that relaxes a block waits for confirmation, like the pause.
    var loosen by remember { mutableStateOf<Pair<TargetApp, Mode>?>(null) }
    fun changeMode(row: AppRow, to: Mode) {
        // Apps that aren't installed have nothing to protect: no need to slow you down.
        if (row.pkg != null && loosens(settings.modeOf(row.app), to)) loosen = row.app to to
        else Repo.setMode(row.app, to)
    }
    val protecting = power == Power.ON
    val rows = remember(resumeTick) { AppCatalog.apps.map { AppRow(it, Sys.installedPackage(ctx, it)) } }
    val installed = rows.filter { it.pkg != null }
    val missing = rows.filter { it.pkg == null }
    var showDisclosure by remember { mutableStateOf(false) }
    var guideDone by remember(resumeTick) { mutableStateOf(Repo.reliabilityDone) }
    var showMissing by rememberSaveable { mutableStateOf(false) }
    var notifGranted by remember(resumeTick) { mutableStateOf(Sys.canNotify(ctx)) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifGranted = granted
        Repo.notifAsked = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Header(onSettings) }
        item {
            PowerButton(
                power = power,
                pausedUntil = settings.pausedUntil,
                now = now,
                onClick = {
                    when (power) {
                        Power.ON -> showPause = true
                        Power.PAUSED -> Repo.resume()
                        Power.OFF -> showDisclosure = true
                        Power.STOPPED -> Sys.openAccessibilitySettings(ctx)
                    }
                },
            )
        }
        item { TodayRow(stats.today, onStats) }
        // On phones known to kill background services, suggest the guide once; after the service
        // was actually killed, always.
        if (power == Power.STOPPED || (enabled && Sys.oem.aggressive && !guideDone)) {
            item {
                ReliabilityRow(
                    urgent = power == Power.STOPPED,
                    onOpen = onReliability,
                    onDismiss = { Repo.reliabilityDone = true; guideDone = true },
                )
            }
        }
        if (enabled && settings.alertWhenOff && !notifGranted) {
            item {
                NotifRow(
                    onAllow = {
                        // After a permanent "deny" Android won't show the prompt again: open settings instead.
                        if (Repo.notifAsked && Build.VERSION.SDK_INT >= 33) Sys.openNotificationSettings(ctx)
                        else askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onDismiss = { Repo.setAlertWhenOff(false) },
                )
            }
        }
        item { SectionTitle(stringResource(if (protecting) R.string.section_apps else R.string.section_apps_inactive)) }
        items(installed, key = { it.app.id }) { row ->
            AppListItem(row, settings, onClick = { onApp(row.app.id) }, active = protecting, onModeChange = { changeMode(row, it) })
        }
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
                        color = TextDim, fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = TextDim, modifier = Modifier.rotate(rot))
                }
            }
            if (showMissing) items(missing, key = { it.app.id }) { row ->
                AppListItem(row, settings, onClick = { onApp(row.app.id) }, active = protecting, onModeChange = { changeMode(row, it) })
            }
        }
    }

    if (showDisclosure) {
        DisclosureDialog(
            onAgree = { showDisclosure = false; Sys.openAccessibilitySettings(ctx) },
            onDismiss = { showDisclosure = false },
        )
    }
    loosen?.let { (app, to) ->
        LoosenDialog(
            app, to,
            onConfirm = { Repo.setMode(app, to); loosen = null },
            onDismiss = { loosen = null },
        )
    }
    if (showPause) {
        PauseDialog(
            onPause = { minutes -> showPause = false; Repo.pauseFor(minutes) },
            onDismiss = { showPause = false },
        )
    }
}

/**
 * Pausing is a moment of temptation: a few seconds of wait before the choices appear, and the
 * pause always ends by itself.
 */
@Composable
private fun PauseDialog(onPause: (minutes: Int) -> Unit, onDismiss: () -> Unit) {
    val wait = rememberCountdown()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pause_title)) },
        text = {
            Column {
                Text(stringResource(R.string.pause_body), color = TextDim)
                Spacer(Modifier.height(16.dp))
                if (wait > 0) {
                    FrictionWait(wait)
                } else {
                    // Stacked full-width buttons: side by side they don't fit narrow dialogs.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PAUSE_OPTIONS.forEach { (minutes, label) ->
                            OutlinedButton(onClick = { onPause(minutes) }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(label), color = Color.White)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = Surface1,
    )
}

private val PAUSE_OPTIONS = listOf(5 to R.string.pause_5, 15 to R.string.pause_15, 60 to R.string.pause_60)

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        AppLogo(28.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = TextDim)
        }
    }
}

/** The big round on/pause button, with what it means right below. */
@Composable
private fun PowerButton(power: Power, pausedUntil: Long, now: Long, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val accent by animateColorAsState(
        when (power) { Power.ON -> Good; Power.PAUSED -> TextDim; else -> Brand }, label = "accent",
    )
    val fill by animateColorAsState(
        when (power) {
            Power.ON -> Color(0xFF12301F)
            Power.PAUSED -> Surface1
            else -> Color(0xFF34141B)
        },
        label = "fill",
    )
    val title = stringResource(
        when (power) {
            Power.ON -> R.string.power_on_title
            Power.PAUSED -> R.string.power_paused_title
            Power.OFF -> R.string.power_off_title
            Power.STOPPED -> R.string.power_stopped_title
        },
    )
    val subtitle = when (power) {
        Power.ON -> stringResource(R.string.power_on_sub)
        Power.PAUSED -> stringResource(
            R.string.power_paused_sub,
            DateFormat.getTimeFormat(ctx).format(Date(pausedUntil)),
            // Round up: "1 min" left until the very last minute, then seconds.
            formatDuration(((pausedUntil - now).coerceAtLeast(0) + 999) / 1000),
        )
        Power.OFF -> stringResource(R.string.power_off_sub)
        Power.STOPPED -> stringResource(R.string.power_stopped_sub)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(136.dp).clip(CircleShape).background(fill)
                .border(BorderStroke(3.dp, accent.copy(alpha = 0.8f)), CircleShape)
                .clickable(role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
                .semantics { contentDescription = "$title. $subtitle" },
        ) {
            PowerGlyph(accent, Modifier.size(52.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (power == Power.PAUSED) Color.White else accent)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center)
        val hint = when (power) {
            Power.OFF -> R.string.restricted_hint
            else -> null
        }
        if (hint != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(hint), color = TextDim, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/** The classic power symbol: an open ring with a bar through the gap. */
@Composable
fun PowerGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.11f
        val inset = stroke / 2 + size.minDimension * 0.06f
        drawArc(
            color = color, startAngle = -60f, sweepAngle = 300f, useCenter = false,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color, strokeWidth = stroke, cap = StrokeCap.Round,
            start = Offset(size.width / 2, stroke / 2), end = Offset(size.width / 2, size.height * 0.45f),
        )
    }
}

@Composable
private fun TodayRow(today: DayStat?, onClick: () -> Unit) {
    val reels = today?.reels ?: 0
    val apps = today?.apps ?: 0
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.today_saved), color = TextDim, fontSize = 13.sp)
            Text(
                formatDuration(today?.seconds ?: 0), fontSize = 30.sp, fontWeight = FontWeight.Black,
                color = if (reels + apps == 0) TextDim else Good,
            )
            Text(
                when {
                    reels + apps == 0 -> stringResource(R.string.today_none)
                    // Say where the minutes come from: blocked app launches count much more than reels.
                    apps == 0 -> pluralStringResource(R.plurals.today_reels, reels, reels)
                    else -> pluralStringResource(R.plurals.today_reels, reels, reels) + " · " +
                        pluralStringResource(R.plurals.today_apps, apps, apps)
                },
                color = TextDim, fontSize = 13.sp,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.stats_title), tint = TextDim)
    }
}

@Composable
private fun NotifRow(onAllow: () -> Unit, onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Icon(Icons.Filled.Notifications, null, tint = TextDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.notif_row), fontSize = 14.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAllow) { Text(stringResource(R.string.allow), color = Brand) }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.no_thanks), tint = TextDim, modifier = Modifier.size(18.dp))
        }
    }
}

/** Opens the "keep Unreel running" guide. Not dismissible while the service is actually stopped. */
@Composable
private fun ReliabilityRow(urgent: Boolean, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp).height(48.dp),
    ) {
        Icon(
            if (urgent) Icons.Filled.Warning else Icons.Filled.Info, null,
            tint = if (urgent) Brand else TextDim, modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.reliability_row), fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (urgent) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextDim, modifier = Modifier.padding(end = 12.dp))
        } else {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.no_thanks), tint = TextDim, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, color = TextDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.padding(top = 16.dp, start = 4.dp, bottom = 2.dp).semantics { heading() },
    )
}

@Composable
private fun AppIcon(row: AppRow, size: androidx.compose.ui.unit.Dp) {
    val ctx = LocalContext.current
    val icon = remember(row.pkg) { row.pkg?.let { Sys.icon(ctx, it) } }
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.25f)))
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.25f)).background(Surface2),
            contentAlignment = Alignment.Center,
        ) { Text(row.app.name.take(1), fontWeight = FontWeight.Bold, color = TextDim) }
    }
}

/** What an app's mode means, in a few words. */
@Composable
fun stateLabel(app: TargetApp, mode: Mode): String = when {
    mode == Mode.BLOCKED -> stringResource(R.string.state_blocked)
    mode == Mode.NO_REELS -> stringResource(R.string.state_no_reels, app.sectionName)
    app.kind == Kind.SHORT_FORM_ONLY -> stringResource(R.string.whole_app_feed)
    else -> stringResource(R.string.state_free)
}

/**
 * One compact row per app: the switch turns blocking on/off, the row opens the details.
 * With [onClick] null it is a non-interactive preview (onboarding).
 */
@Composable
fun AppListItem(
    row: AppRow,
    settings: Settings,
    onClick: (() -> Unit)?,
    /** False while protection is off or paused: the chosen modes are shown, but greyed out. */
    active: Boolean = true,
    onModeChange: (Mode) -> Unit = { Repo.setMode(row.app, it) },
) {
    val app = row.app
    val mode = settings.modeOf(app)
    val interactive = onClick != null
    val alpha = if (row.pkg != null || !interactive) 1f else 0.55f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        AppIcon(row, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White.copy(alpha = alpha))
                if (app.beta) {
                    Spacer(Modifier.width(6.dp))
                    Badge(stringResource(R.string.beta), TextDim)
                }
            }
            Text(
                stateLabel(app, mode), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (!active) TextDim else when (mode) { Mode.BLOCKED -> Brand; Mode.NO_REELS -> Good; else -> TextDim },
            )
        }
        Switch(
            checked = mode != Mode.FREE,
            onCheckedChange = if (!interactive) null else { on ->
                val blockMode = if (app.kind == Kind.SHORT_FORM_ONLY) Mode.BLOCKED else Mode.NO_REELS
                onModeChange(if (on) blockMode else Mode.FREE)
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = if (!active) TextDim.copy(alpha = 0.45f) else if (mode == Mode.BLOCKED) Brand else Good,
                checkedThumbColor = Color.White,
            ),
        )
    }
}

/** App icon, exposed for the details screen. */
@Composable
fun AppIconLarge(row: AppRow) = AppIcon(row, 48.dp)
