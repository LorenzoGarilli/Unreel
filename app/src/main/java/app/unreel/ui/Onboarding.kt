package app.unreel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.Settings
import kotlinx.coroutines.launch

/**
 * Three short pages on first launch, in the same visual language as the Home:
 * what it does (the power button), how you control it (the app rows), the permission.
 * No invented numbers: the first real ones appear on the Home after the first closed reel.
 */
@Composable
fun Onboarding(onDone: () -> Unit, startPage: Int = 0) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = startPage) { PAGES }
    val scope = rememberCoroutineScope()
    var showDisclosure by remember { mutableStateOf(false) }
    val last = pager.currentPage == PAGES - 1

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onDone) { Text(stringResource(R.string.skip), color = TextDim) }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> PowerArt()
                        1 -> AppsArt()
                        else -> PermissionArt()
                    }
                }
                Spacer(Modifier.height(32.dp))
                Text(
                    stringResource(listOf(R.string.ob1_title, R.string.ob2_title, R.string.ob3_title)[page]),
                    fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 30.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(listOf(R.string.ob1_body, R.string.ob2_body, R.string.ob3_body)[page]),
                    color = TextDim, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
            repeat(PAGES) { i ->
                Box(
                    Modifier.padding(horizontal = 4.dp).size(if (i == pager.currentPage) 8.dp else 6.dp)
                        .clip(CircleShape).background(if (i == pager.currentPage) Color.White else Surface2),
                )
            }
        }
        if (!last) {
            Button(
                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(R.string.next), fontSize = 16.sp) }
            Spacer(Modifier.height(48.dp))  // same height as "Più tardi": the button doesn't jump
        } else {
            Button(onClick = { showDisclosure = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.ob_start), fontSize = 16.sp)
            }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(stringResource(R.string.later), color = TextDim)
            }
        }
    }

    if (showDisclosure) {
        DisclosureDialog(
            onAgree = { showDisclosure = false; onDone(); Sys.openAccessibilitySettings(ctx) },
            onDismiss = { showDisclosure = false },
        )
    }
}

private const val PAGES = 3

/** The Home's power button, switched on: what the user will see once it is active. */
@Composable
private fun PowerArt() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(172.dp).clip(CircleShape).background(Color(0xFF12301F))
            .border(BorderStroke(3.dp, Good.copy(alpha = 0.8f)), CircleShape),
    ) { PowerGlyph(Good, Modifier.size(64.dp)) }
}

/** The real Home rows, non-interactive: one app without reels, one free, one blocked. */
@Composable
private fun AppsArt() {
    val sample = Settings(reelBlocked = setOf("youtube", "instagram"), appBlocked = setOf("tiktok"))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("youtube", "instagram", "tiktok").forEach { id ->
            AppListItem(AppRow(AppCatalog.byId(id)!!, null), sample, onClick = null)
        }
    }
}

/** One permission, and what Unreel does and doesn't do with it. */
@Composable
private fun PermissionArt() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(88.dp).clip(CircleShape).background(Surface1),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(36.dp)) }
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(R.string.ob3_point1, R.string.ob3_point2, R.string.ob3_point3).forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(it), fontSize = 15.sp)
                }
            }
        }
    }
}
