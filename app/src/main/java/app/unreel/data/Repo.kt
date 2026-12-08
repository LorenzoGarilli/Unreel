package app.unreel.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

enum class Mode { FREE, NO_REELS, BLOCKED }

data class Settings(
    /** App ids whose short-video section is blocked. */
    val reelBlocked: Set<String> = emptySet(),
    /** App ids that can't be opened at all (aggressive mode). */
    val appBlocked: Set<String> = emptySet(),
    /** Estimated minutes of scrolling avoided each time a reel is closed. */
    val minutesPerReel: Int = 3,
    /** Estimated minutes avoided each time a blocked app is prevented from opening. */
    val minutesPerApp: Int = 5,
    val showToast: Boolean = true,
    val diagnostics: Boolean = false,
    /** Include on-screen labels in diagnostics reports (may contain names). */
    val diagLabels: Boolean = false,
    val onboarded: Boolean = false,
    /** Notify when the service turns off while it should be on. */
    val alertWhenOff: Boolean = true,
) {
    fun isReelBlocked(app: TargetApp) = app.id in reelBlocked
    fun isAppBlocked(app: TargetApp) = app.id in appBlocked
    fun modeOf(app: TargetApp) = when {
        isAppBlocked(app) -> Mode.BLOCKED
        isReelBlocked(app) && app.kind == Kind.SHORTS_SECTION -> Mode.NO_REELS
        else -> Mode.FREE
    }
}

data class DayStat(val date: LocalDate, val reels: Int, val apps: Int, val seconds: Long)

data class Stats(
    val totalReels: Int = 0,
    val totalApps: Int = 0,
    val totalSeconds: Long = 0,
    /** Last 7 days, oldest first; the last element is today. */
    val week: List<DayStat> = emptyList(),
) {
    val today: DayStat? get() = week.lastOrNull()
}

/**
 * Single source of truth for settings and counters, shared by the UI and the accessibility
 * service (same process). Backed by SharedPreferences so it is cheap and synchronous to read
 * from the service's event loop.
 */
object Repo {
    private lateinit var prefs: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    private val _stats = MutableStateFlow(Stats())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> reload() }

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("unreel", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("initialized", false)) {
            // Sensible first-run defaults: block the short-video sections, not whole apps.
            prefs.edit()
                .putBoolean("initialized", true)
                .putStringSet(
                    "reel_blocked",
                    AppCatalog.apps.filter { it.kind == Kind.SHORTS_SECTION && !it.beta }.map { it.id }.toSet(),
                )
                .apply()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        reload()
    }

    private fun reload() {
        _settings.value = Settings(
            reelBlocked = prefs.getStringSet("reel_blocked", emptySet())!!.toSet(),
            appBlocked = prefs.getStringSet("app_blocked", emptySet())!!.toSet(),
            minutesPerReel = prefs.getInt("min_per_reel", 3),
            minutesPerApp = prefs.getInt("min_per_app", 5),
            showToast = prefs.getBoolean("show_toast", true),
            diagnostics = prefs.getBoolean("diagnostics", false),
            diagLabels = prefs.getBoolean("diag_labels", false),
            onboarded = prefs.getBoolean("onboarded", false),
            alertWhenOff = prefs.getBoolean("alert_off", true),
        )
        val today = LocalDate.now()
        _stats.value = Stats(
            totalReels = prefs.getInt("total_reels", 0),
            totalApps = prefs.getInt("total_apps", 0),
            totalSeconds = prefs.getLong("total_seconds", 0),
            week = (6 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                DayStat(
                    date = d,
                    reels = prefs.getInt("d_${d}_reels", 0),
                    apps = prefs.getInt("d_${d}_apps", 0),
                    seconds = prefs.getLong("d_${d}_secs", 0),
                )
            },
        )
    }

    /** Refresh derived values (e.g. the day changed while the app was open). */
    fun refresh() = reload()

    fun setReelBlocked(app: TargetApp, blocked: Boolean) = toggleInSet("reel_blocked", app.id, blocked)
    fun setAppBlocked(app: TargetApp, blocked: Boolean) = toggleInSet("app_blocked", app.id, blocked)
    fun setMinutesPerReel(v: Int) = prefs.edit().putInt("min_per_reel", v).apply()
    fun setMinutesPerApp(v: Int) = prefs.edit().putInt("min_per_app", v).apply()
    fun setShowToast(v: Boolean) = prefs.edit().putBoolean("show_toast", v).apply()
    fun setDiagnostics(v: Boolean) = prefs.edit().putBoolean("diagnostics", v).apply()
    fun setDiagLabels(v: Boolean) = prefs.edit().putBoolean("diag_labels", v).apply()
    fun setOnboarded(v: Boolean) = prefs.edit().putBoolean("onboarded", v).apply()
    fun setAlertWhenOff(v: Boolean) = prefs.edit().putBoolean("alert_off", v).apply()

    // --- protection watch state (not shown in UI) ---
    /** True once the service has run: from then on, finding it off is worth an alert. */
    var expectedOn: Boolean
        get() = prefs.getBoolean("expected_on", false)
        set(v) = prefs.edit().putBoolean("expected_on", v).apply()
    /** An alert was already shown for the current "off" episode: don't repeat it. */
    var offAlerted: Boolean
        get() = prefs.getBoolean("off_alerted", false)
        set(v) = prefs.edit().putBoolean("off_alerted", v).apply()
    /** Previous check found the service enabled in settings but not running. */
    var suspectDead: Boolean
        get() = prefs.getBoolean("suspect_dead", false)
        set(v) = prefs.edit().putBoolean("suspect_dead", v).apply()
    /** The notification permission prompt was already shown once. */
    var notifAsked: Boolean
        get() = prefs.getBoolean("notif_asked", false)
        set(v) = prefs.edit().putBoolean("notif_asked", v).apply()

    /** Sets the mode of an app in one write: free, sections blocked, or whole app blocked. */
    fun setMode(app: TargetApp, mode: Mode) {
        val reel = prefs.getStringSet("reel_blocked", emptySet())!!.toMutableSet()
        val whole = prefs.getStringSet("app_blocked", emptySet())!!.toMutableSet()
        reel.remove(app.id); whole.remove(app.id)
        when (mode) {
            Mode.FREE -> Unit
            Mode.NO_REELS -> reel.add(app.id)
            Mode.BLOCKED -> whole.add(app.id)
        }
        prefs.edit().putStringSet("reel_blocked", reel).putStringSet("app_blocked", whole).apply()
    }

    private fun toggleInSet(key: String, id: String, add: Boolean) {
        val set = prefs.getStringSet(key, emptySet())!!.toMutableSet()
        if (add) set.add(id) else set.remove(id)
        prefs.edit().putStringSet(key, set).apply()
    }

    /** Records a closed reel crediting [seconds] (see TimeCredit); returns them. */
    fun recordReelBlocked(seconds: Long): Long = record(isApp = false, seconds = seconds)

    /** Records a blocked app launch crediting [seconds]; returns them. */
    fun recordAppBlocked(seconds: Long): Long = record(isApp = true, seconds = seconds)

    @Synchronized
    private fun record(isApp: Boolean, seconds: Long): Long {
        val d = LocalDate.now()
        val e = prefs.edit()
        if (isApp) {
            e.putInt("total_apps", prefs.getInt("total_apps", 0) + 1)
            e.putInt("d_${d}_apps", prefs.getInt("d_${d}_apps", 0) + 1)
        } else {
            e.putInt("total_reels", prefs.getInt("total_reels", 0) + 1)
            e.putInt("d_${d}_reels", prefs.getInt("d_${d}_reels", 0) + 1)
        }
        e.putLong("total_seconds", prefs.getLong("total_seconds", 0) + seconds)
        e.putLong("d_${d}_secs", prefs.getLong("d_${d}_secs", 0) + seconds)
        e.apply()
        return seconds
    }

    /** Seconds saved today, read straight from prefs (in-memory copy is updated synchronously). */
    fun todaySeconds(): Long = prefs.getLong("d_${LocalDate.now()}_secs", 0)

    fun resetStats() {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("d_") || it.startsWith("total_") }.forEach { e.remove(it) }
        e.apply()
    }
}

/** "2 h 15 min", "45 min", "0 min". */
fun formatDuration(seconds: Long): String {
    val totalMin = seconds / 60
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h >= 24 -> "${h / 24} ${if (java.util.Locale.getDefault().language == "it") "g" else "d"} ${h % 24} h"
        h > 0 -> "$h h $m min"
        else -> "$m min"
    }
}
