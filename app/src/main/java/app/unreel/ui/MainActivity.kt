package app.unreel.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.unreel.data.Repo
import app.unreel.service.ProtectionWatch

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        ProtectionWatch.schedule(this)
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

private enum class Screen { Home, Settings, Diagnostics, Stats, AppDetail }

@Composable
private fun App(resumeTick: Int) {
    val settings by Repo.settings.collectAsState()
    if (!settings.onboarded) {
        Onboarding(onDone = { Repo.setOnboarded(true) })
        return
    }
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var appId by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = screen != Screen.Home) {
        screen = if (screen == Screen.Diagnostics) Screen.Settings else Screen.Home
    }
    when (screen) {
        Screen.Home -> HomeScreen(
            resumeTick,
            onSettings = { screen = Screen.Settings },
            onStats = { screen = Screen.Stats },
            onApp = { appId = it; screen = Screen.AppDetail },
        )
        Screen.Stats -> StatsScreen(onBack = { screen = Screen.Home })
        Screen.AppDetail -> AppDetailScreen(appId, onBack = { screen = Screen.Home })
        Screen.Settings -> SettingsScreen(
            onBack = { screen = Screen.Home },
            onDiagnostics = { screen = Screen.Diagnostics },
        )
        Screen.Diagnostics -> DiagnosticsScreen(onBack = { screen = Screen.Settings })
    }
}
