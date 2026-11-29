package com.jdevsappstudio.kept.feature.settings

import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.core.model.ThemeMode
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.feature.ask.ReportEmail
import com.jdevsappstudio.kept.feature.readmode.canReadHere
import com.jdevsappstudio.kept.feature.readmode.effectiveReadMode

/** The 'How Kept reads' row on k-privacy; a tap opens the reading choice (H78). */
data class ReadingRowCopy(val title: String, val body: String)

/** Copy for k-settings, k-appearance, k-privacy and About (H68, H69). Pure, so it is JVM-tested. */
object SettingsCopy {
    const val REPO_URL = "https://github.com/jdevsappstudio-github/kept"
    const val PRIVACY_URL = "https://jdevsappstudio.com/kept/privacy-policy.html"
    const val LICENSE_URL = "$REPO_URL/blob/main/LICENSE"

    const val READING_UPDATES_BODY = "Tell me when saves wait to be read"
    const val MODE_HINT = "System follows your phone's dark mode."
    const val NOTIF_BLOCKED_TITLE = "Notifications are off for Kept"
    const val NOTIF_BLOCKED_BODY = "Turn them on in Android's settings to hear when saves wait to be read."
    const val NOTIF_BLOCKED_OPEN = "Open notification settings"

    fun cloudFootnote(readMode: ReadMode?): String =
        (if (readMode == ReadMode.CLOUD) "Off = Ask asks first. Saves are still read in the cloud (How Kept reads)."
        else "Off = Cloud help sends nothing; Ask asks first.") + " Google uses it only to answer, not to improve its products."
    const val PRIVACY_FOOTNOTE =
        "No Kept account, no Kept servers. Saves stay on this phone. Gemini (when used) sees only what is listed here."

    const val DELETE_TITLE = "Delete everything?"
    const val DELETE_DONE = "Everything deleted"

    fun appearanceLine(mode: ThemeMode) = "${mode.label} mode"

    /** Hub subtitle under 'Privacy and AI'. Null device = still checking. */
    fun privacyLine(device: DeviceModelState?, cloudHelp: Boolean, readMode: ReadMode? = null): String {
        val where = if (device == null) "Checking this phone" else when (effectiveReadMode(readMode, device, cloudHelp)) {
            ReadMode.PHONE -> "Reads on this phone"
            ReadMode.CLOUD -> "Reads in the cloud"
            ReadMode.HAND -> "You tag by hand"
            null -> "Reading not chosen"
        }
        return "$where · Cloud help ${if (cloudHelp) "on" else "off"}"
    }

    fun readingRow(device: DeviceModelState?, cloudHelp: Boolean, readMode: ReadMode? = null): ReadingRowCopy {
        if (device == null) return ReadingRowCopy("Checking this phone", "Looking for on-device AI.")
        return when (effectiveReadMode(readMode, device, cloudHelp)) {
            ReadMode.PHONE -> when {
                device == DeviceModelState.AVAILABLE -> ReadingRowCopy("On this phone · ready", "Gemini Nano reads every save here.")
                device.canReadHere -> ReadingRowCopy(
                    "On this phone · getting ready", "Android is downloading the phone's AI. Saves wait in line.",
                )
                else -> ReadingRowCopy("On this phone · not available", "Saves wait until you pick another way.")
            }
            ReadMode.CLOUD -> ReadingRowCopy("In the cloud", "Gemini in the cloud reads your saves, images too.")
            ReadMode.HAND -> ReadingRowCopy("By hand", "No save is sent to be read.")
            null -> ReadingRowCopy("Not chosen yet", "Saves wait until you pick how Kept reads.")
        }
    }

    /** H68: before a saved choice, Cloud help also reads saves on a phone without Nano, images included. */
    fun cloudHelpBody(device: DeviceModelState?, readMode: ReadMode? = null): String =
        if (readMode == null && device == DeviceModelState.UNAVAILABLE) "Reads your saves, images too. Ask, Fill in."
        else "Ask, Fill in. Text and links, never images."

    fun sentLine(count: Int): String = when (count) {
        0 -> "Last 30 days · nothing sent"
        1 -> "Last 30 days · 1 request"
        else -> "Last 30 days · $count requests"
    }

    fun deleteBody(saves: Int): String {
        val what = when (saves) {
            0 -> "Your collections"
            1 -> "Your 1 save and its image, your collections"
            else -> "All $saves saves and their images, your collections"
        }
        return "$what, the Ask chat and the What was sent log go from this phone. Settings stay. This can't be undone."
    }

    fun aboutLine(version: String) = "Privacy policy · Apache-2.0 · v$version"

    /** Send feedback (H68): an email; device facts only, never saves. */
    fun feedbackEmail(version: String, device: String, android: String) = ReportEmail(
        to = ReportEmail.SUPPORT_ADDRESS,
        subject = "Kept feedback",
        body = "\n\n\nKept $version · $device · Android $android",
    )
}
