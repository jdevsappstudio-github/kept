package com.jdevsappstudio.kept.data.queue

import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.data.saves.SaveLocalDataSource
import com.jdevsappstudio.kept.data.settings.SettingsStore

/** The one way the reading choice changes (H78): the reading-choice screen and the H79 popup. */
class ReadModeSwitcher(
    private val settings: SettingsStore,
    private val saves: SaveLocalDataSource,
    /** ReadQueue.retry in the app: rows made due after the mode flipped are picked up at once. */
    private val onChanged: () -> Unit = {},
) {

    suspend fun choose(mode: ReadMode) {
        if (settings.readModeNow() == mode) return
        // Picking the cloud covers Ask and Fill in too; any other pick makes them ask again.
        settings.setCloudHelp(mode == ReadMode.CLOUD)
        settings.setCloudOfferDismissed(false)
        settings.setReadMode(mode)
        // Saves that failed or wait for a retry get a fresh try with the new reader.
        if (mode != ReadMode.HAND) saves.requeueUnread()
        onChanged()
    }
}
