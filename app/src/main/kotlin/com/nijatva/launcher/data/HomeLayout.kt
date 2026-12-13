package com.nijatva.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/** One thing on a home page: an app, or a folder. */
sealed class HomeItem {
    data class App(val key: String) : HomeItem()
    data class FolderRef(val id: String) : HomeItem()
}

/** A folder: a name and the apps inside it, in the order they were added. */
data class Folder(
    val id: String,
    val name: String,
    val items: List<String>,
)

/**
 * The home screen's shape: which page holds what, and what each folder holds.
 *
 * Deliberately free of Android imports so it can be unit-tested on a plain JVM. Every
 * change returns a new layout instead of mutating one, which is what makes "restore after
 * process death" a matter of writing one JSON string rather than reconciling two copies.
 *
 * Invariants kept by [normalised]: at least one page, no empty page except when there is
 * only one, no folder with no apps, and no key in two places at once.
 */
data class HomeLayout(
    val pages: List<List<HomeItem>> = listOf(emptyList()),
    val folders: Map<String, Folder> = emptyMap(),
    val folderSeq: Int = 0,
) {

    fun page(index: Int): List<HomeItem> = pages.getOrElse(index) { emptyList() }

    /** True when this app sits on a page or inside a folder. */
    fun contains(key: String): Boolean =
        pages.any { page -> page.any { it is HomeItem.App && it.key == key } } ||
            folders.values.any { key in it.items }

    /** Every app key on the home screen, pages then folders. */
    fun allKeys(): List<String> =
        pages.flatMap { page -> page.mapNotNull { (it as? HomeItem.App)?.key } } +
            folders.values.flatMap { it.items }

    fun withAppAdded(pageIndex: Int, key: String): HomeLayout {
        if (contains(key)) return this
        val pages = pages.toMutableList()
        val page = pages.getOrElse(pageIndex) { emptyList() }.toMutableList()
        page.add(HomeItem.App(key))
        if (pageIndex in pages.indices) pages[pageIndex] = page else pages.add(page)
        return copy(pages = pages)
    }

    /** Removes the app from wherever it is: a page, a folder, or both. */
    fun withItemRemoved(key: String): HomeLayout {
        val pages = pages.map { page ->
            page.filterNot { it is HomeItem.App && it.key == key }
        }
        val folders = folders.mapValues { (_, folder) ->
            folder.copy(items = folder.items.filterNot { it == key })
        }
        return copy(pages = pages, folders = folders)
    }

    /** Moves one item to a position on a page. Indices are clamped, never thrown on. */
    /**
     * Exchanges two items in place.
     *
     * Dragging one icon onto another in a grid should exchange them, not shove the second
     * one along: the cell is what the user aimed at, and both keep the cell they were
     * dropped into. Insertion stays available as [withItemMoved] for a deliberate reorder.
     */
    fun withItemsSwapped(fromPage: Int, fromIndex: Int, toPage: Int, toIndex: Int): HomeLayout {
        val source = pages.getOrNull(fromPage)?.getOrNull(fromIndex) ?: return this
        val target = pages.getOrNull(toPage)?.getOrNull(toIndex) ?: return this
        if (fromPage == toPage && fromIndex == toIndex) return this

        val pages = pages.toMutableList()
        if (fromPage == toPage) {
            // One list, both writes: two copies would overwrite each other.
            val single = pages[fromPage].toMutableList()
            single[fromIndex] = target
            single[toIndex] = source
            pages[fromPage] = single
        } else {
            val from = pages[fromPage].toMutableList()
            val to = pages[toPage].toMutableList()
            from[fromIndex] = target
            to[toIndex] = source
            pages[fromPage] = from
            pages[toPage] = to
        }
        return copy(pages = pages)
    }

    /**
     * Moves an item to a cell, or does nothing when that cell is taken.
     *
     * The rule the references follow. [withItemsSwapped] stays available for the case where
     * exchanging two icons is what the user asked for.
     */
    fun withItemDroppedOnCell(
        fromPage: Int,
        fromIndex: Int,
        toPage: Int,
        toIndex: Int,
        columns: Int,
        rows: Int,
    ): HomeLayout {
        val source = pages.getOrNull(fromPage)?.getOrNull(fromIndex) ?: return this
        if (fromPage == toPage && fromIndex == toIndex) return this

        val placed = DropTarget.pageAsPlaced(
            pages.getOrNull(toPage).orEmpty().mapIndexed { index, item ->
                when (item) {
                    is HomeItem.App -> item.key
                    is HomeItem.FolderRef -> item.id
                } + "@$index"
            },
            columns,
        )
        val wanted = toIndex % columns to (toIndex / columns).coerceIn(0, rows - 1)
        val free = DropTarget.resolve(placed, wanted, columns, rows) ?: return this
        val targetIndex = free.second * columns + free.first
        return withItemMoved(fromPage, fromIndex, toPage, targetIndex.coerceAtMost(pages.getOrNull(toPage)?.size ?: 0))
    }

    fun withItemMoved(fromPage: Int, fromIndex: Int, toPage: Int, toIndex: Int): HomeLayout {
        val source = page(fromPage).getOrNull(fromIndex) ?: return this
        val pages = pages.toMutableList()
        val from = pages[fromPage].toMutableList()
        from.removeAt(fromIndex)
        pages[fromPage] = from

        val target = pages.getOrElse(toPage) { emptyList() }.toMutableList()
        val at = toIndex.coerceIn(0, target.size)
        target.add(at, source)
        if (toPage in pages.indices) pages[toPage] = target else pages.add(target)

        // Moving within one page: removing first shifts the target index left.
        return copy(pages = pages)
    }

    /** Creates a folder holding [keys] and puts it at the end of [pageIndex]. */
    fun withFolderCreated(name: String, keys: List<String>, pageIndex: Int): HomeLayout {
        val wanted = keys.filter { contains(it) }.distinct()
        if (wanted.isEmpty()) return this
        val seq = folderSeq + 1
        val id = "f$seq"
        var next = this
        for (key in wanted) next = next.withItemRemoved(key)
        val folder = Folder(id = id, name = name.trim().ifBlank { "Folder" }, items = wanted)
        val pages = next.pages.toMutableList()
        val page = pages.getOrElse(pageIndex) { emptyList() }.toMutableList()
        page.add(HomeItem.FolderRef(id))
        if (pageIndex in pages.indices) pages[pageIndex] = page else pages.add(page)
        return next.copy(pages = pages, folders = next.folders + (id to folder), folderSeq = seq)
    }

    fun withFolderRenamed(id: String, name: String): HomeLayout {
        val folder = folders[id] ?: return this
        val clean = name.trim().ifBlank { folder.name }
        return copy(folders = folders + (id to folder.copy(name = clean)))
    }

    /** Deletes the folder and puts its apps back on [pageIndex], in order. */
    fun withFolderRemoved(id: String, pageIndex: Int): HomeLayout {
        val folder = folders[id] ?: return this
        val pages = pages.map { page -> page.filterNot { it is HomeItem.FolderRef && it.id == id } }
            .toMutableList()
        val page = pages.getOrElse(pageIndex) { emptyList() }.toMutableList()
        page.addAll(folder.items.map { HomeItem.App(it) })
        if (pageIndex in pages.indices) pages[pageIndex] = page else pages.add(page)
        return copy(pages = pages, folders = folders - id)
    }

    fun withAppAddedToFolder(id: String, key: String): HomeLayout {
        val folder = folders[id] ?: return this
        if (key in folder.items) return this
        val stripped = withItemRemoved(key)
        val target = stripped.folders[id] ?: return this
        return stripped.copy(
            folders = stripped.folders + (id to target.copy(items = target.items + key)),
        )
    }

    fun withAppRemovedFromFolder(id: String, key: String, pageIndex: Int): HomeLayout {
        val folder = folders[id] ?: return this
        if (key !in folder.items) return this
        val trimmed = folder.copy(items = folder.items - key)
        val pages = pages.toMutableList()
        val page = pages.getOrElse(pageIndex) { emptyList() }.toMutableList()
        page.add(HomeItem.App(key))
        if (pageIndex in pages.indices) pages[pageIndex] = page else pages.add(page)
        return copy(
            pages = pages,
            folders = folders + (id to trimmed),
        )
    }

    fun withPageAdded(): HomeLayout = copy(pages = pages + listOf(emptyList()))

    fun withPageRemoved(index: Int): HomeLayout {
        if (pages.size <= 1) return this
        val removed = page(index)
        val kept = pages.filterIndexed { i, _ -> i != index }
        // A removed page's apps go to the page before it, so nothing is lost.
        val target = (index - 1).coerceAtLeast(0)
        val pages = kept.toMutableList()
        pages[target] = pages[target] + removed
        return copy(pages = pages)
    }

    /**
     * Drops what cannot be drawn: empty trailing pages, folders with no apps, and any
     * folder reference whose folder has gone. One page always survives.
     */
    fun normalised(): HomeLayout {
        val folders = folders.filterValues { it.items.isNotEmpty() }
        var pages = pages.map { page ->
            page.filterNot { it is HomeItem.FolderRef && it.id !in folders }
        }
        if (pages.isEmpty()) pages = listOf(emptyList())
        while (pages.size > 1 && pages.last().isEmpty()) pages = pages.dropLast(1)
        return copy(pages = pages, folders = folders)
    }

    fun toJson(): JSONObject {
        val pagesJson = JSONArray()
        for (page in pages) {
            val pageJson = JSONArray()
            for (item in page) {
                pageJson.put(
                    when (item) {
                        is HomeItem.App -> JSONObject()
                            .put("type", "app")
                            .put("key", item.key)

                        is HomeItem.FolderRef -> JSONObject()
                            .put("type", "folder")
                            .put("id", item.id)
                    },
                )
            }
            pagesJson.put(pageJson)
        }
        val foldersJson = JSONArray()
        for (folder in folders.values) {
            foldersJson.put(
                JSONObject()
                    .put("id", folder.id)
                    .put("name", folder.name)
                    .put("items", JSONArray(folder.items)),
            )
        }
        return JSONObject()
            .put("pages", pagesJson)
            .put("folders", foldersJson)
            .put("folderSeq", folderSeq)
    }

    companion object {
        val empty = HomeLayout()

        /** Builds a layout from one page of app keys — the shape every earlier version stored. */
        fun fromKeys(keys: List<String>): HomeLayout =
            HomeLayout(pages = listOf(keys.map { HomeItem.App(it) }))

        /** Null when the JSON is not a layout at all, so a bad backup is refused whole. */
        fun fromJson(json: JSONObject?): HomeLayout? {
            if (json == null) return null
            val pagesJson = json.optJSONArray("pages") ?: return null
            val pages = ArrayList<List<HomeItem>>(pagesJson.length())
            for (p in 0 until pagesJson.length()) {
                val pageJson = pagesJson.optJSONArray(p) ?: return null
                val page = ArrayList<HomeItem>(pageJson.length())
                for (i in 0 until pageJson.length()) {
                    val item = pageJson.optJSONObject(i) ?: return null
                    when (item.optString("type")) {
                        "app" -> {
                            val key = item.optString("key").takeIf { it.isNotBlank() } ?: return null
                            page.add(HomeItem.App(key))
                        }

                        "folder" -> {
                            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return null
                            page.add(HomeItem.FolderRef(id))
                        }

                        else -> return null
                    }
                }
                pages.add(page)
            }
            val foldersJson = json.optJSONArray("folders") ?: JSONArray()
            val folders = LinkedHashMap<String, Folder>()
            for (f in 0 until foldersJson.length()) {
                val obj = foldersJson.optJSONObject(f) ?: return null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
                val itemsJson = obj.optJSONArray("items") ?: JSONArray()
                val items = ArrayList<String>(itemsJson.length())
                for (i in 0 until itemsJson.length()) {
                    val key = itemsJson.optString(i).takeIf { it.isNotBlank() } ?: continue
                    items.add(key)
                }
                folders[id] = Folder(
                    id = id,
                    name = obj.optString("name").ifBlank { "Folder" },
                    items = items,
                )
            }
            return HomeLayout(
                pages = if (pages.isEmpty()) listOf(emptyList()) else pages,
                folders = folders,
                folderSeq = json.optInt("folderSeq", folders.size),
            )
        }
    }
}
