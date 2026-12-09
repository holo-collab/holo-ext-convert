package selftest

import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import okhttp3.Headers
import okhttp3.Request
import okhttp3.Response

/** A fake anime extension for the anime part of the self-test (holoconv/selftest.py, anime part): no network, canned
 *  answers, every kind of video server (direct, lazy, unresolved), filters and settings. */
class AnimeSelfTestSource : AnimeHttpSource(), ConfigurableAnimeSource {
    override val name = "animetest"
    override val lang = "en"
    override val id = 2L
    override val baseUrl = "https://animetest.invalid"

    private fun anime(url: String, title: String, thumb: String?) = SAnime.create().apply { this.url = url; this.title = title; thumbnail_url = thumb }

    class AuthorF : AnimeFilter.Text("Author")
    class SafeF : AnimeFilter.CheckBox("Safe only", true)
    class TagF(name: String) : AnimeFilter.TriState(name)
    class StatusF : AnimeFilter.Select<String>("Status", arrayOf("Any", "Ongoing", "Done"), 1)
    class OrderF : AnimeFilter.Sort("Order", arrayOf("Title", "Date"), null)
    class GenresF : AnimeFilter.Group<TagF>("Genres", listOf(TagF("Action"), TagF("Drama")))

    override fun getFilterList() = AnimeFilterList(AnimeFilter.Header("Filters can be combined"), AnimeFilter.Separator(), AuthorF(), SafeF(), TagF("Romance"), StatusF(), OrderF(), GenresF())

    override fun headersBuilder(): okhttp3.Headers.Builder = super.headersBuilder().add("Referer", "$baseUrl/")

    override fun setupPreferenceScreen(screen: androidx.preference.PreferenceScreen) {
        contractScreen(screen, getSourcePreferences())
        screen.addPreference(androidx.preference.ListPreference(screen.context).apply {
            key = "preferred_quality"; title = "Preferred quality"
            entries = arrayOf("480p", "720p", "1080p"); entryValues = arrayOf("480p", "720p", "1080p"); setDefaultValue("720p")
        })
    }

    private fun describe(list: List<AnimeFilter<*>>, out: MutableList<String>) {
        for (f in list) when (f) {
            is AnimeFilter.Header, is AnimeFilter.Separator -> {}
            is AnimeFilter.Group<*> -> describe(f.state.map { it as AnimeFilter<*> }, out)
            is AnimeFilter.Sort -> out.add("${f.name}=${f.state?.index ?: "none"}/${f.state?.ascending ?: "-"}")
            else -> out.add("${f.name}=${f.state}")
        }
    }

    // The app's loader wants every host import to be present (see SelfTest.kt): a module that never touches the network has none.
    private fun touchHost() {
        probe.Host.log("selftest")
        probe.Host.sleep(0)
        val prefs = android.app.Application.instance.getSharedPreferences("selftest", 0)
        prefs.edit().putString("k", "v").apply()
        prefs.getString("k", null)
        client.newCall(okhttp3.Request.Builder().url(baseUrl).build()).execute().close()
    }

    override suspend fun getPopularAnime(page: Int): AnimesPage {
        if (page == 99) touchHost()
        return popular(page)
    }

    private fun popular(page: Int) = AnimesPage(listOf(
        anime("/a/1", "One\tTabbed", "https://animetest.invalid/1.jpg"),
        anime("/a/2", "Two", null),
    ), page < 3)

    override suspend fun getLatestUpdates(page: Int) = AnimesPage(listOf(anime("/a/9", "Latest $page", "https://animetest.invalid/9.jpg")), false)

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
        val rows = ArrayList<String>()
        rows.add("query=$query")
        describe(filters, rows)
        rows.add("pref data_saver=${getSourcePreferences().getBoolean("data_saver", false)}")
        return AnimesPage(rows.map { anime("/s", it, null) }, false)
    }

    override suspend fun getAnimeDetails(anime: SAnime): SAnime = SAnime.create().apply {
        url = anime.url; title = "Details of ${anime.url}"; author = "An Author"; artist = ""; status = SAnime.COMPLETED
        genre = "Action, Drama"; thumbnail_url = "https://animetest.invalid/t.jpg"; description = "Line one\nLine two\twith a tab and a back\\slash"
    }

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = listOf(1, 2, 3, 10).map { n ->
        SEpisode.create().apply { url = "/e/$n"; name = if (n == 2) "Episode 2" else "Ep $n: the title"; episode_number = n.toFloat(); date_upload = if (n == 3) 1700000000000L else 0L; scanlator = if (n == 1) "Group" else null }
    }

    override suspend fun getHosterList(episode: SEpisode): List<Hoster> = when (episode.url) {
        // none marked by the extension: the module marks one by the extension's own "preferred_quality" setting
        "/e/5" -> listOf(Hoster("", Hoster.NO_HOSTER_LIST, listOf(Video("https://cdn.test/5/480.mp4", "480p"), Video("https://cdn.test/5/1080.mp4", "[SUBBED] 1080p"), Video("https://cdn.test/5/720.mp4", "720p"))))
        // none marked and nothing in the setting matches: the extension's own order, first video
        "/e/6" -> listOf(Hoster("", Hoster.NO_HOSTER_LIST, listOf(Video("https://cdn.test/6/a.m3u8", "Auto"), Video("https://cdn.test/6/b.mp4", "Other"))))
        else -> allHosters(episode)
    }

    private fun allHosters(episode: SEpisode): List<Hoster> = listOf(
        Hoster("", Hoster.NO_HOSTER_LIST, listOf(
            Video("https://cdn.test/${episode.url.substringAfterLast('/')}/720.mp4", "720p", 720, null, Headers.headersOf("Referer", "https://animetest.invalid/"), true,
                listOf(Track("https://cdn.test/s.vtt", "en")), listOf(Track("https://cdn.test/a.m4a", "ja"))),
            Video("https://cdn.test/${episode.url.substringAfterLast('/')}/master.m3u8", "Auto"),
        )),
        Hoster("https://hoster.test/embed/${episode.url.substringAfterLast('/')}", "Backup", null, "data \"two\"", true),
        Hoster("https://hoster.test/x", "Needs resolving", listOf(Video("https://animetest.invalid/watch/7", "480p", null, Headers.headersOf("A", "b"))), "", false),
    )

    override suspend fun getVideoList(hoster: Hoster): List<Video> =
        listOf(Video("https://cdn.test/lazy.mp4", "backup:${hoster.hosterUrl}:${hoster.internalData}:${hoster.hosterName}"))

    override suspend fun resolveVideo(video: Video): Video? =
        if (video.videoUrl.isNotEmpty()) video else video.copy(videoUrl = "https://cdn.test/resolved/" + video.videoPageUrl.substringAfterLast('/') + ".mp4", initialized = true)

    override fun popularAnimeRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun popularAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun latestUpdatesParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request = throw UnsupportedOperationException()
    override fun searchAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun animeDetailsParse(response: Response): SAnime = throw UnsupportedOperationException()
    override fun episodeListParse(response: Response): List<SEpisode> = throw UnsupportedOperationException()
}
