package com.linggou.app.backend

import android.content.Context
import android.os.Bundle
import android.os.ParcelFileDescriptor
import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.ApiEnvelope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

internal class PhoneClient(private val context: Context, private val sessions: SessionStore) {
    suspend inline fun <reified T : Any> request(command: PhoneRequest): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                val session = sessions.current()
                val extras = Bundle().apply {
                    putString("session", wire.encodeToString(session.copy(token = "")))
                }
                val request = wire.encodeToString<PhoneRequest>(command)
                val client = context.contentResolver.acquireContentProviderClient(context.packageName + ".backend")
                    ?: error("手机后端未启动")
                val response = client.use {
                    val result = it.call("execute", request, extras) ?: error("后端未响应")
                    @Suppress("DEPRECATION")
                    val pipe = result.getParcelable<ParcelFileDescriptor>("response") ?: error("响应为空")
                    ParcelFileDescriptor.AutoCloseInputStream(pipe).bufferedReader().use { reader -> reader.readText() }
                }
                val reply = wire.decodeFromString<ApiEnvelope<T>>(response)
                Result.success(reply.data ?: error(reply.message))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
