package app.unreel.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.Mode
import app.unreel.data.TargetApp

/** Seconds to wait before any choice that weakens protection (pause, unblocking an app). */
const val FRICTION_SECONDS = 5

/** Counts down from [seconds] to 0, once a second, from the moment it enters the composition. */
@Composable
fun rememberCountdown(seconds: Int = FRICTION_SECONDS): Int {
    var left by remember { mutableIntStateOf(seconds) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            kotlinx.coroutines.delay(1000)
            left--
        }
    }
    return left
}

/** "Take a moment… you can choose in 3 s", shown in place of the choices while waiting. */
@Composable
fun FrictionWait(left: Int) {
    Text(
        stringResource(R.string.pause_wait, left), color = TextDim, fontSize = 13.sp,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    )
}

private fun Mode.strictness() = when (this) { Mode.FREE -> 0; Mode.NO_REELS -> 1; Mode.BLOCKED -> 2 }

/** True if going from [from] to [to] lets more short videos through. */
fun loosens(from: Mode, to: Mode) = to.strictness() < from.strictness()

/** Title of a mode as shown in the app details ("Free", "No Shorts", "Blocked"). */
@Composable
fun modeTitle(app: TargetApp, mode: Mode): String = when (mode) {
    Mode.FREE -> stringResource(R.string.mode_free)
    Mode.NO_REELS -> stringResource(R.string.mode_no_reels, app.sectionName)
    Mode.BLOCKED -> stringResource(R.string.mode_blocked)
}

/**
 * Asks for confirmation, after a short wait, before an app's block is relaxed: the same
 * moment of temptation as pausing, so the same friction.
 */
@Composable
fun LoosenDialog(app: TargetApp, to: Mode, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val left = rememberCountdown()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.loosen_title, app.name)) },
        text = {
            Column {
                Text(stringResource(R.string.loosen_body, app.name, modeTitle(app, to)), color = TextDim)
                if (left > 0) {
                    Spacer(Modifier.height(8.dp))
                    FrictionWait(left)
                }
            }
        },
        confirmButton = {
            if (left == 0) TextButton(onClick = onConfirm) { Text(stringResource(R.string.loosen_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = Surface1,
    )
}
