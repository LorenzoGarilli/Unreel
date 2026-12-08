package app.unreel.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.unreel.R
import app.unreel.data.AppCatalog
import app.unreel.data.TimeCredit
import app.unreel.data.Repo
import app.unreel.data.TargetApp
import app.unreel.data.formatDuration
import app.unreel.ui.BlockedActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Watches only the supported apps (see accessibility_service_config.xml: packageNames) and:
 *  - closes the short-video viewer with a Back action as soon as it appears;
 *  - sends the user home when a fully blocked app comes to the foreground.
 *
 * Nothing is stored or sent anywhere: the tree is inspected in memory and discarded.
 */
class UnreelAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var banner: Banner? = null
    private val credit = TimeCredit { System.currentTimeMillis() }
    private var lastDeepAt = 0L

    // --- reel blocking state ---
    private var pendingCheckPkg: String? = null
    private var forceDeep = true
    private var inReelEpisode = false
    private var lastBackAt = 0L
    private var backsInEpisode = 0

    // --- app blocking state ---
    private val lastAppBlockAt = HashMap<String, Long>()
    private val lastAppCountAt = HashMap<String, Long>()

    // --- diagnostics ---
    private val lastSnapshotAt = HashMap<String, Long>()

    private val checkRunnable = Runnable {
        val pkg = pendingCheckPkg
        pendingCheckPkg = null
        if (pkg != null) checkForReel(pkg)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Repo.init(this)
        banner = Banner(this)
        running = true
        ProtectionWatch.onServiceStarted(this)
        ProtectionWatch.schedule(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = false
        ProtectionWatch.onServiceStopped(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        banner?.release()
        banner = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val app = AppCatalog.forPackage(pkg) ?: return
        val settings = Repo.settings.value

        if (settings.isAppBlocked(app)) {
            blockApp(app, pkg)
            return
        }
        if (settings.isReelBlocked(app)) {
            val screenChanged = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            if (screenChanged) forceDeep = true
            scheduleCheck(pkg, delayMs = if (screenChanged) 60 else 120)
        } else if (settings.diagnostics) {
            maybeSnapshot(pkg, detected = null)
        }
    }

    /** Throttle: at most one tree inspection per ~120 ms, however many events arrive. */
    private fun scheduleCheck(pkg: String, delayMs: Long) {
        if (pendingCheckPkg != null) return
        pendingCheckPkg = pkg
        handler.postDelayed(checkRunnable, delayMs)
    }

    private fun checkForReel(pkg: String) {
        val app = AppCatalog.forPackage(pkg) ?: return
        val root = try { rootInActiveWindow } catch (_: Exception) { null } ?: return
        if (root.packageName?.toString() != pkg) return

        val now = SystemClock.elapsedRealtime()
        // The exact-id lookup is cheap and runs every time. The full tree walk runs when the
        // screen changes and at most every 600 ms otherwise, since playing videos fire
        // content-change events continuously.
        val deep = forceDeep || now - lastDeepAt > 600
        if (deep) { lastDeepAt = now; forceDeep = false }
        val match = try { ReelDetector.detect(A11yNode(root), app, pkg, deep) } catch (_: Exception) { null }
        val settings = Repo.settings.value
        if (settings.diagnostics) maybeSnapshot(pkg, match?.reason, force = match != null)

        if (match == null) {
            if (inReelEpisode && now - lastBackAt > 1500) inReelEpisode = false
            return
        }
        // Let the previous Back finish its transition before trying again.
        if (now - lastBackAt < 700) {
            scheduleCheck(pkg, 750)
            return
        }

        // A new episode starts unless we are still fighting the same viewer (Backs < 4 s apart).
        if (!inReelEpisode || now - lastBackAt > 4000) {
            inReelEpisode = true
            backsInEpisode = 0
            val secs = Repo.recordReelBlocked(credit.credit("reel:${app.id}", settings.minutesPerReel * 60L))
            Diagnostics.log("${time()} ${app.name}: ${app.sectionName} closed (${match.reason}, +${secs}s)")
            if (settings.showToast) {
                val today = Repo.todaySeconds()
                banner?.show(
                    getString(R.string.banner_title, app.sectionName),
                    if (secs >= 60) getString(R.string.banner_saved, formatDuration(secs), formatDuration(today))
                    else getString(R.string.banner_saved_today, formatDuration(today)),
                )
            }
        }
        backsInEpisode++
        // If Back doesn't get us out (e.g. Shorts opened from a deep link), fall back to Home.
        val action = if (backsInEpisode > 3) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK
        performGlobalAction(action)
        lastBackAt = now
        // Verify we actually left the viewer even if no further events arrive.
        handler.postDelayed({ scheduleCheck(pkg, 0) }, 900)
    }

    private fun blockApp(app: TargetApp, pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - (lastAppBlockAt[pkg] ?: 0) < 1200) return
        lastAppBlockAt[pkg] = now

        performGlobalAction(GLOBAL_ACTION_HOME)

        // One launch attempt = one block, even if the app fires many events.
        val counted = now - (lastAppCountAt[pkg] ?: 0) > 5000
        if (counted) {
            lastAppCountAt[pkg] = now
            Repo.recordAppBlocked(credit.credit("app:${app.id}", Repo.settings.value.minutesPerApp * 60L))
            Diagnostics.log("${time()} ${app.name}: app launch blocked")
        }
        handler.postDelayed({
            startActivity(
                Intent(this, BlockedActivity::class.java)
                    .putExtra(BlockedActivity.EXTRA_APP_ID, app.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }, 150)
    }

    private fun maybeSnapshot(pkg: String, detected: String?, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - (lastSnapshotAt[pkg] ?: 0) < 1500) return
        lastSnapshotAt[pkg] = now
        val root = try { rootInActiveWindow } catch (_: Exception) { null } ?: return
        if (root.packageName?.toString() != pkg) return
        val lines = try {
            ReelDetector.dump(A11yNode(root), includeLabels = Repo.settings.value.diagLabels)
        } catch (_: Exception) { emptyList() }
        Diagnostics.put(Snapshot(pkg, System.currentTimeMillis(), detected, lines))
    }

    private fun time() = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())

    companion object {
        /** True while the system has the service bound (process-local). */
        @Volatile
        var running = false
            private set
    }
}
