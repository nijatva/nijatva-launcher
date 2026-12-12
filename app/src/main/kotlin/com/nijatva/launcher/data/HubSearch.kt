package com.nijatva.launcher.data

import android.content.Context
import android.net.Uri

/**
 * Results from the Nijatva hub: the notes, files and photos the other apps have published.
 *
 * The hub is a separate app behind a signature permission, so this can fail for three
 * ordinary reasons — not installed, not signed with the suite key, an older hub. Every one of
 * them returns an empty list, and the launcher carries on showing apps.
 */
data class HubHit(
    val title: String,
    val snippet: String,
    val uri: String,
    val type: String,
    val app: String,
)

object HubSearch {

    private val ENDPOINT = Uri.parse("content://com.nijatva.hub/search")

    private val PROJECTION = arrayOf("app", "title", "snippet", "uri", "type")

    fun search(context: Context, query: String, limit: Int = 5): List<HubHit> {
        val q = query.trim()
        if (q.length < 2) return emptyList()

        return try {
            val uri = ENDPOINT.buildUpon()
                .appendQueryParameter("q", q)
                .appendQueryParameter("limit", limit.toString())
                .build()

            context.contentResolver.query(uri, PROJECTION, null, null, null)?.use { c ->
                val iApp = c.getColumnIndex("app")
                val iTitle = c.getColumnIndex("title")
                val iSnippet = c.getColumnIndex("snippet")
                val iUri = c.getColumnIndex("uri")
                val iType = c.getColumnIndex("type")

                buildList {
                    while (c.moveToNext() && size < limit) {
                        val target = if (iUri >= 0) c.getString(iUri) else null
                        if (target.isNullOrBlank()) continue
                        add(
                            HubHit(
                                title = if (iTitle >= 0) c.getString(iTitle).orEmpty() else "",
                                snippet = if (iSnippet >= 0) c.getString(iSnippet).orEmpty() else "",
                                uri = target,
                                type = if (iType >= 0) c.getString(iType).orEmpty() else "",
                                app = if (iApp >= 0) c.getString(iApp).orEmpty() else "",
                            )
                        )
                    }
                }
            } ?: emptyList()
        } catch (e: Exception) {
            // No hub, no permission, a hub that does not know this query: all the same here.
            emptyList()
        }
    }

    /** "com.nijatva.notes" -> "Notes", so the row can say where the result came from. */
    fun appLabel(pkg: String): String {
        if (pkg.isBlank()) return ""
        val tail = pkg.substringAfterLast('.')
        return tail.replaceFirstChar { it.uppercase() }
    }
}
