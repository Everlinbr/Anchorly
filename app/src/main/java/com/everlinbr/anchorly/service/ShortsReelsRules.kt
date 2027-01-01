package com.everlinbr.anchorly.service

enum class ShortVideoFeed {
    YOUTUBE_SHORTS,
    INSTAGRAM_REELS,
}

object ShortsReelsRules {
    private data class Rule(
        val packageName: String,
        val strongViewIdHints: Set<String>,
        val feedLabels: Set<String>,
        val contextLabels: Set<String>,
        val requiredContextMatches: Int,
    )

    private val rules = listOf(
        Rule(
            packageName = "com.google.android.youtube",
            strongViewIdHints = setOf("reel_player_page", "shorts_player"),
            feedLabels = setOf("shorts video", "shorts player"),
            contextLabels = setOf("remix this short", "create a short", "use this sound"),
            requiredContextMatches = 1,
        ),
        Rule(
            packageName = "com.instagram.android",
            strongViewIdHints = setOf("clips_viewer", "reel_viewer", "reels_viewer"),
            feedLabels = setOf("reels video", "reel video", "reels player"),
            contextLabels = setOf("original audio", "use audio"),
            requiredContextMatches = 1,
        ),
    )

    fun detect(
        packageName: String,
        visibleLabels: Iterable<String>,
        visibleViewIds: Iterable<String>,
    ): ShortVideoFeed? {
        val rule = rules.firstOrNull { it.packageName == packageName } ?: return null
        val labels = visibleLabels.map { it.normalizeForRule() }.toSet()
        val viewIds = visibleViewIds.map(String::lowercase).toSet()
        if (rule.strongViewIdHints.any { hint -> viewIds.any { it.contains(hint) } }) {
            return rule.feed
        }
        val hasFeedLabel = rule.feedLabels.any { it in labels }
        val matchingContextLabels = rule.contextLabels.count { expected ->
            labels.any { label -> label == expected || label.contains(expected) }
        }
        return rule.feed.takeIf { hasFeedLabel && matchingContextLabels >= rule.requiredContextMatches }
    }

    private val Rule.feed: ShortVideoFeed
        get() = when (packageName) {
            "com.google.android.youtube" -> ShortVideoFeed.YOUTUBE_SHORTS
            else -> ShortVideoFeed.INSTAGRAM_REELS
        }

    private fun String.normalizeForRule(): String =
        trim().lowercase().replace(Regex("\\s+"), " ")
}
