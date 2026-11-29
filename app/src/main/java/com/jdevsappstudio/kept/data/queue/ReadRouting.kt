package com.jdevsappstudio.kept.data.queue

import com.jdevsappstudio.kept.core.model.ReadMode
import com.jdevsappstudio.kept.data.ai.CardReader
import com.jdevsappstudio.kept.data.ai.DeviceModelState
import com.jdevsappstudio.kept.data.ai.ReadEngine
import com.jdevsappstudio.kept.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the next read goes (BUILD-SPEC §3). Drives the share sheet line and the home strip, so it must be truthful. */
enum class ReadRoute {
    /** Nano is ready: read on this phone, app in the foreground. */
    DEVICE,
    /** No Nano, cloud help on, online. */
    CLOUD,
    /** No Nano, cloud help on, offline: read when back online. */
    OFFLINE,
    /** No Nano, cloud help off: nothing leaves the phone; the save waits for a yes or tagging by hand. */
    NEEDS_CONSENT,
    /** 'On this phone' was picked and the phone's AI can't read yet: saves wait, nothing goes to the cloud (H78). */
    PHONE_WAIT,
    /** 'I'll tag by hand' was picked: no save is sent to be read. */
    BY_HAND;

    val engine: ReadEngine? get() = when (this) {
        DEVICE -> ReadEngine.DEVICE
        CLOUD -> ReadEngine.CLOUD
        OFFLINE, NEEDS_CONSENT, PHONE_WAIT, BY_HAND -> null
    }
}

class ReadRouting(
    private val reader: CardReader,
    private val settings: SettingsStore,
    private val network: NetworkStatus,
) {
    /** Binder calls (connectivity, AICore status) stay off the main thread. */
    suspend fun current(): ReadRoute = withContext(Dispatchers.Default) {
        val mode = settings.readModeNow()
        route(
            deviceReady = (mode == null || mode == ReadMode.PHONE) &&
                runCatching { reader.deviceModelState() }.getOrNull() == DeviceModelState.AVAILABLE,
            cloudHelp = settings.cloudHelpNow(),
            online = network.isOnline(),
            mode = mode,
        )
    }

    companion object {
        /** The saved choice decides (H78); without one, Nano first and the cloud only after Cloud help. */
        fun route(deviceReady: Boolean, cloudHelp: Boolean, online: Boolean, mode: ReadMode? = null): ReadRoute {
            val cloud = if (online) ReadRoute.CLOUD else ReadRoute.OFFLINE
            return when (mode) {
                ReadMode.PHONE -> if (deviceReady) ReadRoute.DEVICE else ReadRoute.PHONE_WAIT
                ReadMode.CLOUD -> cloud
                ReadMode.HAND -> ReadRoute.BY_HAND
                null -> when {
                    deviceReady -> ReadRoute.DEVICE
                    !cloudHelp -> ReadRoute.NEEDS_CONSENT
                    else -> cloud
                }
            }
        }
    }
}
