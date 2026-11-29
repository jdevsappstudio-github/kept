package com.jdevsappstudio.kept.data.ai

import android.content.Context

/** Debug builds only: switches for driving paths this test phone can't reach. */
class DebugReadingFlags(context: Context) {
    private val prefs = context.getSharedPreferences("debug_reading", Context.MODE_PRIVATE)

    var pretendOnDeviceReady: Boolean
        get() = prefs.getBoolean(PRETEND, false)
        set(value) = prefs.edit().putBoolean(PRETEND, value).apply()

    private companion object {
        const val PRETEND = "pretend_on_device_ready"
    }
}

/**
 * Debug builds only: says Nano is ready on a phone without it. Reads stay real, so the on-device call fails and the
 * H79 popup and the 'cloud or by hand on a Nano phone' paths can be driven.
 */
class PretendReadyReader(private val real: CardReader, private val flags: DebugReadingFlags) : CardReader by real {
    override suspend fun deviceModelState(): DeviceModelState =
        if (flags.pretendOnDeviceReady) DeviceModelState.AVAILABLE else real.deviceModelState()
}
