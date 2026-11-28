package com.rudnam.app.feature.wakeping.data

data class WakePingSettings(
    val enabled: Boolean = false,
    val gmailAddress: String = "",
    val subjectTag: String = DEFAULT_SUBJECT_TAG,
    val windowStartMinutes: Int = DEFAULT_WINDOW_START_MINUTES,
    val windowEndMinutes: Int = DEFAULT_WINDOW_END_MINUTES,
    val lastSentDate: String? = null,
    val lastStatusMessage: String? = null,
    val lastErrorMessage: String? = null
) {
    companion object {
        const val DEFAULT_SUBJECT_TAG = "[WakeUp]"
        const val DEFAULT_WINDOW_START_MINUTES = 5 * 60       // 05:00
        const val DEFAULT_WINDOW_END_MINUTES = 11 * 60 + 30   // 11:30
    }
}
