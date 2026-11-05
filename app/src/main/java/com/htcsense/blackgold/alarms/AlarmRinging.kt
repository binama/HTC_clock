package com.htcsense.blackgold.alarms

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The signal the app is currently answering, as process state.
 *
 * Android will not bring a full-screen activity up over an unlocked screen, so
 * when the app is already in front of the user there is nothing the platform
 * will show for an alarm. The service is in the same process as the activity,
 * so instead of fighting that rule the service publishes what it started
 * ringing here, and [com.htcsense.blackgold.MainActivity] draws the same surface
 * over whatever screen is open. When the app is not in front, nobody is
 * collecting this and the notification is the answer.
 */
object AlarmRinging {

    private val _current = MutableStateFlow<AlarmFirePayload?>(null)
    val current: StateFlow<AlarmFirePayload?> = _current.asStateFlow()

    fun started(payload: AlarmFirePayload) {
        _current.value = payload
    }

    fun ended() {
        _current.value = null
    }
}
