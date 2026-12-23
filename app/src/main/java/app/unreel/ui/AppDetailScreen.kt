package app.unreel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.Kind
import app.unreel.data.Mode
import app.unreel.data.Repo

/** One app: the three modes spelled out, so it's clear what each one does. */
@Composable
fun AppDetailScreen(appId: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = AppCatalog.byId(appId) ?: run {
        LaunchedEffect(appId) { onBack() }
        return
    }
    val row = remember(appId) { AppRow(app, Sys.installedPackage(ctx, app)) }
    val settings by Repo.settings.collectAsState()
    val mode = settings.modeOf(app)
    var loosen by remember { mutableStateOf<Mode?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar(app.name, onBack)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            AppIconLarge(row)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stateLabel(app, mode), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = when (mode) { Mode.BLOCKED -> Brand; Mode.NO_REELS -> Good; else -> TextDim })
                if (row.pkg == null) Text(stringResource(R.string.app_not_installed), color = TextDim, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(20.dp))

        val options = buildList {
            add(Triple(Mode.FREE, stringResource(R.string.mode_free), stringResource(R.string.mode_free_desc, app.name)))
            if (app.kind == Kind.SHORTS_SECTION) {
                add(Triple(Mode.NO_REELS, stringResource(R.string.mode_no_reels, app.sectionName),
                    stringResource(R.string.mode_no_reels_desc, app.sectionName, app.name)))
            }
            add(Triple(Mode.BLOCKED, stringResource(R.string.mode_blocked), stringResource(R.string.mode_blocked_desc, app.name)))
        }
        Column(Modifier.selectableGroup()) {
            options.forEach { (m, title, desc) ->
                val selected = mode == m
                val accent = when (m) { Mode.FREE -> TextDim; Mode.NO_REELS -> Good; Mode.BLOCKED -> Brand }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Surface1)
                        .border(2.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(16.dp))
                        .selectable(selected = selected, role = Role.RadioButton, onClick = {
                            if (row.pkg != null && loosens(mode, m)) loosen = m else Repo.setMode(app, m)
                        })
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                    RadioButton(
                        selected = selected, onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = accent, unselectedColor = TextDim),
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(desc, color = TextDim, fontSize = 13.sp)
                    }
                }
            }
        }
        if (app.beta) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.beta_note, app.sectionName), color = TextDim, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
    loosen?.let { to ->
        LoosenDialog(app, to, onConfirm = { Repo.setMode(app, to); loosen = null }, onDismiss = { loosen = null })
    }
}
