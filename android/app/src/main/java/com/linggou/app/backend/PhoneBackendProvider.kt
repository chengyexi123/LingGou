package com.linggou.app.backend

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import com.linggou.app.core.local.LocalWorkspaceStore
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.ApiEnvelope
import com.linggou.app.core.network.DirectAiClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import java.io.IOException

/** Android starts this private provider in :backend when the first request arrives. */
class PhoneBackendProvider : ContentProvider() {
    private val store by lazy { LocalWorkspaceStore(checkNotNull(context).applicationContext) }
    private val ai by lazy { DirectAiClient(checkNotNull(context).applicationContext) }

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        require(method == "execute")
        val request = requireNotNull(arg)
        val session = requireNotNull(extras?.getString("session"))
        // Stream large galleries and exported documents outside the Binder transaction.
        val pipe = openPipeHelper(Uri.EMPTY, "application/json", null, request) { output, _, _, _, _ ->
            val response = try {
                val command = wire.decodeFromString<PhoneRequest>(request)
                val service = PhoneService(store, ai, wire.decodeFromString<SessionState>(session))
                runBlocking { command.execute(service) }
            } catch (e: Exception) {
                wire.encodeToString(ApiEnvelope<Unit>(1, e.message ?: "手机后端处理失败"))
            }
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(output).use { it.write(response.toByteArray()) }
            } catch (_: IOException) {
                // The UI process closed the reader.
            }
        }
        return Bundle().apply { putParcelable("response", pipe) }
    }

    override fun getType(uri: Uri): String? = null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
