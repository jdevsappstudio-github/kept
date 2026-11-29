package com.jdevsappstudio.kept.feature.readmode

import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.data.quota.MeterView

/** True when 'On this phone' can be picked: Nano is ready or Android is still getting it. */
val DeviceModelState?.canReadHere: Boolean get() = this != null && this != DeviceModelState.UNAVAILABLE

/**
 * The reading in force: the saved choice, else what an install from before the choice does (Nano if there is one,
 * the cloud if Cloud help is on, otherwise nothing yet).
 */
fun effectiveReadMode(saved: ReadMode?, device: DeviceModelState?, cloudHelp: Boolean): ReadMode? = saved ?: when {
    device.canReadHere -> ReadMode.PHONE
    cloudHelp -> ReadMode.CLOUD
    else -> null
}

/** Words of the reading-choice screen (H76, H78) and the on-device failure popup (H79), in one swappable place. */
object ReadChoiceCopy {
    const val TITLE = "How should Kept read your saves?"
    const val FOOT = "You can change this in Settings."

    const val PHONE_TITLE = "On this phone"
    const val CLOUD_TITLE = "In the cloud"
    const val HAND_TITLE = "I’ll tag by hand"
    const val HAND_BODY = "No save is sent to be read."

    fun phoneBody(device: DeviceModelState?): String = when (device) {
        null -> "Checking this phone…"
        DeviceModelState.UNAVAILABLE -> "Not available on this phone."
        else -> "Screenshots stay on this phone. Works offline."
    }

    fun phoneStatus(device: DeviceModelState?): String? = when (device) {
        DeviceModelState.AVAILABLE -> "Ready"
        DeviceModelState.DOWNLOADABLE, DeviceModelState.DOWNLOADING -> "Getting ready"
        else -> null
    }

    fun cloudBody(reads: MeterView?, answers: MeterView?): String =
        "Your saves go to Google to be read." +
            if (reads != null && answers != null) " Free: ${reads.limit} saves and ${answers.limit} questions a day." else ""

    const val DETAILS_TITLE = "What’s sent"
    const val DETAILS =
        "Reading in the cloud sends the screenshot images and text of your saves to Google Gemini. Google uses it only " +
            "to answer, not to improve its products.\n\nAsk and Fill in use Gemini too. If you don’t pick the cloud, " +
            "they ask first."

    const val UNAVAILABLE_TITLE = "Not available on this phone"
    const val UNAVAILABLE_BODY =
        "Kept reads on the phone with Google’s Gemini Nano. It isn’t available here, and Kept can’t install it.\n\n" +
            "Read with cloud sends your saves to Google."
    const val UNAVAILABLE_CLOUD = "Read with cloud"
    const val UNAVAILABLE_HAND = "Tag by hand"

    // --- H79

    const val TROUBLE_TITLE = "Can’t read on this phone"
    fun troubleBody(reads: MeterView?): String =
        "On-device reading isn’t working right now. If you switch, your saves, waiting ones too, go to Google to be read." +
            (reads?.let { " Free: ${it.limit} saves a day." } ?: "") + " You can change this in Settings."
    const val TROUBLE_SWITCH = "Switch to cloud"
    const val TROUBLE_RETRY = "Try again"
    const val TROUBLE_LATER = "Not now"
    const val TROUBLE_LINE = "Reading on this phone isn’t working"
}
