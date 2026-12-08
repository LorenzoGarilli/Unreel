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

private enum class Screen { Home, Settings, Diagnostics, Stats, AppDetail, Reliability }

@Composable
private fun App(resumeTick: Int) {
    val settings by Repo.settings.collectAsState()
    if (!settings.onboarded) {
        Onboarding(onDone = { Repo.setOnboarded(true) })
        return
    }
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var appId by rememberSaveable { mutableStateOf("") }
    // The guide opens from the Home or from Settings: Back returns there.
    var guideFrom by rememberSaveable { mutableStateOf(Screen.Home) }
    fun back() {
        screen = when (screen) {
            Screen.Diagnostics -> Screen.Settings
            Screen.Reliability -> guideFrom
            else -> Screen.Home
        }
    }
    BackHandler(enabled = screen != Screen.Home) { back() }
    when (screen) {
        Screen.Home -> HomeScreen(
            resumeTick,
            onSettings = { screen = Screen.Settings },
            onStats = { screen = Screen.Stats },
            onApp = { appId = it; screen = Screen.AppDetail },
            onReliability = { guideFrom = Screen.Home; screen = Screen.Reliability },
        )
        Screen.Stats -> StatsScreen(onBack = ::back)
        Screen.AppDetail -> AppDetailScreen(appId, onBack = ::back)
        Screen.Settings -> SettingsScreen(
            onBack = ::back,
            onDiagnostics = { screen = Screen.Diagnostics },
            onReliability = { guideFrom = Screen.Settings; screen = Screen.Reliability },
        )
        Screen.Diagnostics -> DiagnosticsScreen(onBack = ::back)
        Screen.Reliability -> ReliabilityScreen(resumeTick, onBack = ::back)
    }
}
