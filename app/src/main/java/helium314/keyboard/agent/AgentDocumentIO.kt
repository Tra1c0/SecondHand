// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import helium314.keyboard.agent.security.readBounded
import helium314.keyboard.latin.R
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Only user-picked SAF documents, with byte limits before parsing or truncating output. */
object AgentDocumentIO {
    fun readJson(context: Context, uri: Uri, limit: Int = 16_384): String {
        require(uri.scheme == "content" && limit in 1..1_048_576)
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBounded(limit) }
        return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    }

    /** Stage 121: the provider may refuse a stream with null instead of an exception; that is a failure, never a silent success. */
    fun openForWriting(context: Context, uri: Uri): OutputStream =
        context.contentResolver.openOutputStream(uri) ?: throw IOException("the file could not be opened")

    /** Writes the document the user picked; a failure is shown (and returned as false) instead of being lost or ending the app. */
    fun writeOrTell(context: Context, uri: Uri, write: (OutputStream) -> Unit): Boolean =
        runCatching { openForWriting(context, uri).use(write) }.onFailure {
            Handler(Looper.getMainLooper()).post { Toast.makeText(context, R.string.agent_file_not_written, Toast.LENGTH_LONG).show() }
        }.isSuccess

    fun writeJson(context: Context, uri: Uri, encoded: String, limit: Int = 16_384) {
        require(uri.scheme == "content" && limit in 1..1_048_576)
        val bytes = encoded.toByteArray(Charsets.UTF_8)
        require(bytes.size <= limit)
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
            it.write(bytes)
            it.flush()
        }
    }
}
