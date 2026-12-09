package probe

import eu.kanade.tachiyomi.network.NetworkHelper
import java.io.InputStream
import java.net.URL
import okhttp3.Request

/** URL.openStream (also what Kotlin's URL.readBytes and readText use): the module has no connections of its own, so the
 *  request goes through the module's network client like any other (cookies and interceptors included). */
fun fetchUrl(url: URL): InputStream {
    val resp = NetworkHelper.instance.client.newCall(Request.Builder().url(url.toString()).build()).execute()
    if (!resp.isSuccessful) {
        resp.close()
        throw java.io.IOException("HTTP error ${resp.code} for $url")
    }
    return resp.body!!.byteStream()
}
