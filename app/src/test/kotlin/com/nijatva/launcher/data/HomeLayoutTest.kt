package com.nijatva.launcher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The home layout is the one part of the launcher that can be tested without a device,
 * so it is tested properly: every operation, the invariants, and the JSON round trip.
 */
class HomeLayoutTest {

    private fun layoutOf(vararg keys: String): HomeLayout =
        keys.fold(HomeLayout.empty) { layout, key -> layout.withAppAdded(0, key) }

    @Test
    fun `an empty layout still has one page`() {
        assertEquals(1, HomeLayout.empty.pages.size)
        assertTrue(HomeLayout.empty.pages[0].isEmpty())
        assertEquals(1, HomeLayout.empty.normalised().pages.size)
    }

    @Test
    fun `apps land on the page they were added to`() {
        val layout = HomeLayout.empty.withAppAdded(0, "a").withAppAdded(0, "b")
        assertEquals(listOf<HomeItem>(HomeItem.App("a"), HomeItem.App("b")), layout.page(0))
    }

    @Test
    fun `the same app is never added twice`() {
        val layout = layoutOf("a", "a")
        assertEquals(1, layout.allKeys().count { it == "a" })
    }

    @Test
    fun `an app can live on a later page`() {
        val layout = HomeLayout.empty.withPageAdded().withAppAdded(1, "b")
        assertTrue(layout.page(0).isEmpty())
        assertEquals(listOf<HomeItem>(HomeItem.App("b")), layout.page(1))
    }

    @Test
    fun `removing an app takes it off a page and out of a folder`() {
        val layout = layoutOf("a", "b")
            .withFolderCreated("Work", listOf("b"), 0)
            .withItemRemoved("b")
        assertFalse(layout.contains("b"))
        assertTrue(layout.folders.getValue("f1").items.isEmpty())
    }

    @Test
    fun `an item moves within a page`() {
        val layout = layoutOf("a", "b", "c").withItemMoved(0, 0, 0, 2)
        assertEquals(
            listOf<HomeItem>(HomeItem.App("b"), HomeItem.App("c"), HomeItem.App("a")),
            layout.page(0),
        )
    }

    @Test
    fun `an item moves to another page`() {
        val layout = layoutOf("a", "b").withPageAdded().withItemMoved(0, 0, 1, 0)
        assertEquals(listOf<HomeItem>(HomeItem.App("b")), layout.page(0))
        assertEquals(listOf<HomeItem>(HomeItem.App("a")), layout.page(1))
    }

    @Test
    fun `a move with an index past the end lands at the end instead of throwing`() {
        val layout = layoutOf("a", "b").withItemMoved(0, 0, 0, 99)
        assertEquals(listOf<HomeItem>(HomeItem.App("b"), HomeItem.App("a")), layout.page(0))
    }

    @Test
    fun `a move from a page that does not exist changes nothing`() {
        val layout = layoutOf("a")
        assertEquals(layout, layout.withItemMoved(5, 0, 0, 0))
    }

    @Test
    fun `creating a folder moves its apps inside and leaves one tile`() {
        val layout = layoutOf("a", "b", "c").withFolderCreated("Work", listOf("a", "b"), 0)
        val folder = layout.folders.getValue("f1")
        assertEquals("Work", folder.name)
        assertEquals(listOf("a", "b"), folder.items)
        assertEquals(
            listOf<HomeItem>(HomeItem.App("c"), HomeItem.FolderRef("f1")),
            layout.page(0),
        )
    }

    @Test
    fun `folder ids do not collide after a delete and a create`() {
        val layout = layoutOf("a", "b")
            .withFolderCreated("One", listOf("a"), 0)
            .withFolderRemoved("f1", 0)
            .withFolderCreated("Two", listOf("b"), 0)
        assertEquals("f2", layout.folders.keys.single())
    }

    @Test
    fun `a folder can be renamed and a blank name is ignored`() {
        val layout = layoutOf("a").withFolderCreated("Work", listOf("a"), 0)
        assertEquals("Job", layout.withFolderRenamed("f1", "  Job  ").folders.getValue("f1").name)
        assertEquals("Work", layout.withFolderRenamed("f1", "   ").folders.getValue("f1").name)
    }

    @Test
    fun `deleting a folder puts its apps back on the page`() {
        val layout = layoutOf("a", "b", "c")
            .withFolderCreated("Work", listOf("a", "b"), 0)
            .withFolderRemoved("f1", 0)
        assertTrue(layout.folders.isEmpty())
        assertEquals(
            listOf<HomeItem>(HomeItem.App("c"), HomeItem.App("a"), HomeItem.App("b")),
            layout.page(0),
        )
    }

    @Test
    fun `an app added to a folder leaves the page`() {
        val layout = layoutOf("a", "b")
            .withFolderCreated("Work", listOf("a"), 0)
            .withAppAddedToFolder("f1", "b")
        assertEquals(listOf("a", "b"), layout.folders.getValue("f1").items)
        assertEquals(listOf<HomeItem>(HomeItem.FolderRef("f1")), layout.page(0))
    }

    @Test
    fun `an app removed from a folder returns to the page`() {
        val layout = layoutOf("a", "b")
            .withFolderCreated("Work", listOf("a", "b"), 0)
            .withAppRemovedFromFolder("f1", "a", 0)
        assertEquals(listOf("b"), layout.folders.getValue("f1").items)
        assertEquals(listOf<HomeItem>(HomeItem.FolderRef("f1"), HomeItem.App("a")), layout.page(0))
    }

    @Test
    fun `removing a page keeps its apps`() {
        val layout = layoutOf("a").withPageAdded().withAppAdded(1, "b")
        val after = layout.withPageRemoved(1)
        assertEquals(1, after.pages.size)
        assertTrue(after.contains("a"))
        assertTrue(after.contains("b"))
    }

    @Test
    fun `the last page cannot be removed`() {
        val layout = layoutOf("a")
        assertEquals(layout, layout.withPageRemoved(0))
    }

    @Test
    fun `normalising drops empty trailing pages and orphaned folder references`() {
        val layout = HomeLayout(
            pages = listOf(
                listOf(HomeItem.App("a"), HomeItem.FolderRef("gone")),
                emptyList(),
                emptyList(),
            ),
            folders = emptyMap(),
        ).normalised()
        assertEquals(1, layout.pages.size)
        assertEquals(listOf<HomeItem>(HomeItem.App("a")), layout.page(0))
    }

    @Test
    fun `normalising drops a folder that lost every app`() {
        val layout = layoutOf("a")
            .withFolderCreated("Work", listOf("a"), 0)
            .withItemRemoved("a")
            .normalised()
        assertTrue(layout.folders.isEmpty())
        assertTrue(layout.pages.all { it.isEmpty() })
    }

    @Test
    fun `a layout survives a JSON round trip`() {
        val layout = layoutOf("a", "b", "c")
            .withFolderCreated("Work", listOf("a", "b"), 0)
            .withPageAdded()
            .withAppAdded(1, "d")
        val restored = HomeLayout.fromJson(JSONObject(layout.toJson().toString()))
        assertEquals(layout, restored)
    }

    @Test
    fun `JSON that is not a layout is refused, not half-read`() {
        assertNull(HomeLayout.fromJson(null))
        assertNull(HomeLayout.fromJson(JSONObject("""{"schema":3}""")))
        assertNull(HomeLayout.fromJson(JSONObject("""{"pages":"nope"}""")))
        assertNull(
            HomeLayout.fromJson(JSONObject("""{"pages":[[{"type":"app"}]]}""")),
        )
        assertNull(
            HomeLayout.fromJson(JSONObject("""{"pages":[[{"type":"what","key":"a"}]]}""")),
        )
    }

    @Test
    fun `the old single-list shape becomes page one`() {
        val layout = HomeLayout.fromKeys(listOf("a", "b"))
        assertEquals(listOf<HomeItem>(HomeItem.App("a"), HomeItem.App("b")), layout.page(0))
        assertTrue(layout.folders.isEmpty())
    }

    @Test
    fun `a key survives being moved between a folder and a page ten times`() {
        var layout = layoutOf("a", "b").withFolderCreated("Work", listOf("a"), 0)
        repeat(10) {
            layout = layout.withAppAddedToFolder("f1", "b")
            layout = layout.withAppRemovedFromFolder("f1", "b", 0)
        }
        assertNotNull(layout.folders["f1"])
        assertEquals(listOf("a"), layout.folders.getValue("f1").items)
        assertEquals(1, layout.allKeys().count { it == "b" })
    }

    @Test
    fun swappingExchangesTheTwoItems() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"), HomeItem.App("b"))))
        val swapped = layout.withItemsSwapped(0, 0, 0, 1)
        assertEquals(HomeItem.App("b"), swapped.page(0)[0])
        assertEquals(HomeItem.App("a"), swapped.page(0)[1])
    }

    @Test
    fun swappingWithItselfChangesNothing() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"))))
        assertEquals(layout, layout.withItemsSwapped(0, 0, 0, 0))
    }

    @Test
    fun swappingAnItemThatIsNotThereLeavesTheLayoutAlone() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"))))
        assertEquals(layout, layout.withItemsSwapped(0, 5, 0, 0))
    }

    @Test
    fun swappingLosesNothing() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"), HomeItem.App("b"), HomeItem.App("c"))))
        val swapped = layout.withItemsSwapped(0, 0, 0, 2)
        assertEquals(setOf("a", "b", "c"), swapped.allKeys().toSet())
        assertEquals(3, swapped.page(0).size)
    }

    @Test
    fun droppingOnAnOccupiedCellMovesNothing() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"), HomeItem.App("b"))))
        val after = layout.withItemDroppedOnCell(0, 0, 0, 1, columns = 4, rows = 4)
        assertEquals(layout, after)
    }

    @Test
    fun droppingOnAFreeCellMovesTheItem() {
        val layout = HomeLayout(listOf(listOf(HomeItem.App("a"), HomeItem.App("b"))))
        val after = layout.withItemDroppedOnCell(0, 0, 0, 5, columns = 4, rows = 4)
        assertEquals(2, after.page(0).size)
        assertEquals(setOf("a", "b"), after.allKeys().toSet())
    }
}
