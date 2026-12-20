package dev.sagor.mika.youtube.data.newpipe

import okhttp3.OkHttpClient
import okhttp3.Request as OkHttpRequest
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Anonymous OkHttp-backed [Downloader] for NewPipeExtractor.
 *
 * Intentionally never reads or attaches Google/YouTube account session cookies so that stream
 * resolution and public metadata extraction stay anonymous.
 */
class NewPipeDownloader(
    baseClient: OkHttpClient = defaultOkHttpClient()
) : Downloader() {

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        val url = request.url()
        val dataToSend = request.dataToSend()
        val body = if (dataToSend != null) {
            dataToSend.toRequestBody(null)
        } else if (method.equals("POST", ignoreCase = true) || method.equals("PUT", ignoreCase = true)) {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }

        val builder = OkHttpRequest.Builder()
            .url(url)
            .method(method, body)
            .header("User-Agent", DEFAULT_USER_AGENT)

        request.headers().forEach { (headerName, headerValues) ->
            if (headerName.equals("Cookie", ignoreCase = true) ||
                headerName.equals("Authorization", ignoreCase = true)
            ) {
                return@forEach
            }
            builder.removeHeader(headerName)
            headerValues.forEach { v -> builder.addHeader(headerName, v) }
        }

        val response = try {
            client.newCall(builder.build()).execute()
        } catch (io: IOException) {
            throw io
        } catch (t: Throwable) {
            throw IOException("Network request failed for $url: ${t.message}", t)
        }

        response.use { res ->
            if (res.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val responseBody = res.body?.string()
            val latestUrl = res.request.url.toString()
            return Response(
                res.code,
                res.message,
                res.headers.toMultimap(),
                responseBody,
                latestUrl
            )
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_SEC = 15L
        private const val READ_TIMEOUT_SEC = 20L
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
    }
}
