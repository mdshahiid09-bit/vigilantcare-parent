package com.vigilantcare.android.model

data class MaintenanceState(
    val enabled: Boolean = false,
    val title: String = "System Maintenance",
    val message: String = "Vigilant Care is temporarily under maintenance. Please check back shortly."
)

data class ChildCommandState(
    val lockScreen: Boolean = false,
    val kioskFreeze: Boolean = false,
    val kioskMessage: String = "Device is locked by your Parent. Complete your tasks to unlock.",
    val playSiren: Boolean = false,
    val wifiDisabled: Boolean = false,
    val mobileDataDisabled: Boolean = false,
    val mediaMuted: Boolean = false,
    val studyDndEnabled: Boolean = false,
    val brightnessLevel: Int = 128,
    val flashlightMode: String = "OFF",
    val privateDnsBlocked: Boolean = false,
    val notificationMirrorEnabled: Boolean = false,
    val antiTamperEnabled: Boolean = true,
    val airplaneAntiTamperEnabled: Boolean = false,
    val lastPopupAck: String = "",
    val lastExecutedAck: String = ""
)

data class ChildScheduleState(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0
)

data class ChildAppItem(
    val key: String = "",
    val packageName: String = "",
    val appName: String = "",
    val blocked: Boolean = false,
    val dailyLimitMinutes: Int = 0,
    val usedTodayMinutes: Int = 0
)

data class ActivityLogItem(
    val id: String = "",
    val timestamp: Long = 0L,
    val title: String = "",
    val detail: String = ""
)

data class GeofenceConfig(
    val enabled: Boolean = false,
    val zoneName: String = "Home / School Safe Zone",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Double = 500.0
)

data class ChildDeviceModel(
    val deviceId: String = "",
    val childName: String = "Child Device",
    val childEmail: String = "",
    val deviceModel: String = "Android Device",
    val online: Boolean = false,
    val lastSeen: Long = 0L,
    val batteryLevel: Int = 0,
    val isCharging: Boolean = false,
    val shizukuActive: Boolean = false,
    val adminActive: Boolean = false,
    val currentApp: String = "",
    val currentAppLabel: String = "Unknown",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAddress: String = "Waiting for GPS...",
    val locationUpdatedAt: Long = 0L,
    val lastSnapshotBase64: String = "",
    val lastSnapshotAt: Long = 0L,
    val lastAudioBase64: String = "",
    val lastAudioAt: Long = 0L,
    val lastAudioDurationSec: Int = 15,
    val recordingInProgress: Boolean = false,
    val commands: ChildCommandState = ChildCommandState(),
    val schedule: ChildScheduleState = ChildScheduleState(),
    val geofence: GeofenceConfig = GeofenceConfig(),
    val apps: List<ChildAppItem> = emptyList(),
    val logs: List<ActivityLogItem> = emptyList()
) {
    val isActuallyOnline: Boolean
        get() = online && (lastSeen == 0L || (System.currentTimeMillis() - lastSeen) < 60_000L)
}
