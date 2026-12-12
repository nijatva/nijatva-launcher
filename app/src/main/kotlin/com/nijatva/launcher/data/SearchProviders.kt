package com.nijatva.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Where a search goes.
 *
 * Three kinds, because that is what the device actually offers: the launcher's own app
 * search, an app that searches (the suite's UniSearch, Pixel Search), and a website.
 * A provider that needs an app is listed even when the app is missing — the row then says
 * so and offers a way to get it, instead of the option silently not existing.
 */
data class SearchProvider(
    val id: String,
    val label: String,
    val kind: Kind,
    /** The app that answers this provider, for [Kind.APP]. */
    val packageName: String? = null,
    /** The URL template, `%s` where the query goes, for [Kind.WEB]. */
    val url: String? = null,
    /** Where to send someone who does not have the app. */
    val installUrl: String? = null,
) {
    enum class Kind { LOCAL, APP, WEB }
}

object SearchProviders {

    const val LOCAL = "local"

    /** In the order the picker shows them: ours first, then the rest. */
    val all: List<SearchProvider> = listOf(
        SearchProvider("local", "App search", SearchProvider.Kind.LOCAL),
        SearchProvider(
            id = "unisearch",
            label = "Nijatva UniSearch",
            kind = SearchProvider.Kind.APP,
            packageName = SuiteApps.UNISEARCH,
            installUrl = "https://github.com/nijatva/nijatva-unisearch",
        ),
        SearchProvider(
            id = "google",
            label = "Google",
            kind = SearchProvider.Kind.WEB,
            url = "https://www.google.com/search?q=%s",
        ),
        SearchProvider(
            id = "youtube",
            label = "YouTube",
            kind = SearchProvider.Kind.WEB,
            url = "https://www.youtube.com/results?search_query=%s",
        ),
        SearchProvider(
            id = "pixelsearch",
            label = "Pixel Search",
            kind = SearchProvider.Kind.APP,
            packageName = "rk.android.app.pixelsearch",
            installUrl = "https://play.google.com/store/apps/details?id=rk.android.app.pixelsearch",
        ),
        SearchProvider(
            id = "wikipedia",
            label = "Wikipedia",
            kind = SearchProvider.Kind.WEB,
            url = "https://en.wikipedia.org/w/index.php?search=%s",
        ),
        SearchProvider(
            id = "github",
            label = "GitHub",
            kind = SearchProvider.Kind.WEB,
            url = "https://github.com/search?q=%s",
        ),
        SearchProvider(
            id = "ddg",
            label = "DuckDuckGo",
            kind = SearchProvider.Kind.WEB,
            url = "https://duckduckgo.com/?q=%s",
        ),
        SearchProvider(
            id = "ecosia",
            label = "Ecosia",
            kind = SearchProvider.Kind.WEB,
            url = "https://www.ecosia.org/search?q=%s",
        ),
        SearchProvider(
            id = "presearch",
            label = "Presearch",
            kind = SearchProvider.Kind.WEB,
            url = "https://presearch.com/search?q=%s",
        ),
        SearchProvider(
            id = "bing",
            label = "Bing",
            kind = SearchProvider.Kind.WEB,
            url = "https://www.bing.com/search?q=%s",
        ),
    )

    fun byId(id: String): SearchProvider =
        all.firstOrNull { it.id == id } ?: all.first()

    /** The package that answers this provider, release or a test build of it. */
    fun resolvedPackage(context: Context, provider: SearchProvider): String? {
        val base = provider.packageName ?: return null
        return SuiteApps.installedVariant(context, base)
    }

    fun isAvailable(context: Context, provider: SearchProvider): Boolean = when (provider.kind) {
        SearchProvider.Kind.LOCAL -> true
        SearchProvider.Kind.APP -> resolvedPackage(context, provider) != null
        SearchProvider.Kind.WEB -> true
    }

    /**
     * The intent that runs this search, or null when the provider is an app that is not
     * installed.
     */
    fun intentFor(
        context: Context,
        provider: SearchProvider,
        query: String,
        customUrl: String = "",
    ): Intent? {
        val trimmed = query.trim()
        return when (provider.kind) {
            SearchProvider.Kind.APP -> {
                val pkg = resolvedPackage(context, provider) ?: return null
                // An app that searches gets the query as a search action; the suite answers
                // ASSIST, everything else gets the standard ACTION_WEB_SEARCH.
                if (SuiteApps.matches(pkg, SuiteApps.UNISEARCH)) {
                    Intent(Intent.ACTION_ASSIST)
                        .putExtra(Intent.EXTRA_TEXT, trimmed)
                        .setPackage(pkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                } else {
                    Intent(Intent.ACTION_WEB_SEARCH)
                        .putExtra(android.app.SearchManager.QUERY, trimmed)
                        .setPackage(pkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

            SearchProvider.Kind.WEB -> {
                val template = provider.url?.takeIf { it.contains("%s") } ?: customUrl
                if (template.isBlank() || !template.contains("%s")) return null
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(template.replace("%s", Uri.encode(trimmed))),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            SearchProvider.Kind.LOCAL -> null
        }
    }
}
