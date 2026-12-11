package com.armsx2.ui.saves

import com.armsx2.runtime.MainActivityRuntime
import java.io.File

/**
 * Which memory card a save state was "put on" (owner's choice, 11/12: saving a state asks which card).
 *
 * A save state is a snapshot of the whole console kept in the save-state folder, not a save on a
 * card, so nothing moves: this is a label, kept in the app's preferences by the state file's path,
 * so the Memory Card screen can show a card's states next to its saves. A label whose file is gone
 * is ignored (and dropped on the next write).
 */
object SaveStateCards {
    private const val PREFIX = "sscard:"

    fun tag(statePath: String, cardName: String) {
        val prefs = MainActivityRuntime.prefs
        val edit = prefs.edit().putString(PREFIX + statePath, cardName)
        // Forget labels of files that no longer exist, so the list never grows without end.
        prefs.all.keys.filter { it.startsWith(PREFIX) && !File(it.removePrefix(PREFIX)).isFile && it != PREFIX + statePath }
            .forEach { edit.remove(it) }
        edit.apply()
    }

    fun cardOf(statePath: String): String? = MainActivityRuntime.prefs.getString(PREFIX + statePath, null)

    /** The state files labelled with [cardName] that still exist, newest first. */
    fun forCard(cardName: String): List<File> =
        MainActivityRuntime.prefs.all.entries
            .filter { (k, v) -> k.startsWith(PREFIX) && (v as? String).equals(cardName, ignoreCase = true) }
            .map { File(it.key.removePrefix(PREFIX)) }
            .filter { it.isFile }
            .sortedByDescending { it.lastModified() }
}
