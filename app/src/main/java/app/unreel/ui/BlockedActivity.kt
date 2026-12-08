package app.unreel.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.Repo
import app.unreel.data.formatDuration

/** Shown after a fully blocked app was sent to the background. */
class BlockedActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        // Back goes home, never back into the blocked app.
        onBackPressedDispatcher.addCallback(this) { goHome() }
        render()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun render() {
        val appName = AppCatalog.byId(intent.getStringExtra(EXTRA_APP_ID) ?: "")?.name ?: "App"
        setContent {
            UnreelTheme {
                val stats by Repo.stats.collectAsState()
                Box(Modifier.fillMaxSize().background(Bg).systemBarsPadding().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(
                            Modifier.size(84.dp).clip(CircleShape).background(Brand.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Lock, null, tint = Brand, modifier = Modifier.size(40.dp)) }
                        Spacer(Modifier.height(24.dp))
                        Text(stringResource(R.string.blocked_title, appName), fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.blocked_body), color = TextDim, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(36.dp))
                        Text(stringResource(R.string.blocked_saved), color = TextDim, fontSize = 13.sp)
                        Text(formatDuration(stats.totalSeconds), fontSize = 44.sp, fontWeight = FontWeight.Black, color = Good)
                        Spacer(Modifier.height(36.dp))
                        Button(onClick = { goHome() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.blocked_home)) }
                        TextButton(onClick = {
                            startActivity(Intent(this@BlockedActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            finish()
                        }) { Text(stringResource(R.string.blocked_change), color = TextDim) }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_APP_ID = "app_id"
    }
}
