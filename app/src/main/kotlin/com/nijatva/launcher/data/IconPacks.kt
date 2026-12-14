package com.nijatva.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

/**
 * Icon packs.
 *
 * A pack is an ordinary app that ships `res/xml/appfilter.xml` listing
 * `<item component="ComponentInfo{pkg/cls}" drawable="name"/>` plus the drawables it names.
 * There is no API for this: the whole feature is reading another app's resources by name.
 *
 * The lookup order is the one every launcher uses — the pack's exact component, then its
 * package, then the app's own icon.
 */
object IconPacks {

    private val PACK_INTENTS = listOf(
        "org.adw.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "ch.deletescape.lawnchair.ICONPACK",
    )

    /** Every installed pack, as (packageName, label), sorted by label. */
    fun available(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, String>()
        for (action in PACK_INTENTS) {
            val intent = Intent(action).addCategory(Intent.CATEGORY_DEFAULT)
            val resolved = try {
                pm.queryIntentActivities(intent, 0)
            } catch (denied: Exception) {
                emptyList()
            }
            for (info in resolved) {
                val packageName = info.activityInfo.packageName
                if (packageName == context.packageName) continue
                if (found.containsKey(packageName)) continue
                found[packageName] = info.loadLabel(pm).toString()
            }
        }
        return found.map { it.key to it.value }.sortedBy { it.second.lowercase() }
    }

    /** The label of the pack in use, or "System" when none is. */
    fun labelFor(context: Context, packageName: String): String {
        if (packageName.isBlank()) return "System"
        return available(context).firstOrNull { it.first == packageName }?.second ?: "System"
    }

    /** component/package -> drawable name, read once per pack. */
    private val filterCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()

    fun clearCache() = filterCache.clear()

    /** The icon this pack gives the app, or null when it has none. */
    fun iconFor(
        context: Context,
        packPackage: String,
        appPackage: String,
        component: String?,
    ): Drawable? {
        if (packPackage.isBlank()) return null
        val pm = context.packageManager
        val resources: Resources = try {
            pm.getResourcesForApplication(packPackage)
        } catch (missing: PackageManager.NameNotFoundException) {
            return null
        }

        val candidates = buildList {
            component?.let {
                add(it)
                add("ComponentInfo{$it}")
            }
            add(appPackage)
            add("ComponentInfo{$appPackage}")
        }

        val mapping = parse(resources, packPackage)
        for (candidate in candidates) {
            val drawableName = mapping[candidate] ?: continue
            val id = resources.getIdentifier(drawableName, "drawable", packPackage)
            if (id > 0) {
                return try {
                    @Suppress("DEPRECATION")
                    resources.getDrawable(id, null)
                } catch (bad: Exception) {
                    null
                }
            }
        }
        return null
    }

    private fun parse(resources: Resources, packPackage: String): Map<String, String> {
        filterCache[packPackage]?.let { return it }

        val mapping = HashMap<String, String>()
        val parser = openFilter(resources, packPackage)
        if (parser != null) {
            try {
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        var component: String? = null
                        var drawable: String? = null
                        for (index in 0 until parser.attributeCount) {
                            when (parser.getAttributeName(index)) {
                                "component" -> component = parser.getAttributeValue(index)
                                "drawable" -> drawable = parser.getAttributeValue(index)
                            }
                        }
                        if (component != null && drawable != null) mapping[component] = drawable
                    }
                    event = parser.next()
                }
            } catch (bad: Exception) {
                // A malformed pack contributes nothing.
            }
        }
        filterCache[packPackage] = mapping
        return mapping
    }

    /** Packs put the filter in res/xml or in assets; both are legal, so both are tried. */
    private fun openFilter(resources: Resources, packPackage: String): XmlPullParser? {
        val id = resources.getIdentifier("appfilter", "xml", packPackage)
        if (id > 0) {
            return try {
                resources.getXml(id)
            } catch (bad: Exception) {
                null
            }
        }
        return try {
            val stream = resources.assets.open("appfilter.xml")
            Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(stream, "utf-8")
            }
        } catch (missing: Exception) {
            null
        }
    }
}
