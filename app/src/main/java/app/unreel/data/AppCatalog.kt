package app.unreel.data

/**
 * How a supported app is handled.
 *  - [Kind.SHORTS_SECTION]: the app has a short-video section (Shorts, Reels, Spotlight...)
 *    that Unreel detects and closes, leaving the rest of the app usable.
 *  - [Kind.SHORT_FORM_ONLY]: the whole app is an endless short-video feed (TikTok & co.),
 *    so the only meaningful action is blocking the app.
 */
enum class Kind { SHORTS_SECTION, SHORT_FORM_ONLY }

/**
 * Signals that identify a full-screen short-video viewer inside an app.
 *
 * @param viewIds exact resource ids (without the "package:id/" prefix), checked first, fast path.
 * @param idKeywords substrings looked for in any resource id, as a fallback when the app renames ids.
 * @param idExcludes substrings that veto a keyword match (e.g. Instagram calls stories "reel").
 * @param descKeywords content-description / text substrings (lowercase) that, together with a
 *        large visible container, indicate the short-video viewer. Used for apps with obfuscated ids.
 * @param minCoverage fraction of the screen area the matching node must cover. Full-screen
 *        viewers cover almost everything; shelves and thumbnails in a feed don't.
 */
data class DetectionRule(
    val viewIds: List<String> = emptyList(),
    val idKeywords: List<String> = emptyList(),
    val idExcludes: List<String> = emptyList(),
    val descKeywords: List<String> = emptyList(),
    /** Whole content description (lowercase), for apps whose resource ids are obfuscated. */
    val descExact: List<String> = emptyList(),
    val minCoverage: Float = 0.55f,
)

data class TargetApp(
    val id: String,
    val name: String,
    /** Label of the short-video section, as the app itself calls it. */
    val sectionName: String,
    val packages: List<String>,
    val kind: Kind,
    val rule: DetectionRule = DetectionRule(),
    /** Detection still being tuned: shown with a "beta" badge. */
    val beta: Boolean = false,
)

object AppCatalog {

    val apps: List<TargetApp> = listOf(
        TargetApp(
            id = "youtube",
            name = "YouTube",
            sectionName = "Shorts",
            packages = listOf("com.google.android.youtube"),
            kind = Kind.SHORTS_SECTION,
            rule = DetectionRule(
                // YouTube calls Shorts "reel" internally.
                viewIds = listOf(
                    "reel_recycler",
                    "reel_player_page_container",
                    "reel_watch_player",
                    "reel_watch_fragment_root",
                    "reel_player_underlay",
                    "shorts_container",
                ),
                idKeywords = listOf("reel_watch", "reel_player", "reel_recycler", "shorts_player"),
                idExcludes = listOf("shelf", "thumbnail", "item"),
            ),
        ),
        TargetApp(
            id = "instagram",
            name = "Instagram",
            sectionName = "Reels",
            packages = listOf("com.instagram.android"),
            kind = Kind.SHORTS_SECTION,
            rule = DetectionRule(
                // Instagram calls Reels "clips"; "reel" means Stories here, so never match it.
                viewIds = listOf(
                    "clips_viewer_view_pager",
                    "clips_viewer_root",
                    "root_clips_layout",
                    "clips_video_container",
                    "clips_viewer_container",
                ),
                idKeywords = listOf("clips_viewer", "clips_video", "clips_root", "root_clips"),
                idExcludes = listOf("tray", "thumbnail", "grid", "netego", "preview"),
            ),
        ),
        TargetApp(
            id = "facebook",
            name = "Facebook",
            sectionName = "Reels",
            packages = listOf("com.facebook.katana"),
            kind = Kind.SHORTS_SECTION,
            beta = true,
            // Ids are obfuscated ("(name removed)"). The full-screen viewer, both in the Reels
            // tab and when a reel is opened from the feed, is a Button described exactly "Reel"
            // (Facebook 2026-12, same in Italian and English).
            rule = DetectionRule(descExact = listOf("reel"), minCoverage = 0.7f),
        ),
        TargetApp(
            id = "snapchat",
            name = "Snapchat",
            sectionName = "Spotlight",
            packages = listOf("com.snapchat.android"),
            kind = Kind.SHORTS_SECTION,
            beta = true,
            rule = DetectionRule(
                idKeywords = listOf("spotlight"),
                idExcludes = listOf("tab", "icon", "badge", "thumbnail"),
            ),
        ),
        TargetApp(
            id = "reddit",
            name = "Reddit",
            sectionName = "Video",
            packages = listOf("com.reddit.frontpage"),
            kind = Kind.SHORTS_SECTION,
            beta = true,
            rule = DetectionRule(
                idKeywords = listOf("video_feed", "fullbleed", "full_bleed", "immersive"),
                idExcludes = listOf("thumbnail", "preview"),
            ),
        ),
        TargetApp(
            id = "tiktok",
            name = "TikTok",
            sectionName = "Feed",
            packages = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go"),
            kind = Kind.SHORT_FORM_ONLY,
        ),
        TargetApp(
            id = "likee",
            name = "Likee",
            sectionName = "Feed",
            packages = listOf("video.like"),
            kind = Kind.SHORT_FORM_ONLY,
        ),
        TargetApp(
            id = "kwai",
            name = "Kwai",
            sectionName = "Feed",
            packages = listOf("com.kwai.video"),
            kind = Kind.SHORT_FORM_ONLY,
        ),
    )

    private val byPackage: Map<String, TargetApp> =
        apps.flatMap { app -> app.packages.map { it to app } }.toMap()

    fun forPackage(pkg: String?): TargetApp? = pkg?.let { byPackage[it] }

    fun byId(id: String): TargetApp? = apps.firstOrNull { it.id == id }
}
