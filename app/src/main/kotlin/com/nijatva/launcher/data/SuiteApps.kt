package com.nijatva.launcher.data

/**
 * The suite, by package name.
 *
 * Written out rather than matched by prefix, because the launcher has to know which app is
 * the gallery and which is the camera — a prefix tells you it is ours, not what it does.
 * Every entry here is the applicationId the app actually ships with.
 */
object SuiteApps {

    const val CAMERA = "com.nijatva.camera"
    const val GALLERY = "com.nijatva.gallery"
    const val PHOTOS = "com.nijatva.photos"
    const val PHOTO_EDITOR = "com.nijatva.photo.editor"
    const val VIDEO = "com.nijatva.videoplayer"
    const val MUSIC = "com.nijatva.music.player"
    const val FILE = "com.nijatva.file"
    const val NOTES = "in.nijatva.notes"
    const val DIALER = "com.nijatva.dialer"
    const val CONTACTS = "com.nijatva.contacts"
    const val MESSAGES = "com.nijatva.messages"
    const val BROWSER = "in.nijatva.browser"
    const val UNISEARCH = "com.nijatva.unisearch"

    /** Every suite package, for "is this one of ours" checks that need a name. */
    val all: Set<String> = setOf(
        CAMERA, GALLERY, PHOTOS, PHOTO_EDITOR, VIDEO, MUSIC,
        FILE, NOTES, DIALER, CONTACTS, MESSAGES, BROWSER, UNISEARCH,
    )

    /**
     * Which suite app answers a launcher category, if any.
     *
     * This is the Nijatva-first rule in one table: when the app is installed, it wins over
     * whatever else the device has, until the user says otherwise.
     */
    val forCategory: Map<String, String> = mapOf(
        "gallery" to GALLERY,
        "video" to VIDEO,
        "music" to MUSIC,
        "camera" to CAMERA,
        "files" to FILE,
        "contacts" to CONTACTS,
        "notes" to NOTES,
    )

    /** The suite app that could hold a system role, if any. */
    val forRole: Map<String, String> = mapOf(
        "dialer" to DIALER,
        "sms" to MESSAGES,
        "browser" to BROWSER,
    )

    /** Where to send someone who does not have the app yet. */
    val repo: Map<String, String> = mapOf(
        UNISEARCH to "https://github.com/nijatva/nijatva-unisearch",
    )

    /** True when this package belongs to the suite. */
    /**
     * The package with a build suffix removed: `com.nijatva.camera.debug` -> `com.nijatva.camera`.
     *
     * The suite is tested with debug builds installed beside the release ones, so every
     * check here compares the base id and lets the suffix differ.
     */
    fun base(packageName: String): String = packageName
        .removeSuffix(".debug")
        .removeSuffix(".dev")
        .removeSuffix(".test")
        .removeSuffix(".staging")

    /** True when this is one of ours, release or a test build of one. */
    fun isSuite(packageName: String): Boolean = base(packageName) in all

    /** Every application id a suite app may ship under, release first. */
    fun variants(suitePackage: String): List<String> = listOf(
        suitePackage,
        "$suitePackage.debug",
        "$suitePackage.dev",
        "$suitePackage.test",
    )

    /** True when [packageName] is [suitePackage], under any build suffix. */
    fun matches(packageName: String, suitePackage: String): Boolean =
        base(packageName) == suitePackage

    /** The first variant of [suitePackage] that is installed, or null. */
    fun installedVariant(context: android.content.Context, suitePackage: String): String? =
        variants(suitePackage).firstOrNull { candidate ->
            runCatching { context.packageManager.getPackageInfo(candidate, 0) }.isSuccess
        }
}
