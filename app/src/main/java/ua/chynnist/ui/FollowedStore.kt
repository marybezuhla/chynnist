package ua.chynnist.ui

import android.content.Context

/**
 * The documents followed, newest first: kept on this phone only (no account, nothing sent anywhere).
 * Unreadable means none.
 */
object FollowedStore {
    private const val FILE = "followed"
    private const val KEY = "paths"

    /** No more than this many: a longer list is not a list anyone follows. */
    const val MAX = 500

    fun load(context: Context): List<String> = try {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split('\n')?.filter { it.startsWith("laws/") }?.distinct()?.take(MAX) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun save(context: Context, paths: List<String>) {
        try {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, paths.take(MAX).joinToString("\n")).apply()
        } catch (_: Exception) {
            // Only a list on this phone: the app works the same without it
        }
    }

    /** [paths] with [path] added on top, or taken away. */
    fun toggled(paths: List<String>, path: String, follow: Boolean): List<String> =
        if (follow) (listOf(path) + (paths - path)).take(MAX) else paths - path
}
