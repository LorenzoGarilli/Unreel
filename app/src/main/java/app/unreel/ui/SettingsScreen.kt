package app.unreel.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.Repo
import app.unreel.service.Diagnostics
import kotlin.math.roundToInt

private val sliderColors @Composable get() = SliderDefaults.colors(
    thumbColor = Color.White, activeTrackColor = Good, inactiveTrackColor = Surface2,
)

@Composable
fun SettingsScreen(onBack: () -> Unit, onDiagnostics: () -> Unit, onReliability: () -> Unit) {
    val s by Repo.settings.collectAsState()
    val ctx = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(stringResource(R.string.settings), onBack)
        SettingsSection(stringResource(R.string.section_general))
        Card {
            SwitchRow(stringResource(R.string.show_toast), s.showToast, { Repo.setShowToast(it) })
            SwitchRow(
                stringResource(R.string.alert_card_title), s.alertWhenOff, { Repo.setAlertWhenOff(it) },
                subtitle = stringResource(R.string.alert_setting_sub),
            )
        }
        Spacer(Modifier.height(12.dp))
        NavCard(stringResource(R.string.reliability_title), stringResource(R.string.reliability_sub), onReliability)

        SettingsSection(stringResource(R.string.section_advanced))
        Card {
            Text(stringResource(R.string.estimate_title), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.estimate_help), color = TextDim, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.seconds_per_reel, s.secondsPerReel))
            // No steps: tick marks only add noise. Values snap by rounding instead.
            Slider(
                value = s.secondsPerReel.toFloat(),
                onValueChange = { Repo.setSecondsPerReel((it / 5).roundToInt() * 5) },
                valueRange = 5f..60f, colors = sliderColors,
            )
            Text(stringResource(R.string.minutes_per_app, s.minutesPerApp))
            Slider(
                value = s.minutesPerApp.toFloat(), onValueChange = { Repo.setMinutesPerApp(it.roundToInt()) },
                valueRange = 1f..30f, colors = sliderColors,
            )
        }
        Spacer(Modifier.height(12.dp))
        NavCard(stringResource(R.string.diagnostics), stringResource(R.string.diagnostics_sub), onDiagnostics)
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
private fun SettingsSection(title: String) {
    Text(
        title, color = TextDim, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A card that opens another screen. */
@Composable
private fun NavCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title)
                Text(subtitle, color = TextDim, fontSize = 13.sp)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextDim)
        }
    }
}

@Composable
private fun appVersion(): String {
    val ctx = LocalContext.current
    return remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" }
}

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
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
            SwitchRow(stringResource(R.string.diag_enable), s.diagnostics, {
                Repo.setDiagnostics(it)
                if (!it) Diagnostics.clear()
            })
            SwitchRow(
                stringResource(R.string.diag_labels), s.diagLabels, { Repo.setDiagLabels(it) },
                subtitle = stringResource(R.string.diag_labels_sub),
            )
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
        if (snapshots.isEmpty()) Text(stringResource(R.string.diag_empty), color = TextDim)
        snapshots.values.forEach { snap ->
            Card {
                Text(AppCatalog.forPackage(snap.pkg)?.name ?: snap.pkg, fontWeight = FontWeight.SemiBold)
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
