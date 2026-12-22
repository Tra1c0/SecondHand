// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.net.Uri
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.CharacterCodingException
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AgentDocumentIOTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val uri = Uri.parse("content://agent.test.documents/config.json")

    @Test fun unicodeAndBomReadCorrectlyAndInputIsClosed() {
        var closed = false
        val input = object : ByteArrayInputStream("\uFEFF{\"label\":\"Grüße 😀\"}".toByteArray()) {
            override fun close() { closed = true; super.close() }
        }
        shadowOf(app.contentResolver).registerInputStream(uri, input)
        assertEquals("{\"label\":\"Grüße 😀\"}", AgentDocumentIO.readJson(app, uri))
        assertTrue(closed)
    }

    @Test fun oversizedOrMalformedUtf8DoesNotReachAConfigurationParser() {
        shadowOf(app.contentResolver).registerInputStream(uri, ByteArrayInputStream(ByteArray(17)))
        assertFailsWith<IllegalArgumentException> { AgentDocumentIO.readJson(app, uri, 16) }
        shadowOf(app.contentResolver).registerInputStream(uri, ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)))
        assertFailsWith<CharacterCodingException> { AgentDocumentIO.readJson(app, uri) }
    }

    @Test fun oversizedExportIsRejectedBeforeOpeningOrTruncatingTheDocument() {
        var opened = 0
        val output = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) { opened++; output }
        assertFailsWith<IllegalArgumentException> { AgentDocumentIO.writeJson(app, uri, "ä".repeat(9), 16) }
        assertEquals(0, opened)
        AgentDocumentIO.writeJson(app, uri, "{\"a\":1}", 16)
        assertEquals(1, opened)
        assertEquals("{\"a\":1}", output.toString("UTF-8"))
    }

    @Test fun webAndRawFilesystemUrisAreNeverOpened() {
        for (value in listOf("https://example.invalid/config.json", "file:///private/config.json")) {
            val unsupported = Uri.parse(value)
            assertFailsWith<IllegalArgumentException> { AgentDocumentIO.readJson(app, unsupported) }
            assertFailsWith<IllegalArgumentException> { AgentDocumentIO.writeJson(app, unsupported, "{}") }
        }
    }

    // stage 121 (h F13): the backup, the log and the colours ended without a word when the target gave no stream
    @Test fun aTargetWithoutAStreamIsAFailureThatIsShown() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val uri = android.net.Uri.parse("content://test.provider/refused")
        org.robolectric.Robolectric.buildContentProvider(NoFileProvider::class.java).create("test.provider")
        assertEquals(null, context.contentResolver.openOutputStream(uri))
        assertTrue(runCatching { AgentDocumentIO.openForWriting(context, uri) }.isFailure)
        assertEquals(false, AgentDocumentIO.writeOrTell(context, uri) { it.write(1) })
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(context.getString(helium314.keyboard.latin.R.string.agent_file_not_written), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())

        val written = android.net.Uri.parse("content://agent.test.documents/log.txt")
        val out = java.io.ByteArrayOutputStream()
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerOutputStream(written, out)
        assertEquals(true, AgentDocumentIO.writeOrTell(context, written) { it.write(1) })
        assertEquals(1, out.size())
    }
}

/** A document provider that refuses a file without an exception, as some storage apps do. */
class NoFileProvider : android.content.ContentProvider() {
    override fun onCreate() = true
    override fun openFile(uri: Uri, mode: String): android.os.ParcelFileDescriptor? = null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): android.database.Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: android.content.ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: android.content.ContentValues?, selection: String?, args: Array<out String>?) = 0
}
