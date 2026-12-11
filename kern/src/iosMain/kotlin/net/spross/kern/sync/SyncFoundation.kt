package net.spross.kern.sync

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

/** A sync's bodies as Foundation data, so the iOS transport hands URLSession no byte-by-byte copy. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
object SyncFoundation {

    fun body(request: SyncRequest): NSData? = request.body?.let { bytes ->
        if (bytes.isEmpty()) NSData()
        else bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
    }

    fun response(status: Int, etag: String?, body: NSData?): SyncResponse {
        val size = body?.length?.toInt() ?: 0
        val bytes = ByteArray(size)
        if (body != null && size > 0) bytes.usePinned { memcpy(it.addressOf(0), body.bytes, body.length) }
        return SyncResponse(status, etag, bytes)
    }
}
