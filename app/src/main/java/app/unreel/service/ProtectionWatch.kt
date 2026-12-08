package app.unreel.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.unreel.R
import app.unreel.data.Repo
import app.unreel.ui.MainActivity
import app.unreel.ui.Sys
import java.util.concurrent.TimeUnit

/**
 * Warns the user when protection stops while it should be running.
 *
 * Two ways the service can stop:
 *  - it is turned off in Accessibility settings, or the system unbinds it (e.g. after an
 *    update): the service's onUnbind calls [onServiceStopped] right away;
 *  - the system kills it silently (aggressive battery savers, a crash): nothing is called, so a
 *    periodic check ([CheckWorker], every 15 minutes, the WorkManager minimum) catches it.
 *
 * One notification per "off" episode, cleared as soon as the service is back.
 */
object ProtectionWatch {
    private const val CHANNEL = "protection"
    private const val NOTIF_ID = 1001
    private const val WORK = "protection-check"

    enum class Verdict { OK, OFF, DEAD, SUSPECT, NOT_EXPECTED }

    /** Pure decision, unit-tested: what does the current state mean? */
    fun judge(expectedOn: Boolean, enabledInSettings: Boolean, running: Boolean, suspectBefore: Boolean): Verdict = when {
        !expectedOn -> Verdict.NOT_EXPECTED
        !enabledInSettings -> Verdict.OFF
        running -> Verdict.OK
        // Enabled but not running: the system may simply be rebinding. Alert only if it is
        // still the case at the next check.
        suspectBefore -> Verdict.DEAD
        else -> Verdict.SUSPECT
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES).build()
        try {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (_: IllegalStateException) {
            // WorkManager not initialized (only happens in test environments): the watch is a
            // safety net, never a reason to crash.
        }
    }

    fun onServiceStarted(ctx: Context) {
        Repo.expectedOn = true
        Repo.offAlerted = false
        Repo.suspectDead = false
        NotificationManagerCompat.from(ctx).cancel(NOTIF_ID)
    }

    fun onServiceStopped(ctx: Context) {
        if (Repo.expectedOn) alert(ctx, killed = false)
    }

    fun check(ctx: Context) {
        Repo.init(ctx)
        val v = judge(Repo.expectedOn, Sys.isServiceEnabled(ctx), UnreelAccessibilityService.running, Repo.suspectDead)
        Repo.suspectDead = v == Verdict.SUSPECT
        when (v) {
            Verdict.OFF -> alert(ctx, killed = false)
            Verdict.DEAD -> alert(ctx, killed = true)
            Verdict.OK -> { Repo.offAlerted = false; NotificationManagerCompat.from(ctx).cancel(NOTIF_ID) }
            else -> Unit
        }
    }

    private fun alert(ctx: Context, killed: Boolean) {
        if (!Repo.settings.value.alertWhenOff || Repo.offAlerted) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_unreel)
            .setColor(0xFFFF4D5E.toInt())
            .setContentTitle(ctx.getString(R.string.notif_off_title))
            .setContentText(ctx.getString(if (killed) R.string.notif_killed_body else R.string.notif_off_body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(ctx.getString(if (killed) R.string.notif_killed_body else R.string.notif_off_body)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
            Repo.offAlerted = true
        } catch (_: SecurityException) {
        }
    }

    class CheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): Result {
            check(applicationContext)
            return Result.success()
        }
    }
}
