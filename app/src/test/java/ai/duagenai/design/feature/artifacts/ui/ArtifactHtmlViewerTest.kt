package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.feature.agentprofile.ui.matches
import ai.duagenai.design.feature.search.ui.matches
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
        webView.settings.blockNetworkLoads = false
        webView.settings.blockNetworkImage = false
        webView.settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        webView.settings.databaseEnabled = true
        webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
        webView.settings.setSupportMultipleWindows(true)

        lockDownArtifactWebView(webView.settings)

        assertFalse(webView.settings.javaScriptEnabled)
        assertFalse(webView.settings.allowFileAccess)
        assertFalse(webView.settings.allowContentAccess)
        assertTrue(webView.settings.blockNetworkLoads)
        assertTrue(webView.settings.blockNetworkImage)
        assertFalse(webView.settings.domStorageEnabled)
        @Suppress("DEPRECATION")
        assertFalse(webView.settings.databaseEnabled)
        assertEquals(WebSettings.LOAD_NO_CACHE, webView.settings.cacheMode)
        assertFalse(webView.settings.supportMultipleWindows())
    }

    @Test
    fun webViewClientInterceptsNetworkSubresourcesWithEmptyResponse() {
        val webView = WebView(ApplicationProvider.getApplicationContext())
        val client = createArtifactWebViewClient {}

        for (url in listOf(
            "https://tracker.example.com/pixel.png",
            "http://cdn.example.com/style.css",
            "file:///etc/hosts",
        )) {
            val response = client.shouldInterceptRequest(webView, fakeRequest(url = url))
            assertNotNull("Expected empty response for $url", response)
            assertEquals("text/plain", response!!.mimeType)
            assertEquals("UTF-8", response.encoding)
            assertEquals(0, response.data.readBytes().size)
        }

        val dataResponse =
            client.shouldInterceptRequest(
                webView,
                fakeRequest(url = "data:image/png;base64,iVBORw0KGgo="),
            )
        assertNull("Inline data: URI should not be blocked", dataResponse)
    }

    @Test
    fun webViewClientForwardsOnlyMainFrameUserGestureHttpsClicksToUrlOpener() {
        val webView = WebView(ApplicationProvider.getApplicationContext())
        val opened = mutableListOf<String>()
        val urlOpener = UrlOpener(UrlLauncher { opened += it })
        val client = createArtifactWebViewClient { urlOpener.open(it) }

        // User-gesture main-frame https:// click is forwarded to UrlOpener and blocked in-WebView.
        assertTrue(
            client.shouldOverrideUrlLoading(
                webView,
                fakeRequest(
                    url = "https://example.com/docs",
                    isMainFrame = true,
                    hasGesture = true,
                    isRedirect = false,
                ),
            ),
        )
        assertEquals(listOf("https://example.com/docs"), opened)

        // Automatic non-gesture navigation (e.g. <meta http-equiv="refresh">) is blocked without opening.
        assertTrue(
            client.shouldOverrideUrlLoading(
                webView,
                fakeRequest(
                    url = "https://example.com/meta-refresh",
                    isMainFrame = true,
                    hasGesture = false,
                    isRedirect = false,
                ),
            ),
        )

        // Redirects are blocked even if hasGesture is true.
        assertTrue(
            client.shouldOverrideUrlLoading(
                webView,
                fakeRequest(
                    url = "https://example.com/redirect",
                    isMainFrame = true,
                    hasGesture = true,
                    isRedirect = true,
                ),
            ),
        )

        // Subframe navigations are blocked without opening.
        assertTrue(
            client.shouldOverrideUrlLoading(
                webView,
                fakeRequest(
                    url = "https://example.com/iframe",
                    isMainFrame = false,
                    hasGesture = true,
                    isRedirect = false,
                ),
            ),
        )

        // Non-https schemes are rejected even on main-frame user gesture.
        for (unsafeUrl in listOf(
            "http://example.com/insecure",
            "intent://scan/#Intent;scheme=zxing;end",
            "javascript:alert(1)",
            "file:///data/local/tmp/x",
            "content://com.example.provider/secret",
            "tel:+15551234567",
        )) {
            assertTrue(
                client.shouldOverrideUrlLoading(
                    webView,
                    fakeRequest(
                        url = unsafeUrl,
                        isMainFrame = true,
                        hasGesture = true,
                        isRedirect = false,
                    ),
                ),
            )
        }

        assertEquals(listOf("https://example.com/docs"), opened)
    }

    @Test
    fun slidesFilterMatchesSlidesRowsOnly() {
        val deck =
            ArtifactItem(
                id = "sld1",
                title = "Cafe deck",
                type = "Slides",
                timestamp = "",
                sizeBytes = 1,
                kind = "slides",
            )
        val page =
            ArtifactItem(
                id = "web1",
                title = "Cafe page",
                type = "Website",
                timestamp = "",
                sizeBytes = 1,
                kind = "website",
            )
        assertEquals("slides", ArtifactFilter.Slides.kind)
        assertTrue(ArtifactFilter.entries.contains(ArtifactFilter.Slides))
        assertTrue(ArtifactFilter.Slides.matches(deck))
        assertFalse(ArtifactFilter.Slides.matches(page))
        assertFalse(ArtifactFilter.Webpage.matches(deck))
    }

    @Test
    fun codeArtifactMatchesByKindAndByType() {
        assertTrue(isCodeArtifact(kind = "code", type = "Code"))
        assertTrue(isCodeArtifact(kind = "code", type = "Document"))
        assertTrue(isCodeArtifact(kind = "", type = "Code"))
        assertTrue(isCodeArtifact(kind = "", type = "code"))
        assertFalse(isCodeArtifact(kind = "document", type = "Document"))
        assertFalse(isCodeArtifact(kind = "website", type = "Website"))
    }

    @Test
    fun formatArtifactShareBodyPrefersFullContentThenUrlThenPreview() {
        val fullContent = "Line 1\n" + "a".repeat(320)
        val item =
            ArtifactItem(
                id = "doc1",
                title = "Launch Spec",
                type = "Document",
                timestamp = "Just now",
                sizeBytes = 512,
                preview = "Short 280-char preview",
                kind = "document",
            )

        assertEquals(
            "Launch Spec\n$fullContent",
            formatArtifactShareBody(
                item = item,
                resolvedUrl = "https://example.com/file.md",
                contentOverride = fullContent,
            ),
        )
        assertEquals(
            "Launch Spec\nhttps://example.com/file.md",
            formatArtifactShareBody(
                item = item,
                resolvedUrl = "https://example.com/file.md",
                contentOverride = "   ",
            ),
        )
        assertEquals(
            "Launch Spec\nShort 280-char preview",
            formatArtifactShareBody(
                item = item,
                resolvedUrl = null,
                contentOverride = null,
            ),
        )
        assertEquals(
            "Empty Doc",
            formatArtifactShareBody(
                item = item.copy(title = "Empty Doc", preview = ""),
                resolvedUrl = null,
                contentOverride = null,
            ),
        )
    }

    private fun fakeRequest(
        url: String,
        isMainFrame: Boolean = true,
        hasGesture: Boolean = false,
        isRedirect: Boolean = false,
    ): WebResourceRequest =
        object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(url)

            override fun isForMainFrame(): Boolean = isMainFrame

            override fun isRedirect(): Boolean = isRedirect

            override fun hasGesture(): Boolean = hasGesture

            override fun getMethod(): String = "GET"

            override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf()
        }
}
