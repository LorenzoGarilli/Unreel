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
    /**
     * Average seconds of a reel actually watched (a reel lasts ~30 s, most aren't watched to the
     * end). Time saved = reels closed × this.
     */
    val secondsPerReel: Int = DEFAULT_SECONDS_PER_REEL,
    /** Estimated minutes avoided each time a blocked app is prevented from opening. */
    val minutesPerApp: Int = 5,
    val showToast: Boolean = true,
    val diagnostics: Boolean = false,
    /** Include on-screen labels in diagnostics reports (may contain names). */
    val diagLabels: Boolean = false,
    val onboarded: Boolean = false,
    /** Notify when the service turns off while it should be on. */
    val alertWhenOff: Boolean = true,
    /**
     * Blocking paused from the app's main button until this time (epoch ms); it resumes by
     * itself afterwards. The accessibility service stays enabled (an app can't turn it on or off
     * by itself), it just ignores everything while paused.
     */
    val pausedUntil: Long = 0L,
) {
    fun isPaused(now: Long = System.currentTimeMillis()) = now < pausedUntil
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
    /** State that belongs to this phone only: excluded from backups (res/xml backup_rules, data_extraction_rules). */
    private lateinit var device: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    private val _stats = MutableStateFlow(Stats())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> reload() }

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("unreel", Context.MODE_PRIVATE)
        device = context.applicationContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        migrateDeviceState()
        pruneOldDays(LocalDate.now())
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
            secondsPerReel = prefs.getInt("sec_per_reel", DEFAULT_SECONDS_PER_REEL),
            minutesPerApp = prefs.getInt("min_per_app", 5),
            showToast = prefs.getBoolean("show_toast", true),
            diagnostics = prefs.getBoolean("diagnostics", false),
            diagLabels = prefs.getBoolean("diag_labels", false),
            onboarded = prefs.getBoolean("onboarded", false),
            alertWhenOff = prefs.getBoolean("alert_off", true),
            pausedUntil = prefs.getLong("paused_until", 0L),
        )
        val s = _settings.value
        // Time is derived from the counters, so changing the average re-computes the history too.
        fun saved(reels: Int, apps: Int) = savedSeconds(reels, apps, s.secondsPerReel, s.minutesPerApp)
        val today = LocalDate.now()
        val totalReels = prefs.getInt("total_reels", 0)
        val totalApps = prefs.getInt("total_apps", 0)
        _stats.value = Stats(
            totalReels = totalReels,
            totalApps = totalApps,
            totalSeconds = saved(totalReels, totalApps),
            week = (6 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                val reels = prefs.getInt("d_${d}_reels", 0)
                val apps = prefs.getInt("d_${d}_apps", 0)
                DayStat(date = d, reels = reels, apps = apps, seconds = saved(reels, apps))
            },
        )
    }

    /** Refresh derived values (e.g. the day changed while the app was open). */
    fun refresh() = reload()

    fun setReelBlocked(app: TargetApp, blocked: Boolean) = toggleInSet("reel_blocked", app.id, blocked)
    fun setAppBlocked(app: TargetApp, blocked: Boolean) = toggleInSet("app_blocked", app.id, blocked)
    fun setSecondsPerReel(v: Int) = prefs.edit().putInt("sec_per_reel", v).apply()
    fun setMinutesPerApp(v: Int) = prefs.edit().putInt("min_per_app", v).apply()
    fun setShowToast(v: Boolean) = prefs.edit().putBoolean("show_toast", v).apply()
    fun setDiagnostics(v: Boolean) = prefs.edit().putBoolean("diagnostics", v).apply()
    fun setDiagLabels(v: Boolean) = prefs.edit().putBoolean("diag_labels", v).apply()
    fun setOnboarded(v: Boolean) = prefs.edit().putBoolean("onboarded", v).apply()
    fun setAlertWhenOff(v: Boolean) = prefs.edit().putBoolean("alert_off", v).apply()
    /** Pauses blocking for [minutes]; it resumes by itself afterwards. */
    fun pauseFor(minutes: Int) =
        prefs.edit().putLong("paused_until", System.currentTimeMillis() + minutes * 60_000L).remove("paused").apply()
    fun resume() = prefs.edit().putLong("paused_until", 0L).remove("paused").apply()

    // --- protection watch state (not shown in UI) ---
    /** True once the service has run: from then on, finding it off is worth an alert. */
    // Kept in [device]: restored onto a new phone they would trigger a false "protection off"
    // alert and skip the notification permission prompt.
    var expectedOn: Boolean
        get() = device.getBoolean("expected_on", false)
        set(v) = device.edit().putBoolean("expected_on", v).apply()
    /** An alert was already shown for the current "off" episode: don't repeat it. */
    var offAlerted: Boolean
        get() = device.getBoolean("off_alerted", false)
        set(v) = device.edit().putBoolean("off_alerted", v).apply()
    /** Previous check found the service enabled in settings but not running. */
    var suspectDead: Boolean
        get() = device.getBoolean("suspect_dead", false)
        set(v) = device.edit().putBoolean("suspect_dead", v).apply()
    /** The notification permission prompt was already shown once. */
    var notifAsked: Boolean
        get() = device.getBoolean("notif_asked", false)
        set(v) = device.edit().putBoolean("notif_asked", v).apply()

    /** The user went through (or dismissed) the "keep Unreel running" guide on this phone. */
    var reliabilityDone: Boolean
        get() = device.getBoolean("reliability_done", false)
        set(v) = device.edit().putBoolean("reliability_done", v).apply()

    /** Versions up to 0.2 kept the device state in the backed-up file: move it once. */
    private fun migrateDeviceState() {
        val keys = DEVICE_KEYS.filter { prefs.contains(it) }
        if (keys.isEmpty()) return
        val d = device.edit()
        val p = prefs.edit()
        keys.forEach { d.putBoolean(it, prefs.getBoolean(it, false)); p.remove(it) }
        d.commit()  // before removing the originals
        p.apply()
    }

    /** Only the last week is shown: daily counters older than [KEEP_DAYS] are dropped. */
    private fun pruneOldDays(today: LocalDate) {
        val stale = staleDayKeys(prefs.all.keys, today)
        if (stale.isEmpty()) return
        val e = prefs.edit()
        stale.forEach { e.remove(it) }
        e.apply()
    }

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

    /** Records a closed reel. */
    fun recordReelBlocked() = record(isApp = false)

    /** Records a blocked app launch. */
    fun recordAppBlocked() = record(isApp = true)

    @Synchronized
    private fun record(isApp: Boolean) {
        val d = LocalDate.now()
        val e = prefs.edit()
        if (isApp) {
            e.putInt("total_apps", prefs.getInt("total_apps", 0) + 1)
            e.putInt("d_${d}_apps", prefs.getInt("d_${d}_apps", 0) + 1)
        } else {
            e.putInt("total_reels", prefs.getInt("total_reels", 0) + 1)
            e.putInt("d_${d}_reels", prefs.getInt("d_${d}_reels", 0) + 1)
        }
        e.apply()
    }

    /** Seconds saved today, read straight from prefs (in-memory copy is updated synchronously). */
    fun todaySeconds(): Long {
        val d = LocalDate.now()
        val s = _settings.value
        return savedSeconds(prefs.getInt("d_${d}_reels", 0), prefs.getInt("d_${d}_apps", 0), s.secondsPerReel, s.minutesPerApp)
    }

    fun resetStats() {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("d_") || it.startsWith("total_") }.forEach { e.remove(it) }
        e.apply()
    }
}

const val DEFAULT_SECONDS_PER_REEL = 20
const val DEVICE_PREFS = "unreel_device"
private val DEVICE_KEYS = listOf("expected_on", "off_alerted", "suspect_dead", "notif_asked")
private const val KEEP_DAYS = 30L

/** Daily counter keys ("d_2026-12-08_reels") older than [KEEP_DAYS] before [today]. */
fun staleDayKeys(keys: Collection<String>, today: LocalDate): List<String> {
    val oldest = today.minusDays(KEEP_DAYS)
    return keys.filter { key ->
        key.startsWith("d_") &&
            runCatching { LocalDate.parse(key.substring(2, 12)) }.getOrNull()?.isBefore(oldest) == true
    }
}

/** Time saved: each closed reel is worth the average watch time, each blocked app launch its minutes. */
fun savedSeconds(reels: Int, apps: Int, secondsPerReel: Int, minutesPerApp: Int): Long =
    reels.toLong() * secondsPerReel + apps.toLong() * minutesPerApp * 60

/** "2 h 15 min", "45 min", "3 min 20 s", "40 s", "0 min". */
fun formatDuration(seconds: Long): String {
    val totalMin = seconds / 60
    val h = totalMin / 60
    val m = totalMin % 60
    val s = seconds % 60
    return when {
        h >= 24 -> "${h / 24} ${if (java.util.Locale.getDefault().language == "it") "g" else "d"} ${h % 24} h"
        h > 0 && m == 0L -> "$h h"
        h > 0 -> "$h h $m min"
        // Seconds matter while the total is small: 20 s per reel adds up slowly.
        m in 1..9 && s > 0 -> "$m min $s s"
        m > 0 -> "$m min"
        s > 0 -> "$s s"
        else -> "0 min"
    }
}
