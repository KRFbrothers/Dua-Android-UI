package ai.duagenai.design.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The optional `tags` on an artifact row (v43 Space kit, used by [RelatedItems]). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactTagsTest {

    @Test
    fun tagsAreReadWhenTheServerSendsThem() {
        val item = parseArtifactObject(JSONObject("""{"id":"a1","title":"T","tags":[" Dua App ","","x"]}"""))!!
        assertEquals(listOf("Dua App", "x"), item.tags)
    }

    @Test
    fun aRowWithoutTagsHasNone() {
        val item = parseArtifactObject(JSONObject("""{"id":"a1","title":"T"}"""))!!
        assertEquals(emptyList<String>(), item.tags)
    }
}
