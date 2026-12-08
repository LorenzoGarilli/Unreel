package app.unreel.service

import app.unreel.data.AppCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain JVM tests: screens are described as fake node trees. */
class ReelDetectorTest {
    private val screen = Box(0, 0, 1080, 2400)

    private class Fake(
        override val viewId: String? = null,
        override val bounds: Box,
        override val isVisible: Boolean = true,
        override val text: CharSequence? = null,
        override val contentDescription: CharSequence? = null,
        override val className: CharSequence? = "android.widget.FrameLayout",
        val children: List<Fake> = emptyList(),
    ) : UiNode {
        override val childCount get() = children.size
        override fun child(i: Int) = children[i]
    }

    private val yt = AppCatalog.byId("youtube")!!
    private val ig = AppCatalog.byId("instagram")!!
    private fun id(pkg: String, name: String) = "$pkg:id/$name"
    private val YT = "com.google.android.youtube"
    private val IG = "com.instagram.android"

    @Test fun youtubeFullScreenShortsIsDetected() {
        val root = Fake(bounds = screen, children = listOf(
            Fake(id(YT, "reel_recycler"), screen, children = listOf(
                Fake(id(YT, "like_button"), Box(950, 1400, 1050, 1500)),
            )),
        ))
        assertEquals("id=reel_recycler", ReelDetector.detect(root, yt, YT)?.reason)
    }

    @Test fun youtubeShortsShelfInHomeFeedIsIgnored() {
        val root = Fake(bounds = screen, children = listOf(
            Fake(id(YT, "results"), screen, children = listOf(
                // A shelf of Shorts thumbnails: same family of ids, but small.
                Fake(id(YT, "reel_recycler"), Box(0, 900, 1080, 1500)),
                Fake(id(YT, "reel_player_page_container"), Box(0, 900, 360, 1500)),
            )),
        ))
        assertNull(ReelDetector.detect(root, yt, YT))
    }

    @Test fun hiddenViewerLeftInBackStackIsIgnored() {
        val root = Fake(bounds = screen, children = listOf(
            Fake(id(YT, "reel_recycler"), screen, isVisible = false),
        ))
        assertNull(ReelDetector.detect(root, yt, YT))
    }

    @Test fun renamedIdIsCaughtByKeywordFallback() {
        val root = Fake(bounds = screen, children = listOf(
            Fake(bounds = screen, children = listOf(Fake(id(YT, "reel_watch_pager_v2"), screen))),
        ))
        assertEquals("id~reel_watch_pager_v2", ReelDetector.detect(root, yt, YT)?.reason)
        // Without the deep walk only exact ids are checked.
        assertNull(ReelDetector.detect(root, yt, YT, deep = false))
    }

    @Test fun instagramReelsDetectedButStoriesAreNot() {
        val reels = Fake(bounds = screen, children = listOf(Fake(id(IG, "clips_viewer_view_pager"), screen)))
        assertNotNull(ReelDetector.detect(reels, ig, IG))

        // Instagram calls Stories "reel": a full-screen story must never be closed.
        val story = Fake(bounds = screen, children = listOf(Fake(id(IG, "reel_viewer_root"), screen)))
        assertNull(ReelDetector.detect(story, ig, IG))

        // Reels preview in the profile grid: keyword matches but it is excluded and small.
        val grid = Fake(bounds = screen, children = listOf(Fake(id(IG, "clips_grid_preview"), Box(0, 800, 540, 1400))))
        assertNull(ReelDetector.detect(grid, ig, IG))
    }

    @Test fun facebookReelViewerDetectedByDescriptionOnly() {
        val fb = AppCatalog.byId("facebook")!!
        val FB = "com.facebook.katana"
        // Real shape from Facebook 2026-12: obfuscated ids, viewer is a Button "Reel".
        val viewer = Fake(bounds = screen, children = listOf(
            Fake(bounds = Box(0, 104, 1080, 2116), contentDescription = "Reel", children = listOf(
                Fake(bounds = Box(0, 104, 1080, 2116), contentDescription = "Video"),
            )),
            Fake(id(FB, "(name removed)"), Box(180, 2116, 360, 2270), contentDescription = "Reels, tab 2 su 6"),
        ))
        assertEquals("desc=reel", ReelDetector.detect(viewer, fb, FB)?.reason)

        // A reel inside the Home feed is a smaller card, and other labels merely mention reels.
        val feed = Fake(bounds = screen, children = listOf(
            Fake(bounds = Box(0, 600, 1080, 1700), contentDescription = "Reel"),
            Fake(bounds = screen, contentDescription = "Visualizza i reel di Qualcuno"),
        ))
        assertNull(ReelDetector.detect(feed, fb, FB))
    }

    @Test fun deepWalkSkipsSmallSubtrees() {
        // A long feed of small cards: the walk must not open any of them.
        var opened = 0
        class Counting(bounds: Box, val kids: List<UiNode> = emptyList()) : UiNode {
            override val viewId: String? = null
            override val text: CharSequence? = null
            override val contentDescription: CharSequence? = null
            override val className: CharSequence? = null
            override val isVisible = true
            override val bounds = bounds
            override val childCount get() = kids.size
            override fun child(i: Int): UiNode { opened++; return kids[i] }
            // Real nodes resolve ids natively (no child walk); only the deep walk is measured.
            override fun findById(fullId: String): List<UiNode> = emptyList()
        }
        val cards = List(500) { i ->
            Counting(Box(0, 200 + i * 10, 1080, 400 + i * 10), List(5) { Counting(Box(0, 0, 100, 100)) })
        }
        val root = Counting(screen, listOf(Counting(screen, cards)))
        assertNull(ReelDetector.detect(root, yt, YT))
        assertEquals(1 + cards.size, opened)  // the list and its 500 cards, none of their 2500 children
    }

    @Test fun dumpHidesLabelsUnlessAsked() {
        val root = Fake(bounds = screen, children = listOf(
            Fake(id(IG, "message_text"), Box(0, 0, 1080, 200), text = "ciao Marco, ci vediamo alle 8"),
        ))
        assertFalse(ReelDetector.dump(root).joinToString().contains("Marco"))
        assertTrue(ReelDetector.dump(root, includeLabels = true).joinToString().contains("Marco"))
    }
}
