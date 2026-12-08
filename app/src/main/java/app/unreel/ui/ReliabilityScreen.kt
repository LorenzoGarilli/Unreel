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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.Oem
import app.unreel.data.Repo
import app.unreel.data.ReliabilityStep

/**
 * "Keep Unreel running": the few settings that stop aggressive battery managers (Xiaomi & co.)
 * from killing the accessibility service. Each step opens the right screen of the maker's OS;
 * the battery step shows a check when Android reports the exemption.
 */
@Composable
fun ReliabilityScreen(resumeTick: Int, onBack: () -> Unit, oem: Oem = Sys.oem) {
    val ctx = LocalContext.current
    // Re-read when coming back from the system settings.
    val batteryOk = remember(resumeTick) { Sys.ignoresBatteryOptimizations(ctx) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(stringResource(R.string.reliability_title), onBack)
        Text(
            if (oem == Oem.OTHER) stringResource(R.string.reliability_intro_generic)
            else stringResource(R.string.reliability_intro, oem.label),
            color = TextDim, fontSize = 14.sp, lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            oem.steps.forEachIndexed { i, step ->
                when (step) {
                    ReliabilityStep.BATTERY -> StepCard(
                        number = i + 1,
                        title = stringResource(R.string.step_battery_title),
                        body = stringResource(if (oem == Oem.OTHER) R.string.step_battery_desc_list else R.string.step_battery_desc),
                        done = batteryOk,
                        onOpen = { Sys.openBatteryStep(ctx, oem) },
                    )
                    ReliabilityStep.AUTOSTART -> StepCard(
                        number = i + 1,
                        title = stringResource(R.string.step_autostart_title),
                        body = stringResource(R.string.step_autostart_desc),
                        onOpen = { Sys.openAutostart(ctx, oem) },
                    )
                    // Nothing to open: recents can't be shown programmatically.
                    ReliabilityStep.LOCK_RECENTS -> StepCard(
                        number = i + 1,
                        title = stringResource(R.string.step_lock_title),
                        body = stringResource(R.string.step_lock_desc),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { Repo.reliabilityDone = true; onBack() },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.reliability_done_button), fontSize = 16.sp) }
    }
}

@Composable
private fun StepCard(number: Int, title: String, body: String, done: Boolean = false, onOpen: (() -> Unit)? = null) {
    Card(padding = 16.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (done) Good.copy(alpha = 0.18f) else Surface2),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.size(16.dp))
                else Text("$number", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDim)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (done) stringResource(R.string.step_battery_done) else body,
                    color = if (done) Good else TextDim, fontSize = 13.sp, lineHeight = 18.sp,
                )
                if (onOpen != null && !done) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.open), color = Color.White) }
                }
            }
        }
    }
}
