package ai.duagenai.design.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Artifacts v2 client: the new fields on list / create / revise responses,
 * `PUT /api/artifacts/:id` (rename, saved) and [ArtifactsRepository.update].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactsV2Test {

    private data class Call(val method: String, val url: String, val body: String?)

    private class FakeServer(private val answer: (Call) -> String) : HttpTransport {
        val calls = mutableListOf<Call>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
            val call = Call(method, url, body)
            calls += call
            return answer(call)
        }
    }

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        ApiConfig.overrideBaseUrl = null
        TokenStore.clear()
    }

    private val listJson = """
        {"artifacts":[
          {"id":"art_web","title":"Bakery Landing","type":"Website","timestamp":"Just now","sizeBytes":1200,"url":null,
           "kind":"website","saved":true,"source":"chat","conversationId":"11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa","agentId":"ui-critic"},
          {"id":"art_old","title":"Old deck","type":"Webpage","timestamp":"","sizeBytes":10}
        ]}
    """.trimIndent()

    private fun source(server: FakeServer) = RemoteArtifactsDataSource(
        baseUrl = ApiConfig.url("/api/artifacts"),
        client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
    )

    @Test
    fun `list reads kind, saved, source and the chat link, and an old row gets defaults`() = runBlocking {
        val items = source(FakeServer { listJson }).fetch()
        val web = items.first { it.id == "art_web" }
        assertEquals("website", web.kind)
        assertTrue(web.saved)
        assertEquals("chat", web.source)
        assertEquals("11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa", web.conversationId)
        assertEquals("ui-critic", web.agentId)
        val old = items.first { it.id == "art_old" }
        assertEquals("", old.kind)
        assertFalse(old.saved)
        assertEquals("manual", old.source)
        assertNull(old.conversationId)
        assertNull(old.agentId)
    }

    @Test
    fun `update sends PUT with only the changed fields and returns the stored row`() = runBlocking {
        val server = FakeServer { call ->
            assertEquals("PUT", call.method)
            """{"artifact":{"id":"art_web","title":"Bread page","type":"Website","kind":"website","saved":true}}"""
        }
        val stored = source(server).update("art_web", title = "Bread page")
        assertEquals("Bread page", stored.title)
        assertTrue(stored.saved)
        assertEquals("https://api.example/api/artifacts/art_web", server.calls.single().url)
        val body = JSONObject(server.calls.single().body!!)
        assertEquals("Bread page", body.getString("title"))
        assertFalse(body.has("saved"))

        source(server).update("art web/1", saved = false)
        assertEquals("https://api.example/api/artifacts/art%20web%2F1", server.calls.last().url)
        val second = JSONObject(server.calls.last().body!!)
        assertFalse(second.getBoolean("saved"))
        assertFalse(second.has("title"))
    }

    @Test
    fun `create keeps saved and kind so an undo re-add does not drop the bookmark`() = runBlocking {
        val server = FakeServer { call -> """{"artifact":${JSONObject(call.body!!)}}""" }
        val item = ArtifactItem(
            id = "art_a", title = "A", type = "Document", timestamp = "", sizeBytes = 1,
            kind = "document", saved = true, conversationId = "11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
        )
        val stored = source(server).add(item)
        val body = JSONObject(server.calls.single().body!!)
        assertTrue(body.getBoolean("saved"))
        assertEquals("document", body.getString("kind"))
        assertEquals("11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa", body.getString("conversationId"))
        assertFalse(body.has("agentId"))
        assertTrue(stored.saved)
    }

    @Test
    fun `repository update replaces the row in the loaded list and reports a refusal`() = runBlocking {
        val server = FakeServer { call ->
            when (call.method) {
                "GET" -> listJson
                "PUT" -> if (call.url.endsWith("/art_old")) {
                    """{"artifact":{"id":"art_old","title":"Old deck","type":"Webpage","saved":true}}"""
                } else {
                    throw HttpStatusException(404, """{"error":"That item was not found."}""")
                }
                else -> error("unexpected ${call.method}")
            }
        }
        val repo = ArtifactsRepository(dataSource = source(server))
        repo.load()
        assertEquals(WriteResult.Success, repo.update("art_old", saved = true))
        val loaded = (repo.state.value as ArtifactsUiState.Loaded).artifacts
        assertTrue(loaded.first { it.id == "art_old" }.saved)
        assertEquals(listOf("art_web", "art_old"), loaded.map { it.id })

        val refused = repo.update("art_missing", title = "x")
        assertTrue(refused is WriteResult.Failure)
        assertEquals("That item was not found.", (refused as WriteResult.Failure).message)
    }

    @Test
    fun `repository refuses a blank or over-long name before any request`() = runBlocking {
        val server = FakeServer { error("no request expected") }
        val repo = ArtifactsRepository(dataSource = source(server))
        assertTrue(repo.update("a", title = "   ") is WriteResult.Failure)
        assertTrue(repo.update("a", title = "x".repeat(201)) is WriteResult.Failure)
        assertTrue(server.calls.isEmpty())
    }

    @Test
    fun `in-memory source renames and bookmarks`() = runBlocking {
        val repo = ArtifactsRepository(
            seed = listOf(ArtifactItem(id = "a", title = "Draft", type = "Document", timestamp = "", sizeBytes = 0)),
            loadDelayMs = 0,
        )
        repo.load()
        assertEquals(WriteResult.Success, repo.update("a", title = "  Final  ", saved = true))
        val row = (repo.state.value as ArtifactsUiState.Loaded).artifacts.single()
        assertEquals("Final", row.title)
        assertTrue(row.saved)
    }

    // Artifact files and previews (backend 202612110001).

    @Test
    fun `list reads the stored file, preview and an https thumbnail only`() = runBlocking {
        val items = source(FakeServer {
            """{"artifacts":[
              {"id":"a_img","title":"Cat","type":"Image","kind":"image","filePath":"u1/f.png","mimeType":"image/png",
               "preview":"","thumbnailUrl":"https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.png?token=t"},
              {"id":"a_doc","title":"Notes","type":"Document","preview":"First lines","thumbnailUrl":null},
              {"id":"a_http","title":"Dog","type":"Image","thumbnailUrl":"http://img.example/dog.png"}]}"""
        }).fetch()
        val img = items.first { it.id == "a_img" }
        assertEquals("u1/f.png", img.filePath)
        assertEquals("image/png", img.mimeType)
        assertTrue(img.thumbnailUrl!!.startsWith("https://proj.supabase.co/"))
        val doc = items.first { it.id == "a_doc" }
        assertEquals("First lines", doc.preview)
        assertNull(doc.thumbnailUrl)
        assertNull(doc.filePath)
        assertNull("a plain-http link is never loaded", items.first { it.id == "a_http" }.thumbnailUrl)
    }

    @Test
    fun `an undo re-add sends the stored file back, and a plain create sends none`() = runBlocking {
        val server = FakeServer { call -> """{"artifact":${JSONObject(call.body!!)}}""" }
        val withFile = ArtifactItem(id = "a_img", title = "Cat", type = "Image", timestamp = "", sizeBytes = 1,
            filePath = "u1/f.png", mimeType = "image/png")
        source(server).add(withFile)
        source(server).add(withFile.copy(id = "a_doc", filePath = null, mimeType = null))
        val first = JSONObject(server.calls[0].body!!)
        assertEquals("u1/f.png", first.getString("filePath"))
        assertEquals("image/png", first.getString("mimeType"))
        assertFalse(JSONObject(server.calls[1].body!!).has("filePath"))
    }

    @Test
    fun `fileUrl asks the file route and refuses a non-https link`() = runBlocking {
        val good = FakeServer { """{"url":"https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.pdf?token=t","mimeType":"application/pdf","expiresIn":600}""" }
        assertEquals("https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.pdf?token=t", source(good).fileUrl("a 1"))
        assertEquals("GET https://api.example/api/artifacts/a%201/file", good.calls.single().let { "${it.method} ${it.url}" })
        val bad = FakeServer { """{"url":"http://evil.example/x"}""" }
        val error = runCatching { source(bad).fileUrl("a1") }.exceptionOrNull()
        assertTrue("expected ApiError, got $error", error is ApiError)
    }

    @Test
    fun `parseSignedFileUpload, parseTranscribedAudio, and mime mapping validate Phase 2A contracts`() {
        val signed = parseSignedFileUpload(
            """{"path":"u1/123-notes.pdf","uploadUrl":"https://proj.supabase.co/signed?t=1","headers":{"x-upsert":"true"},"kind":"document","mimeType":"application/pdf","maxBytes":52428800}""",
        )
        assertEquals("u1/123-notes.pdf", signed.path)
        assertEquals("https://proj.supabase.co/signed?t=1", signed.uploadUrl)
        assertEquals(mapOf("x-upsert" to "true"), signed.headers)
        assertEquals("document", signed.kind)
        assertEquals("application/pdf", signed.mimeType)
        assertEquals(52_428_800L, signed.maxBytes)

        val nonHttps = runCatching {
            parseSignedFileUpload("""{"path":"u1/f.pdf","uploadUrl":"http://proj.supabase.co/bad"}""")
        }.exceptionOrNull()
        assertTrue(nonHttps is ApiError)

        assertEquals("Hello world", parseTranscribedAudio("""{"transcript":"  Hello world ","provider":"gemini"}"""))
        assertEquals("Spreadsheet" to "data", artifactTypeAndKindFromMime("text/csv", "budget.csv"))
        assertEquals("Document" to "document", artifactTypeAndKindFromMime("application/pdf", "spec.pdf"))
        assertEquals("Audio" to "other", artifactTypeAndKindFromMime("audio/mp4", "voice.m4a"))
    }

    @Test
    fun `RemoteFilesDataSource signs upload, uploads bytes to signed URL, and transcribes audio`() = runBlocking {
        var putCall: Triple<String, Map<String, String>, Int>? = null
        val server = FakeServer { call ->
            when {
                call.url.endsWith("/api/files/sign") ->
                    """{"path":"u1/voice.m4a","uploadUrl":"https://proj.supabase.co/upload","headers":{"content-type":"audio/mp4"},"kind":"audio","mimeType":"audio/mp4"}"""
                call.url.endsWith("/api/files/transcribe") ->
                    """{"transcript":"Assalamu alaikum","provider":"gemini"}"""
                else -> """{}"""
            }
        }
        val files = RemoteFilesDataSource(
            client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
            putUploader = { url, headers, bytes -> putCall = Triple(url, headers, bytes.size) },
        )
        val signed = files.signUpload("voice.m4a", "audio/mp4", 4L)
        files.uploadSignedBytes(signed.uploadUrl, signed.headers, byteArrayOf(1, 2, 3, 4))
        val transcript = files.transcribeAudio(signed.path, "voice.m4a", "audio/mp4", 4L)

        assertEquals(Triple("https://proj.supabase.co/upload", mapOf("content-type" to "audio/mp4"), 4), putCall)
        assertEquals("Assalamu alaikum", transcript)
        val transcribePayload = JSONObject(server.calls.last().body!!)
        assertEquals("u1/voice.m4a", transcribePayload.getString("path"))
        assertEquals("voice.m4a", transcribePayload.getString("name"))
        assertEquals("audio/mp4", transcribePayload.getString("mimeType"))
        assertEquals(4L, transcribePayload.getLong("size"))
    }
}

