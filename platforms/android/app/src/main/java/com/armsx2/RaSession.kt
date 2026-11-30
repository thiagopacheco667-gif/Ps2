package com.armsx2

import com.armsx2.runtime.MainActivityRuntime
import java.io.File

/**
 * Nexus2: whether there is a RetroAchievements session, and the last account figures the core
 * reported — readable with no game loaded.
 *
 * The core's achievements JSON can only be read while a game runs (with no VM it crashes the
 * process; see [AchievementsProgress.liveJson]). The login screen used that JSON to learn that a
 * login had worked, so after a successful login with no game running it never found out and showed
 * the form again. The session itself is real and persistent: on success the core writes the
 * username and the server's token to `<DataRoot>/achievements.ini` (native-lib.cpp,
 * loginAchievements). Reading that file is how the app knows, with no VM. The token is only checked
 * for presence — never returned, shown or logged.
 */
object RaSession {
    private const val PREF_SCORE = "nexus.ra.lastScore"
    private const val PREF_SOFT = "nexus.ra.lastSoftScore"
    private const val PREF_AVATAR = "nexus.ra.lastAvatar"
    private const val PREF_STATS_AT = "nexus.ra.lastStatsAt"

    /** Bumped on login, logout and new figures, so screens re-read. */
    val revision = androidx.compose.runtime.mutableIntStateOf(0)

    data class Stats(val score: Long, val softScore: Long, val avatar: String, val at: Long)

    /** The signed-in username, or null when there is no stored session. Blocking file read. */
    fun user(): String? {
        val root = MainActivityRuntime.dataRootOrNull() ?: return null
        val ini = File(root, "achievements.ini")
        if (!ini.isFile) return null
        var section = ""
        var name: String? = null
        var hasToken = false
        runCatching {
            ini.forEachLine { raw ->
                val line = raw.trim()
                when {
                    line.startsWith("[") && line.endsWith("]") -> section = line.substring(1, line.length - 1).trim()
                    section.equals("Achievements", ignoreCase = true) && line.contains('=') -> {
                        val key = line.substringBefore('=').trim()
                        val value = line.substringAfter('=').trim()
                        if (key == "Username" && value.isNotEmpty()) name = value
                        if (key == "Token" && value.isNotEmpty()) hasToken = true
                    }
                }
            }
        }
        return name?.takeIf { hasToken }
    }

    /** The RetroAchievements picture address for [user] — the same one the core builds. */
    fun avatarFor(user: String): String =
        "https://media.retroachievements.org/UserPic/" + java.net.URLEncoder.encode(user, "UTF-8").replace("+", "%20") + ".png"

    /** Last real figures (from the core during a game, or the RA web API), or null if never read. */
    fun stats(): Stats? = runCatching {
        val p = MainActivityRuntime.prefs
        val at = p.getLong(PREF_STATS_AT, 0L)
        val score = p.getLong(PREF_SCORE, -1L)
        if (score < 0) null
        else Stats(score, p.getLong(PREF_SOFT, 0L).coerceAtLeast(0), p.getString(PREF_AVATAR, "").orEmpty(), at)
    }.getOrNull()

    fun saveStats(score: Long, softScore: Long, avatar: String) {
        runCatching {
            MainActivityRuntime.prefs.edit()
                .putLong(PREF_SCORE, score.coerceAtLeast(0))
                .putLong(PREF_SOFT, softScore.coerceAtLeast(0))
                .putString(PREF_AVATAR, avatar)
                .putLong(PREF_STATS_AT, System.currentTimeMillis())
                .apply()
        }
        revision.intValue++
    }

    /** After a logout: forget the figures that belonged to that account. */
    fun clear() {
        runCatching {
            MainActivityRuntime.prefs.edit()
                .remove(PREF_SCORE).remove(PREF_SOFT).remove(PREF_AVATAR).remove(PREF_STATS_AT)
                .apply()
        }
        RaLibrary.clearUser()
        revision.intValue++
    }

    fun changed() { revision.intValue++ }

    /** True when the phone has a working internet connection right now. */
    fun online(context: android.content.Context): Boolean = runCatching {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching false
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(true)
}
