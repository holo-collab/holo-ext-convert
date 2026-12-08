@file:OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)

package probe

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.async
import kotlin.coroutines.CoroutineContext

/** Single-threaded event loop: the module has one thread; host calls block. */
class LoopDispatcher : CoroutineDispatcher(), Delay {
    val queue = ArrayDeque<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) { queue.addLast(block) }
    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        if (timeMillis > 0) Host.sleep(timeMillis)
        queue.addLast(Runnable { continuation.resume(Unit) { _, _, _ -> } })
    }
}

fun <T> runSync(block: suspend CoroutineScope.() -> T): T {
    val loop = LoopDispatcher()
    val deferred = CoroutineScope(loop).async { block() }
    while (!deferred.isCompleted) {
        val task = loop.queue.removeFirstOrNull() ?: error("event loop empty but the call did not finish")
        task.run()
    }
    return deferred.getCompleted()
}

object Runner {
    // The extension class named by the APK manifest (probe.EntryClass is generated per extension): a SourceFactory or one Source.
    private val sources: List<Source> by lazy {
        when (val entry: Any = probe.EntryClass.create()) {
            is eu.kanade.tachiyomi.source.SourceFactory -> entry.createSources()
            is Source -> listOf(entry)
            else -> error("unknown entry class")
        }
    }

    private fun source(lang: String): Source = sources.firstOrNull { it.lang == lang } ?: error("no source for lang $lang")

    private fun esc(s: String?): String = s?.replace("\\", "\\\\")?.replace("\t", "\\t")?.replace("\n", "\\n") ?: ""

    private fun mangaWithUrl(url: String) = SManga.create().apply { this.url = url; title = "" }

    fun run(cmd: String): String {
        val parts = cmd.split(' ', limit = 3)
        val out = StringBuilder()
        when (parts[0]) {
            "version" -> out.append("2\n")
            "sources" -> sources.forEach {
                val site = (it as? eu.kanade.tachiyomi.source.online.HttpSource)?.let { s -> runCatching { s.baseUrl }.getOrNull() } ?: ""
                out.append(it.id).append('\t').append(it.lang).append('\t').append(esc(it.name)).append('\t').append(it.supportsLatest).append('\t').append(esc(site)).append('\n')
            }
            "popular", "latest", "search" -> {
                val src = source(parts[1])
                val page = when (parts[0]) {
                    "popular" -> runSync { src.getPopularManga(parts[2].toInt()) }
                    "latest" -> runSync { src.getLatestUpdates(parts[2].toInt()) }
                    else -> {
                        // "search <lang> <page>\t<query>"
                        val (n, q) = parts[2].split('\t', limit = 2).let { it[0].toInt() to it.getOrElse(1) { "" } }
                        runSync { src.getSearchManga(n, q, src.getFilterList()) }
                    }
                }
                out.append("hasNextPage\t").append(page.hasNextPage).append('\n')
                for (m in page.mangas) out.append(esc(m.url)).append('\t').append(esc(m.title)).append('\t').append(esc(m.thumbnail_url)).append('\n')
            }
            "image", "cover" -> {
                // "image <lang> <index>\t<page url>\t<image url>" or "cover <lang> <url>": the request the
                // app should send for the picture, with the source's headers and its cookies for that address.
                val src = source(parts[1]) as? eu.kanade.tachiyomi.source.online.HttpSource ?: error("not a web source")
                val req = if (parts[0] == "image") {
                    val f = parts[2].split('\t')
                    src.holoImageRequest(eu.kanade.tachiyomi.source.model.Page(f[0].toInt(), f.getOrElse(1) { "" }, f.getOrElse(2) { "" }))
                } else {
                    okhttp3.Request.Builder().url(parts[2]).headers(src.headers).build()
                }
                out.append("url\t").append(esc(req.url.toString())).append('\n')
                for (i in 0 until req.headers.size) out.append("header\t").append(esc(req.headers.name(i))).append('\t').append(esc(req.headers.value(i))).append('\n')
                if (req.header("Cookie") == null) {
                    val cookies = src.client.cookieJar().loadForRequest(req.url)
                    if (cookies.isNotEmpty()) out.append("header\tCookie\t").append(esc(cookies.joinToString("; ") { "${it.name}=${it.value}" })).append('\n')
                }
            }
            "details" -> {
                val upd = runSync { source(parts[1]).getMangaUpdate(mangaWithUrl(parts[2]), emptyList(), true, false) }
                val m = upd.manga
                out.append("title\t").append(esc(m.title)).append('\n')
                out.append("author\t").append(esc(m.author)).append('\n')
                out.append("artist\t").append(esc(m.artist)).append('\n')
                out.append("status\t").append(m.status).append('\n')
                out.append("genre\t").append(esc(m.genre)).append('\n')
                out.append("thumbnail\t").append(esc(m.thumbnail_url)).append('\n')
                out.append("description\t").append(esc(m.description)).append('\n')
            }
            "chapters" -> {
                val upd = runSync { source(parts[1]).getMangaUpdate(mangaWithUrl(parts[2]), emptyList(), false, true) }
                for (c in upd.chapters) out.append(esc(c.url)).append('\t').append(esc(c.name)).append('\t').append(c.chapter_number).append('\t').append(c.date_upload).append('\t').append(esc(c.scanlator)).append('\n')
            }
            "pages" -> {
                val ch = eu.kanade.tachiyomi.source.model.SChapter.create().apply { url = parts[2]; name = "" }
                val src = source(parts[1])
                val pages = runSync { src.getPageList(ch) }
                for (p in pages) {
                    val img = p.imageUrl ?: (src as? eu.kanade.tachiyomi.source.online.HttpSource)?.let { s -> runSync { s.getImageUrl(p) } }
                    out.append(p.index).append('\t').append(esc(p.url)).append('\t').append(esc(img)).append('\n')
                }
            }
            "filters" -> source(parts[1]).getFilterList().forEach { out.append(it.name).append('\n') }
            else -> out.append("unknown command\n")
        }
        return out.toString()
    }
}
