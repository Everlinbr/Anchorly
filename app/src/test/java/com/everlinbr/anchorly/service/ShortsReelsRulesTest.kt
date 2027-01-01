package com.everlinbr.anchorly.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortsReelsRulesTest {
    @Test
    fun youtubeShortsRequiresFeedEvidenceRatherThanNavigationLabelAlone() {
        assertNull(
            ShortsReelsRules.detect(
                packageName = "com.google.android.youtube",
                visibleLabels = listOf("Shorts", "Home", "Subscriptions"),
                visibleViewIds = emptyList(),
            ),
        )
    }

    @Test
    fun youtubeShortsRecognizesPlayerSignals() {
        assertEquals(
            ShortVideoFeed.YOUTUBE_SHORTS,
            ShortsReelsRules.detect(
                packageName = "com.google.android.youtube",
                visibleLabels = listOf("Shorts video", "Remix this Short"),
                visibleViewIds = emptyList(),
            ),
        )
    }

    @Test
    fun instagramReelsRecognizesFeedViewId() {
        assertEquals(
            ShortVideoFeed.INSTAGRAM_REELS,
            ShortsReelsRules.detect(
                packageName = "com.instagram.android",
                visibleLabels = emptyList(),
                visibleViewIds = listOf("com.instagram.android:id/clips_viewer_container"),
            ),
        )
    }

    @Test
    fun instagramReelsRequiresFeedEvidenceRatherThanNavigationLabelAlone() {
        assertNull(
            ShortsReelsRules.detect(
                packageName = "com.instagram.android",
                visibleLabels = listOf("Reels", "Like", "Comment", "Share"),
                visibleViewIds = emptyList(),
            ),
        )
        assertEquals(
            ShortVideoFeed.INSTAGRAM_REELS,
            ShortsReelsRules.detect(
                packageName = "com.instagram.android",
                visibleLabels = listOf("Reels video", "Original audio"),
                visibleViewIds = emptyList(),
            ),
        )
    }

    @Test
    fun unrelatedPackagesAreNeverMatched() {
        assertNull(
            ShortsReelsRules.detect(
                packageName = "com.example.video",
                visibleLabels = listOf("Shorts", "Like this video", "Comments"),
                visibleViewIds = emptyList(),
            ),
        )
    }
}
