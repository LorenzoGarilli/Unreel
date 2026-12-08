package app.unreel.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import app.unreel.data.TargetApp
import app.unreel.service.UnreelAccessibilityService

val Brand = Color(0xFFFF4D5E)
val BrandDeep = Color(0xFFB4245A)
val Bg = Color(0xFF0E0F13)
val Surface1 = Color(0xFF17181E)
val Surface2 = Color(0xFF20222A)
val TextDim = Color(0xFF9A9CA8)
val Good = Color(0xFF3DDC97)

@Composable
fun UnreelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Brand,
            onPrimary = Color.White,
            secondary = Good,
            background = Bg,
            surface = Surface1,
            surfaceVariant = Surface2,
            onSurface = Color.White,
            onSurfaceVariant = TextDim,
            surfaceContainerHigh = Surface2,
        ),
    ) {
        // Texts outside a Surface would otherwise default to black on our dark background.
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}

object Sys {
    fun isServiceEnabled(ctx: Context): Boolean {
        val expected = ComponentName(ctx, UnreelAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }

    fun openAccessibilitySettings(ctx: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    fun canNotify(ctx: Context): Boolean =
        androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun openNotificationSettings(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** System list of battery optimizations (no special permission needed, Play-policy safe). */
    fun openBatterySettings(ctx: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(intent) } catch (_: Exception) { openAppInfo(ctx) }
    }

    fun openAppInfo(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** First installed package of the app, if any. */
    fun installedPackage(ctx: Context, app: TargetApp): String? = app.packages.firstOrNull { pkg ->
        try {
            ctx.packageManager.getApplicationInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun icon(ctx: Context, pkg: String): ImageBitmap? = try {
        ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
