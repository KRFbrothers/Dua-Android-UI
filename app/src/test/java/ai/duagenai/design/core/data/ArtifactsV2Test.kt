package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactListQuery
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.RetryPolicy
import ai.duagenai.design.core.network.parseCursorPage
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Artifacts v2 client: the new fields on list / create / revise responses,
 * `PUT /api/artifacts/:id` (rename, saved) and [ArtifactsRepository.update].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactsV2Test {
    private data class Call(
        val method: String,
        val url: String,
        val body: String?,
    )

    private class FakeServer(
        private val answer: (Call) -> String,
    ) : HttpTransport {
        val calls = mutableListOf<Call>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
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

    private val listJson =
        """
        {"artifacts":[
          {"id":"art_web","title":"Bakery Landing","type":"Website","timestamp":"Just now","sizeBytes":1200,"url":null,
           "kind":"website","saved":true,"source":"chat","conversationId":"11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa","agentId":"ui-critic"},
          {"id":"art_old","title":"Old deck","type":"Webpage","timestamp":"","sizeBytes":10}
        ]}
        """.trimIndent()

    private fun source(server: FakeServer) =
        RemoteArtifactsDataSource(
            baseUrl = ApiConfig.url("/api/artifacts"),
            client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
        )

    @Test
    fun `list reads kind, saved, source and the chat link, and an old row gets defaults`() =
        runBlocking {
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
    fun `update sends PUT with only the changed fields and returns the stored row`() =
        runBlocking {
            val server =
                FakeServer { call ->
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
    fun `create keeps saved and kind so an undo re-add does not drop the bookmark`() =
        runBlocking {
            val server = FakeServer { call -> """{"artifact":${JSONObject(call.body!!)}}""" }
            val item =
                ArtifactItem(
                    id = "art_a",
                    title = "A",
                    type = "Document",
                    timestamp = "",
                    sizeBytes = 1,
                    kind = "document",
                    saved = true,
                    conversationId = "11111111-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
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
    fun `repository update replaces the row in the loaded list and reports a refusal`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when (call.method) {
                        "GET" -> {
                            listJson
                        }

                        "PUT" -> {
                            if (call.url.endsWith("/art_old")) {
                                """{"artifact":{"id":"art_old","title":"Old deck","type":"Webpage","saved":true}}"""
                            } else {
                                throw HttpStatusException(404, """{"error":"That item was not found."}""")
                            }
                        }

                        else -> {
                            error("unexpected ${call.method}")
                        }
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
    fun `repository refuses a blank or over-long name before any request`() =
        runBlocking {
            val server = FakeServer { error("no request expected") }
            val repo = ArtifactsRepository(dataSource = source(server))
            assertTrue(repo.update("a", title = "   ") is WriteResult.Failure)
            assertTrue(repo.update("a", title = "x".repeat(201)) is WriteResult.Failure)
            assertTrue(server.calls.isEmpty())
        }

    @Test
    fun `in-memory source renames and bookmarks`() =
        runBlocking {
            val repo =
                ArtifactsRepository(
                    seed =
                        listOf(
                            ArtifactItem(id = "a", title = "Draft", type = "Document", timestamp = "", sizeBytes = 0),
                        ),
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
    fun `list reads the stored file, preview and an https thumbnail only`() =
        runBlocking {
            val items =
                source(
                    FakeServer {
                        """{"artifacts":[
              {"id":"a_img","title":"Cat","type":"Image","kind":"image","filePath":"u1/f.png","mimeType":"image/png",
               "preview":"","thumbnailUrl":"https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.png?token=t","altText":"A cat on a sill"},
              {"id":"a_doc","title":"Notes","type":"Document","preview":"First lines","thumbnailUrl":null,"altText":"null"},
              {"id":"a_http","title":"Dog","type":"Image","thumbnailUrl":"http://img.example/dog.png"}]}"""
                    },
                ).fetch()
            val img = items.first { it.id == "a_img" }
            assertEquals("u1/f.png", img.filePath)
            assertEquals("image/png", img.mimeType)
            assertEquals("A cat on a sill", img.altText)
            assertTrue(img.thumbnailUrl!!.startsWith("https://proj.supabase.co/"))
            val doc = items.first { it.id == "a_doc" }
            assertEquals("First lines", doc.preview)
            assertNull(doc.altText)
            assertNull(doc.thumbnailUrl)
            assertNull(doc.filePath)
            assertNull("a plain-http link is never loaded", items.first { it.id == "a_http" }.thumbnailUrl)
        }

    @Test
    fun `an undo re-add sends the stored file back, and a plain create sends none`() =
        runBlocking {
            val server = FakeServer { call -> """{"artifact":${JSONObject(call.body!!)}}""" }
            val withFile =
                ArtifactItem(
                    id = "a_img",
                    title = "Cat",
                    type = "Image",
                    timestamp = "",
                    sizeBytes = 1,
                    filePath = "u1/f.png",
                    mimeType = "image/png",
                )
            source(server).add(withFile)
            source(server).add(withFile.copy(id = "a_doc", filePath = null, mimeType = null))
            val first = JSONObject(server.calls[0].body!!)
            assertEquals("u1/f.png", first.getString("filePath"))
            assertEquals("image/png", first.getString("mimeType"))
            assertFalse(JSONObject(server.calls[1].body!!).has("filePath"))
        }

    @Test
    fun `fileUrl asks the file route and refuses a non-https link`() =
        runBlocking {
            val good =
                FakeServer {
                    """{"url":"https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.pdf?token=t","mimeType":"application/pdf","expiresIn":600}"""
                }
            assertEquals(
                "https://proj.supabase.co/storage/v1/object/sign/dua-files/u1/f.pdf?token=t",
                source(good).fileUrl("a 1"),
            )
            assertEquals(
                "GET https://api.example/api/artifacts/a%201/file",
                good.calls.single().let { "${it.method} ${it.url}" },
            )
            val bad = FakeServer { """{"url":"http://evil.example/x"}""" }
            val error = runCatching { source(bad).fileUrl("a1") }.exceptionOrNull()
            assertTrue("expected ApiError, got $error", error is ApiError)
        }

    @Test
    fun `parseSignedFileUpload, parseTranscribedAudio, and mime mapping validate Phase 2A contracts`() {
        val signed =
            parseSignedFileUpload(
                """{"path":"u1/123-notes.pdf","uploadUrl":"https://proj.supabase.co/signed?t=1","headers":{"x-upsert":"true"},"kind":"document","mimeType":"application/pdf","maxBytes":52428800}""",
            )
        assertEquals("u1/123-notes.pdf", signed.path)
        assertEquals("https://proj.supabase.co/signed?t=1", signed.uploadUrl)
        assertEquals(mapOf("x-upsert" to "true"), signed.headers)
        assertEquals("document", signed.kind)
        assertEquals("application/pdf", signed.mimeType)
        assertEquals(52_428_800L, signed.maxBytes)

        val nonHttps =
            runCatching {
                parseSignedFileUpload("""{"path":"u1/f.pdf","uploadUrl":"http://proj.supabase.co/bad"}""")
            }.exceptionOrNull()
        assertTrue(nonHttps is ApiError)

        assertEquals("Hello world", parseTranscribedAudio("""{"transcript":"  Hello world ","provider":"gemini"}"""))
        assertEquals("Spreadsheet" to "data", artifactTypeAndKindFromMime("text/csv", "budget.csv"))
        assertEquals("Document" to "document", artifactTypeAndKindFromMime("application/pdf", "spec.pdf"))
        assertEquals("Audio" to "other", artifactTypeAndKindFromMime("audio/mp4", "voice.m4a"))
    }

    @Test
    fun `RemoteFilesDataSource signs upload, uploads bytes to signed URL, and transcribes audio`() =
        runBlocking {
            var putCall: Triple<String, Map<String, String>, Int>? = null
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/api/files/sign") -> {
                            """{"path":"u1/voice.m4a","uploadUrl":"https://proj.supabase.co/upload","headers":{"content-type":"audio/mp4"},"kind":"audio","mimeType":"audio/mp4"}"""
                        }

                        call.url.endsWith("/api/files/transcribe") -> {
                            """{"transcript":"Assalamu alaikum","provider":"gemini"}"""
                        }

                        else -> {
                            """{}"""
                        }
                    }
                }
            val files =
                RemoteFilesDataSource(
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

    // ------------------------------------------------------------ Space Phase 1

    private fun pagedSource(server: FakeServer) =
        RemoteArtifactsDataSource(
            baseUrl = ApiConfig.url("/api/artifacts"),
            client =
                JsonHttpClient(
                    transport = server,
                    tokenProvider = TokenStore.provider,
                    retryPolicy = RetryPolicy.None,
                ),
        )

    private fun row(id: String) = """{"id":"$id","title":"T $id","type":"Document","timestamp":"","sizeBytes":1}"""

    private val pageOne = """{"artifacts":[${row("a")},${row("b")}],"has_more":true,"next_cursor":"c2"}"""
    private val pageTwo = """{"artifacts":[${row("b")},${row("c")}],"has_more":false,"next_cursor":null}"""

    private fun ids(repo: ArtifactsRepository) = (repo.state.value as ArtifactsUiState.Loaded).artifacts.map { it.id }

    @Test
    fun `cursor pages append without duplicates and stop on the last page`() =
        runBlocking {
            val server = FakeServer { call -> if (call.url.contains("cursor=c2")) pageTwo else pageOne }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            assertEquals(listOf("a", "b"), ids(repo))
            assertTrue(repo.paging.value.hasMore)
            assertEquals("c2", repo.paging.value.nextCursor)
            assertTrue(
                server.calls
                    .first()
                    .url
                    .contains("limit=20"),
            )
            assertFalse(
                server.calls
                    .first()
                    .url
                    .contains("cursor="),
            )

            repo.loadNextPage()
            assertEquals(listOf("a", "b", "c"), ids(repo))
            assertFalse(repo.paging.value.hasMore)
            assertNull(repo.paging.value.nextCursor)

            // The last page: another call is a no-op.
            repo.loadNextPage()
            assertEquals(2, server.calls.size)
        }

    @Test
    fun `an old server shape is one last page`() =
        runBlocking {
            val repo = ArtifactsRepository(dataSource = pagedSource(FakeServer { listJson }))
            repo.load()
            assertEquals(2, ids(repo).size)
            assertFalse(repo.paging.value.hasMore)
            assertNull(repo.paging.value.nextCursor)

            val bare =
                parseCursorPage("""[${row("x")}]""", "artifacts", "Artifacts request") { parseArtifactObject(it) }
            assertEquals(listOf("x"), bare.items.map { it.id })
            assertFalse(bare.hasMore)

            // has_more missing: a cursor alone means more.
            val noFlag =
                parseCursorPage("""{"artifacts":[],"next_cursor":"n1"}""", "artifacts", "Artifacts request") {
                    parseArtifactObject(it)
                }
            assertTrue(noFlag.hasMore)
            assertEquals("n1", noFlag.nextCursor)
        }

    @Test
    fun `INVALID_CURSOR silently resets the cursor and reloads page 1`() =
        runBlocking {
            var stale = true
            val server =
                FakeServer { call ->
                    if (call.url.contains("cursor=c2") && stale) {
                        stale = false
                        throw HttpStatusException(400, """{"error":"Invalid cursor.","code":"INVALID_CURSOR"}""")
                    }
                    pageOne
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            val result = repo.loadNextPage()
            assertEquals(WriteResult.Success, result)
            assertEquals(listOf("a", "b"), ids(repo))
            assertNull("no inline error for a recovered cursor", repo.paging.value.loadMoreError)
            assertEquals("c2", repo.paging.value.nextCursor)
            assertEquals(3, server.calls.size)
            assertFalse(
                "page 1 again, without the stale cursor",
                server.calls
                    .last()
                    .url
                    .contains("cursor="),
            )
        }

    @Test
    fun `a failed next page keeps the loaded rows and the retry row appends it`() =
        runBlocking {
            var down = true
            val server =
                FakeServer { call ->
                    if (call.url.contains("cursor=c2")) {
                        if (down) throw HttpStatusException(503) else pageTwo
                    } else {
                        pageOne
                    }
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            val failed = repo.loadNextPage()
            assertTrue(failed is WriteResult.Failure)
            assertEquals(listOf("a", "b"), ids(repo))
            assertTrue(repo.paging.value.loadMoreError != null)
            assertFalse(repo.paging.value.loadingMore)

            down = false
            repo.retryNextPage()
            assertEquals(listOf("a", "b", "c"), ids(repo))
            assertNull(repo.paging.value.loadMoreError)
        }

    @Test
    fun `the list query sends search from 2 characters and the filters`() =
        runBlocking {
            val server = FakeServer { pageOne }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            assertTrue(
                repo.setListQuery(ArtifactListQuery(q = "b", type = "website", source = "chat", bookmarked = true)),
            )
            repo.load()
            val first = server.calls.last().url
            assertFalse(first.contains("q="))
            assertTrue(first.contains("type=website"))
            assertTrue(first.contains("source=chat"))
            assertTrue(first.contains("bookmarked=true"))

            repo.setListQuery(ArtifactListQuery(q = "bread page"))
            repo.load()
            assertTrue(
                server.calls
                    .last()
                    .url
                    .contains("q=bread%20page"),
            )
            assertFalse(repo.setListQuery(ArtifactListQuery(q = "bread page")))
        }

    @Test
    fun `bookmark PATCH is optimistic, rolls back on a real failure and falls back to PUT on an old server`() =
        runBlocking {
            var patchAnswer: (Call) -> String = { call ->
                val sent = JSONObject(call.body!!)
                """{"artifact":{"id":"a","title":"T a","type":"Document","saved":${sent.getBoolean("is_bookmarked")}}}"""
            }
            val server =
                FakeServer { call ->
                    when (call.method) {
                        "PATCH" -> patchAnswer(call)
                        "PUT" -> """{"artifact":{"id":"b","title":"T b","type":"Document","saved":true}}"""
                        else -> pageOne
                    }
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()

            assertEquals(ArtifactsRepository.BookmarkResult.Saved, repo.setBookmarked("a", true))
            val patch = server.calls.last()
            assertEquals("PATCH", patch.method)
            assertEquals("https://api.example/api/artifacts/a", patch.url)
            assertTrue(JSONObject(patch.body!!).getBoolean("is_bookmarked"))
            assertTrue((repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "a" }.saved)

            // A 503 rolls the row back.
            patchAnswer = { throw HttpStatusException(503) }
            val failed = repo.setBookmarked("a", false)
            assertTrue(failed is ArtifactsRepository.BookmarkResult.Failed)
            assertTrue((repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "a" }.saved)

            // No PATCH route (405): the bookmark travels on the old PUT.
            patchAnswer = { throw HttpStatusException(405) }
            assertEquals(ArtifactsRepository.BookmarkResult.Saved, repo.setBookmarked("b", true))
            assertEquals("PUT", server.calls.last().method)
            assertTrue(JSONObject(server.calls.last().body!!).getBoolean("saved"))
            assertTrue((repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "b" }.saved)
        }

    @Test
    fun `a refused bookmark (403 or 400) rolls back and is a failure, not a device bookmark`() =
        runBlocking {
            var status = 403
            val server =
                FakeServer { call ->
                    when (call.method) {
                        "PATCH" -> throw HttpStatusException(status, """{"error":"Not allowed."}""")
                        else -> pageOne
                    }
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            for (code in listOf(403, 400)) {
                status = code
                val result = repo.setBookmarked("a", true)
                assertTrue("$code must be Failed", result is ArtifactsRepository.BookmarkResult.Failed)
                assertFalse((repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "a" }.saved)
            }
        }

    @Test
    fun `a 403 on the artifact list is an owner-only error`() =
        runBlocking {
            val server = FakeServer { throw HttpStatusException(403, """{"error":"Owner only."}""") }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            val error = repo.state.value as ArtifactsUiState.Error
            assertTrue(error.ownerOnly)
            assertFalse(error.retryable)
        }

    @Test
    fun `editArtifact and restoreArtifactVersion hit the Studio endpoints and parse the returned version`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/edit") -> {
                            """
                            {"artifact":{"id":"art_web","title":"Bakery Landing","type":"Website","timestamp":"Just now","sizeBytes":42,"kind":"website"},
                             "version":{"id":"ver_2","artifactId":"art_web","versionNum":2,"content":"<h1>New</h1>","promptNote":"Edited directly","createdAt":"now"}}
                            """.trimIndent()
                        }

                        call.url.endsWith("/restore") -> {
                            """
                            {"artifact":{"id":"art_web","title":"Bakery Landing","type":"Website","timestamp":"Just now","sizeBytes":30,"kind":"website"},
                             "version":{"id":"ver_3","artifactId":"art_web","versionNum":3,"content":"<h1>Old</h1>","promptNote":"Restored from v1","createdAt":"now"}}
                            """.trimIndent()
                        }

                        else -> {
                            pageOne
                        }
                    }
                }
            val remote = source(server)

            val edited = remote.editArtifact("art_web", "<h1>New</h1>")!!
            val editCall = server.calls.last()
            assertEquals("POST", editCall.method)
            assertEquals("https://api.example/api/artifacts/art_web/edit", editCall.url)
            assertEquals("<h1>New</h1>", JSONObject(editCall.body!!).getString("content"))
            assertEquals(2, edited.second.versionNum)
            assertEquals("<h1>New</h1>", edited.second.content)

            val restored = remote.restoreArtifactVersion("art_web", "ver_1")!!
            val restoreCall = server.calls.last()
            assertEquals("POST", restoreCall.method)
            assertEquals("https://api.example/api/artifacts/art_web/restore", restoreCall.url)
            assertEquals("ver_1", JSONObject(restoreCall.body!!).getString("versionId"))
            assertEquals(3, restored.second.versionNum)
            assertEquals("<h1>Old</h1>", restored.second.content)
        }

    @Test
    fun `in-memory editArtifact and restoreArtifactVersion preserve history non-destructively`() =
        runBlocking {
            val mem =
                InMemoryArtifactsDataSource(
                    seed =
                        listOf(
                            ArtifactItem(
                                id = "a1",
                                title = "Site",
                                type = "Website",
                                timestamp = "now",
                                sizeBytes = 10L,
                            ),
                        ),
                    loadDelayMs = 0L,
                )
            val (_, v1) = mem.editArtifact("a1", "<p>v1</p>")!!
            val (_, v2) = mem.editArtifact("a1", "<p>v2</p>")!!
            val (_, v3) = mem.restoreArtifactVersion("a1", v1.id)!!

            val history = mem.fetchVersions("a1")
            assertEquals(listOf(3, 2, 1), history.map { it.versionNum })
            assertEquals("<p>v1</p>", v3.content)
            assertEquals("<p>v2</p>", v2.content)
        }

    @Test
    fun `concurrent refresh and silent load coalesce into one fetchFirstPage execution`() =
        runBlocking {
            val fetchCount = AtomicInteger(0)
            val firstEntered = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val inner =
                InMemoryArtifactsDataSource(
                    seed =
                        listOf(
                            ArtifactItem(
                                id = "a",
                                title = "A",
                                type = "Document",
                                timestamp = "",
                                sizeBytes = 1,
                            ),
                        ),
                    loadDelayMs = 0L,
                )
            val gatedSource =
                object : ArtifactsDataSource by inner {
                    override suspend fun getArtifacts(
                        q: String?,
                        type: String?,
                        source: String?,
                        bookmarked: Boolean?,
                        cursor: String?,
                        limit: Int,
                    ): ai.duagenai.design.core.network.CursorPage<ArtifactItem> {
                        val n = fetchCount.incrementAndGet()
                        if (n == 2) {
                            firstEntered.complete(Unit)
                            releaseFirst.await()
                        }
                        return inner.getArtifacts(q, type, source, bookmarked, cursor, limit)
                    }
                }
            val repo = ArtifactsRepository(dataSource = gatedSource)
            repo.load()
            assertEquals(1, fetchCount.get())
            assertEquals(1, repo.loadCount)

            val job1 = async { repo.refresh() }
            withTimeout(5_000) { firstEntered.await() }
            val job2 = async(start = CoroutineStart.UNDISPATCHED) { repo.refresh() }
            val job3 = async(start = CoroutineStart.UNDISPATCHED) { repo.load(showLoading = false) }

            releaseFirst.complete(Unit)
            awaitAll(job1, job2, job3)

            assertEquals(2, fetchCount.get())
            assertEquals(2, repo.loadCount)
            assertFalse(repo.isRefreshing.value)
            assertTrue(repo.state.value is ArtifactsUiState.Loaded)
        }

    @Test
    fun `mid-flight listQuery change drops stale results and runs trailing fetch for latest query`() =
        runBlocking {
            val queriesSeen = mutableListOf<String?>()
            val firstEntered = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val inner = InMemoryArtifactsDataSource(seed = emptyList(), loadDelayMs = 0L)
            val serverSource =
                object : ArtifactsDataSource by inner {
                    override val supportsServerQuery: Boolean = true

                    override suspend fun getArtifacts(
                        q: String?,
                        type: String?,
                        source: String?,
                        bookmarked: Boolean?,
                        cursor: String?,
                        limit: Int,
                    ): ai.duagenai.design.core.network.CursorPage<ArtifactItem> {
                        queriesSeen += q
                        if (queriesSeen.size == 1) {
                            firstEntered.complete(Unit)
                            releaseFirst.await()
                            val staleItem =
                                ArtifactItem(
                                    id = "stale",
                                    title = "Stale",
                                    type = "Document",
                                    timestamp = "",
                                    sizeBytes = 1,
                                )
                            return ai.duagenai.design.core.network
                                .CursorPage(items = listOf(staleItem))
                        }
                        val freshItem =
                            ArtifactItem(
                                id = "fresh_${q.orEmpty()}",
                                title = "Fresh",
                                type = "Document",
                                timestamp = "",
                                sizeBytes = 1,
                            )
                        return ai.duagenai.design.core.network
                            .CursorPage(items = listOf(freshItem))
                    }
                }
            val repo = ArtifactsRepository(dataSource = serverSource)
            repo.setListQuery(ArtifactListQuery(q = "first"))

            val firstJob = launch { repo.refresh() }
            withTimeout(5_000) { firstEntered.await() }

            // Multiple mid-flight query changes coalesce into one trailing fetch for the latest query.
            assertTrue(repo.setListQuery(ArtifactListQuery(q = "second")))
            val secondJob = launch(start = CoroutineStart.UNDISPATCHED) { repo.refresh() }
            assertTrue(repo.setListQuery(ArtifactListQuery(q = "third")))
            val thirdJob = launch(start = CoroutineStart.UNDISPATCHED) { repo.refresh() }

            releaseFirst.complete(Unit)
            firstJob.join()
            secondJob.join()
            thirdJob.join()

            assertEquals(listOf("first", "third"), queriesSeen)
            assertEquals(2, repo.loadCount)
            assertEquals(listOf("fresh_third"), ids(repo))
            assertFalse(repo.isRefreshing.value)
        }

    @Test
    fun `reviseArtifact, editArtifact, and restoreArtifactVersion update page-two rows in place`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.method == "GET" && call.url.contains("cursor=c2") -> {
                            pageTwo
                        }

                        call.method == "GET" -> {
                            pageOne
                        }

                        call.url.endsWith("/revise") -> {
                            """{"artifact":{"id":"c","title":"T c revised","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":10},"version":{"id":"ver_2","artifactId":"c",""" +
                                """"versionNum":2,"content":"Revised","promptNote":"Polish","createdAt":"now"}}"""
                        }

                        call.url.endsWith("/edit") -> {
                            """{"artifact":{"id":"c","title":"T c edited","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":20},"version":{"id":"ver_3","artifactId":"c",""" +
                                """"versionNum":3,"content":"Edited","promptNote":"Direct","createdAt":"now"}}"""
                        }

                        call.url.endsWith("/restore") -> {
                            """{"artifact":{"id":"c","title":"T c restored","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":15},"version":{"id":"ver_4","artifactId":"c",""" +
                                """"versionNum":4,"content":"Restored","promptNote":"Restore","createdAt":"now"}}"""
                        }

                        else -> {
                            error("Unexpected call: ${call.method} ${call.url}")
                        }
                    }
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            repo.loadNextPage()
            assertEquals(listOf("a", "b", "c"), ids(repo))
            val getCallsBefore = server.calls.count { it.method == "GET" }
            val loadCountBefore = repo.loadCount

            repo.reviseArtifact("c", "Polish")
            assertEquals(listOf("a", "b", "c"), ids(repo))
            val revisedRow = (repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "c" }
            assertEquals("T c revised", revisedRow.title)
            assertEquals(getCallsBefore, server.calls.count { it.method == "GET" })
            assertEquals(loadCountBefore, repo.loadCount)

            repo.editArtifact("c", "Edited")
            assertEquals(listOf("a", "b", "c"), ids(repo))
            val editedRow = (repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "c" }
            assertEquals("T c edited", editedRow.title)
            assertEquals(getCallsBefore, server.calls.count { it.method == "GET" })
            assertEquals(loadCountBefore, repo.loadCount)

            repo.restoreArtifactVersion("c", "ver_2")
            assertEquals(listOf("a", "b", "c"), ids(repo))
            val restoredRow = (repo.state.value as ArtifactsUiState.Loaded).artifacts.first { it.id == "c" }
            assertEquals("T c restored", restoredRow.title)
            assertEquals(getCallsBefore, server.calls.count { it.method == "GET" })
            assertEquals(loadCountBefore, repo.loadCount)
        }

    @Test
    fun `reviseArtifact, editArtifact, and restoreArtifactVersion leave unloaded state unchanged`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/revise") -> {
                            """{"artifact":{"id":"c","title":"T c revised","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":10},"version":{"id":"ver_2","artifactId":"c",""" +
                                """"versionNum":2,"content":"Revised","promptNote":"Polish","createdAt":"now"}}"""
                        }

                        call.url.endsWith("/edit") -> {
                            """{"artifact":{"id":"c","title":"T c edited","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":20},"version":{"id":"ver_3","artifactId":"c",""" +
                                """"versionNum":3,"content":"Edited","promptNote":"Direct","createdAt":"now"}}"""
                        }

                        call.url.endsWith("/restore") -> {
                            """{"artifact":{"id":"c","title":"T c restored","type":"Document",""" +
                                """"timestamp":"Now","sizeBytes":15},"version":{"id":"ver_4","artifactId":"c",""" +
                                """"versionNum":4,"content":"Restored","promptNote":"Restore","createdAt":"now"}}"""
                        }

                        else -> {
                            error("Unexpected GET when unloaded: ${call.method} ${call.url}")
                        }
                    }
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            assertTrue(repo.state.value is ArtifactsUiState.Loading)

            repo.reviseArtifact("c", "Polish")
            repo.editArtifact("c", "Edited")
            repo.restoreArtifactVersion("c", "ver_2")

            assertTrue(repo.state.value is ArtifactsUiState.Loading)
            assertEquals(0, repo.loadCount)
            assertEquals(0, server.calls.count { it.method == "GET" })
        }

    @Test
    fun `failed refresh preserves loaded list while explicit load emits Loading`() =
        runBlocking {
            var shouldFail = false
            val server =
                FakeServer {
                    if (shouldFail) throw HttpStatusException(503) else pageOne
                }
            val repo = ArtifactsRepository(dataSource = pagedSource(server))
            repo.load()
            assertEquals(listOf("a", "b"), ids(repo))

            shouldFail = true
            repo.refresh()
            assertEquals(listOf("a", "b"), ids(repo))
            assertTrue(repo.lastWriteError.value != null)
            assertFalse(repo.isRefreshing.value)

            // Explicit retry load(showLoading = true) transitions through Loading and surfaces Error on failure.
            val states = CopyOnWriteArrayList<ArtifactsUiState>()
            val collector =
                launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                    repo.state.collect { states += it }
                }
            try {
                repo.load(showLoading = true)
            } finally {
                collector.cancel()
            }
            assertTrue(states.any { it is ArtifactsUiState.Loading })
            assertTrue(repo.state.value is ArtifactsUiState.Error)
        }
}
