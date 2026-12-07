package eu.kanade.tachiyomi.network

import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer

class ProgressResponseBody(
    private val responseBody: ResponseBody,
    private val listener: ProgressListener,
    private val existingSize: Long,
) : ResponseBody() {
    private val source: BufferedSource by lazy {
        object : ForwardingSource(responseBody.source()) {
            var totalBytesRead = existingSize
            override fun read(sink: Buffer, byteCount: Long): Long {
                val bytesRead = super.read(sink, byteCount)
                if (bytesRead != -1L) {
                    totalBytesRead += bytesRead
                    listener.update(totalBytesRead, contentLength(), false)
                } else {
                    listener.update(totalBytesRead, contentLength(), true)
                }
                return bytesRead
            }
        }.buffer()
    }

    override fun contentType(): MediaType? = responseBody.contentType()

    override fun contentLength(): Long = responseBody.contentLength() + existingSize

    override fun source(): BufferedSource = source
}