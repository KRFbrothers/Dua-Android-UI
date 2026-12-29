package ai.duagenai.design.feature.computers.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Parsing the owner-only `/api/computers` answers (backend API_CONTRACT.md, Computers). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ComputersRepositoryTest {
    @Test
    fun parsesComputersAndSkipsRowsWithoutAnId() {
        val array =
            JSONArray(
                """
                [
                  {"id":"pc1","name":"Fareed PC","platform":"windows","online":true,
                   "folders":["Dua","Photos"],"folderCount":2,"lastSeenAt":"2026-12-18T10:00:00Z"},
                  {"id":"","name":"No id"},
                  {"id":"pc2","name":"","platform":"linux","online":false}
                ]
                """.trimIndent(),
            )
        val computers = parseComputers(array)
        assertEquals(
            listOf(
                ComputerItem("pc1", "Fareed PC", "windows", online = true, folders = listOf("Dua", "Photos")),
                ComputerItem("pc2", "pc2", "linux", online = false, folders = emptyList()),
            ),
            computers,
        )
    }

    @Test
    fun parsesAPairCodeAndRejectsABodyWithoutOne() {
        assertEquals(
            PairCode("DUA-ABCD-EFGH", "2026-12-18T10:10:00Z"),
            parsePairCode("""{"code":"DUA-ABCD-EFGH","expiresAt":"2026-12-18T10:10:00Z"}"""),
        )
        assertNull(parsePairCode("""{"error":"nope"}"""))
        assertNull(parsePairCode("not json"))
    }
}
