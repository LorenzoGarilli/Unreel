package app.unreel

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.unreel.data.Repo
import app.unreel.service.Diagnostics
import app.unreel.service.Snapshot
import app.unreel.ui.BlockedActivity
import app.unreel.ui.MainActivity
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import app.unreel.service.Banner
import org.robolectric.Robolectric
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

/**
 * Renders the real UI on the JVM and saves screenshots to build/screenshots/.
 * Run: ./gradlew testDebugUnitTest --tests '*ScreenshotTour*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w400dp-h860dp-xxhdpi")
class ScreenshotTour {
    @get:Rule val compose = createEmptyComposeRule()

    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val out = "build/screenshots"

    private fun shot(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("$out/$name.png")
    }

    private fun install(vararg pkgs: String) {
        val pm = shadowOf(ctx.packageManager)
        pkgs.forEach { p ->
            pm.installPackage(PackageInfo().apply {
                packageName = p
                applicationInfo = ApplicationInfo().apply { packageName = p }
            })
        }
    }

    @Test
    fun tour() {
        Locale.setDefault(Locale.ITALY)
        install("com.google.android.youtube", "com.instagram.android", "com.zhiliaoapp.musically", "com.facebook.katana")
        Repo.init(ctx)

        // 0) Onboarding on first launch.
        var scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("00a_onboarding")
        compose.onNodeWithText("Avanti").performClick()
        shot("00b_onboarding")
        compose.onNodeWithText("Avanti").performClick()
        shot("00c_onboarding")
        compose.onNodeWithText("Più tardi").performClick()

        // 1) Protection off, counters at zero.
        shot("01_home_off")
        compose.onNodeWithText("Attiva").performClick()
        shot("02_disclosure")
        compose.onNodeWithText("Annulla").performClick()
        scenario.close()

        // 2) A week of use: service enabled, stats filled in, TikTok fully blocked.
        Settings.Secure.putString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "app.unreel/app.unreel.service.UnreelAccessibilityService",
        )
        val prefs = ctx.getSharedPreferences("unreel", Context.MODE_PRIVATE).edit()
        val reels = listOf(14, 22, 9, 31, 18, 25, 12)
        val apps = listOf(3, 5, 2, 6, 4, 3, 2)
        reels.indices.forEach { i ->
            val d = LocalDate.now().minusDays((6 - i).toLong())
            prefs.putInt("d_${d}_reels", reels[i]).putInt("d_${d}_apps", apps[i])
                .putLong("d_${d}_secs", reels[i] * 180L + apps[i] * 300L)
        }
        prefs.putInt("total_reels", reels.sum()).putInt("total_apps", apps.sum())
            .putLong("total_seconds", reels.sum() * 180L + apps.sum() * 300L)
            .putStringSet("app_blocked", setOf("tiktok"))
            .commit()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        shot("03_home_on")
        compose.onNode(hasScrollAction()).performScrollToIndex(4)
        shot("04_apps")
        compose.onNodeWithText("Non installate (4)").performClick()
        compose.onNode(hasScrollAction()).performScrollToIndex(8)
        shot("05_apps_more")

        compose.onNode(hasScrollAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("Impostazioni").performClick()
        shot("06_settings")

        Diagnostics.log("18:42:07 YouTube: Shorts closed (id=reel_recycler)")
        Diagnostics.log("18:45:31 Instagram: Reels closed (id=clips_viewer_view_pager)")
        Diagnostics.log("18:51:02 TikTok: app launch blocked")
        Diagnostics.put(
            Snapshot(
                "com.google.android.youtube", System.currentTimeMillis(), "id=reel_recycler",
                listOf(
                    "FrameLayout #content 100%",
                    "  RecyclerView #reel_recycler 100%",
                    "    FrameLayout #reel_player_page_container 100%",
                    "      ImageView #like_button \"Mi piace\" 1%",
                    "      ImageView #comments_button \"Commenti\" 1%",
                ),
            ),
        )
        compose.onNodeWithText("Diagnostica").performClick()
        shot("07_diagnostics")
        scenario.close()

        // 3) What you see when opening a fully blocked app.
        ActivityScenario.launch<BlockedActivity>(
            Intent(ctx, BlockedActivity::class.java).putExtra(BlockedActivity.EXTRA_APP_ID, "instagram"),
        )
        shot("08_blocked")
    }

    @Test
    fun banner() {
        Locale.setDefault(Locale.ITALY)
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val frame = android.widget.FrameLayout(activity).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#26303A"))
            setPadding(40, 60, 40, 60)
        }
        val v = Banner(activity).buildView("Shorts chiuso", "+3 min risparmiati · oggi 46 min")
        frame.addView(v, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.CENTER,
        ))
        activity.setContentView(frame)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        frame.captureRoboImage("$out/09_banner.png")
    }
}
