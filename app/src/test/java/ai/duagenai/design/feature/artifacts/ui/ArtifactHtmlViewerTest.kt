package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.model.ArtifactItem
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.feature.search.ui.matches
import ai.duagenai.design.feature.agentprofile.ui.matches

/** The Space viewer shows a Slides deck like a Website: as a page, with JavaScript off. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactHtmlViewerTest {

    @Test
    fun slidesIsShownAsHtmlByKindAndByType() {
        assertTrue(isHtmlArtifact(kind = "slides", type = "Slides", content = "plain words"))
        assertTrue(isHtmlArtifact(kind = "slides", type = "", content = "plain words"))
        assertTrue(isHtmlArtifact(kind = "", type = "Slides", content = "plain words"))
        assertTrue(isHtmlArtifact(kind = "", type = "Slides", content = "  <!doctype html><section></section>"))
    }

    @Test
    fun websiteAndPlainTextKeepTheirOldBehaviour() {
        assertTrue(isHtmlArtifact(kind = "website", type = "Website", content = "plain words"))
        assertTrue(isHtmlArtifact(kind = "", type = "Webpage", content = "plain words"))
        assertFalse(isHtmlArtifact(kind = "document", type = "Document", content = "plain words"))
    }

    @Test
    fun viewerWebViewKeepsJavaScriptAndFileAccessOff() {
        val webView = WebView(ApplicationProvider.getApplicationContext())
        webView.settings.javaScriptEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = true

        lockDownArtifactWebView(webView.settings)

        assertFalse(webView.settings.javaScriptEnabled)
        assertFalse(webView.settings.allowFileAccess)
        assertFalse(webView.settings.allowContentAccess)
    }

    @Test
    fun slidesFilterMatchesSlidesRowsOnly() {
        val deck = ArtifactItem(id = "sld1", title = "Cafe deck", type = "Slides", timestamp = "", sizeBytes = 1, kind = "slides")
        val page = ArtifactItem(id = "web1", title = "Cafe page", type = "Website", timestamp = "", sizeBytes = 1, kind = "website")
        assertEquals("slides", ArtifactFilter.Slides.kind)
        assertTrue(ArtifactFilter.entries.contains(ArtifactFilter.Slides))
        assertTrue(ArtifactFilter.Slides.matches(deck))
        assertFalse(ArtifactFilter.Slides.matches(page))
        assertFalse(ArtifactFilter.Webpage.matches(deck))
    }
}
