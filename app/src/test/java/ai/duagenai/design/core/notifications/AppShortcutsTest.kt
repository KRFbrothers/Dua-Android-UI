package ai.duagenai.design.core.notifications

import ai.duagenai.design.R
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.MainActivity
import android.content.Context
import android.content.res.XmlResourceParser
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

/** The app icon's shortcuts (res/xml/shortcuts.xml) start this app's activity and open the screen they name. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppShortcutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun eachTag(
        name: String,
        read: (XmlResourceParser) -> Unit,
    ) = context.resources.getXml(R.xml.shortcuts).use { xml ->
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType == XmlPullParser.START_TAG && xml.name == name) read(xml)
        }
    }

    @Test
    fun everyShortcutStartsThisApp() {
        val intents = mutableListOf<Pair<String, String>>()
        eachTag("intent") { xml ->
            intents += xml.getAttributeValue(ANDROID_NS, "targetPackage") to
                xml.getAttributeValue(ANDROID_NS, "targetClass")
        }
        assertEquals(List(3) { context.packageName to MainActivity::class.java.name }, intents)
    }

    @Test
    fun theShortcutsOpenANewChatVoiceAndTasks() {
        val targets = mutableListOf<String>()
        eachTag("extra") { xml ->
            assertEquals(DuaNotificationManager.EXTRA_NAV_TARGET, xml.getAttributeValue(ANDROID_NS, "name"))
            targets += xml.getAttributeValue(ANDROID_NS, "value")
        }
        val screens = targets.map { DuaNotificationManager.parseNavTarget(it) }
        assertEquals(3, screens.size)
        assertEquals(true, (screens[0] as DuaNavKey.Chat).isNew)
        assertEquals(listOf(DuaNavKey.VoiceLive, DuaNavKey.Tasks), screens.drop(1))
    }

    @Test
    fun aNewChatIsNewEachTime() {
        assertNotEquals(
            DuaNotificationManager.parseNavTarget(DuaNotificationManager.NAV_TARGET_NEW_CHAT),
            DuaNotificationManager.parseNavTarget(DuaNotificationManager.NAV_TARGET_NEW_CHAT),
        )
    }

    @Test
    fun everyShortcutHasItsIcon() {
        eachTag("shortcut") { xml ->
            assertNotNull(ContextCompat.getDrawable(context, xml.getAttributeResourceValue(ANDROID_NS, "icon", 0)))
        }
    }
}
