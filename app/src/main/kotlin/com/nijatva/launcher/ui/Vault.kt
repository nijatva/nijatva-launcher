package com.nijatva.launcher.ui

import android.content.Context
import android.content.Intent

/**
 * The launcher's side of Nijatva Vault.
 *
 * The vault is another app. The launcher never holds the master key and never shows vault
 * contents: a launcher surface is readable by screen capture and by anything drawing over
 * it. All this does is offer a shortcut that starts the vault, which then decides its own
 * lock state.
 */
object Vault {

    const val PACKAGE = "com.nijatva.vault"

    /** Release first, then a test build installed beside it. */
    private fun resolved(context: Context): String? =
        listOf(PACKAGE, "$PACKAGE.debug", "$PACKAGE.dev").firstOrNull { candidate ->
            runCatching { context.packageManager.getApplicationInfo(candidate, 0) }.isSuccess
        }

    /** True when the vault is installed. The shortcut is hidden when it is not. */
    fun isInstalled(context: Context): Boolean = resolved(context) != null

    /**
     * True when the vault says it is unlocked right now.
     *
     * Asked at the moment of use, never cached at launch — the vault can lock itself while
     * the launcher sits in the background.
     */
    fun isUnlocked(context: Context): Boolean = try {
        val pkg = resolved(context) ?: return false
        val uri = android.net.Uri.parse("content://$pkg.status")
        val answer = context.contentResolver.call(uri, "ping", null, null)
        answer?.getBoolean("unlocked", false) ?: false
    } catch (failed: Exception) {
        false
    }

    /** Starts the vault. It shows its own PIN pad or its last screen, as it decides. */
    fun open(context: Context): Boolean {
        val pkg = resolved(context) ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
