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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.graphics.Brush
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

/** Three short pages on first launch: the promise, how it works, the permission. */
@Composable
fun Onboarding(onDone: () -> Unit, startPage: Int = 0) {
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = startPage) { 3 }
    val scope = rememberCoroutineScope()
    var showDisclosure by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (pager.currentPage < 2) TextButton(onClick = onDone) { Text(stringResource(R.string.skip), color = TextDim) }
            else Spacer(Modifier.height(48.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> PromiseArt()
                        1 -> ModesArt()
                        else -> PrivacyArt()
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(listOf(R.string.ob1_title, R.string.ob2_title, R.string.ob3_title)[page]),
                    fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 32.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(listOf(R.string.ob1_body, R.string.ob2_body, R.string.ob3_body)[page]),
                    color = TextDim, textAlign = TextAlign.Center, fontSize = 16.sp,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i ->
                Box(
                    Modifier.padding(horizontal = 4.dp).height(8.dp).width(if (i == pager.currentPage) 22.dp else 8.dp)
                        .clip(CircleShape).background(if (i == pager.currentPage) Brand else Surface2),
                )
            }
        }
        if (pager.currentPage < 2) {
            Button(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.next), fontSize = 16.sp)
            }
        } else {
            Button(onClick = { showDisclosure = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.ob_start), fontSize = 16.sp)
            }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.later), color = TextDim) }
        }
    }

    if (showDisclosure) {
        DisclosureDialog(
            onAgree = { showDisclosure = false; onDone(); Sys.openAccessibilitySettings(ctx) },
            onDismiss = { showDisclosure = false },
        )
    }
}

@Composable
private fun PromiseArt() {
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(260.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Brand.copy(alpha = 0.28f), Color.Transparent))))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLogo(112.dp, 32.dp)
            Spacer(Modifier.height(22.dp))
            Text("+ 1 h 12 min", color = Good, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text(stringResource(R.string.ob1_art_caption), color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ModesArt() {
    // The real app cards, non-interactive, in the three states.
    val sample = Settings(reelBlocked = setOf("youtube"), appBlocked = setOf("tiktok"))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("youtube", "tiktok").forEach { id ->
            AppCard(AppRow(AppCatalog.byId(id)!!, null), sample, interactive = false)
        }
    }
}

@Composable
private fun PrivacyArt() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(104.dp).clip(RoundedCornerShape(32.dp)).background(Good.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Lock, null, tint = Good, modifier = Modifier.size(48.dp)) }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(R.string.ob3_point1, R.string.ob3_point2, R.string.ob3_point3).forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = Good, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(it), fontSize = 15.sp)
                }
            }
        }
    }
}
