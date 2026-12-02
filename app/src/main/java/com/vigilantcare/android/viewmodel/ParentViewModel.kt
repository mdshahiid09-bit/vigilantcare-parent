package com.vigilantcare.android.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.*
import com.vigilantcare.android.model.*
import com.vigilantcare.android.util.CryptoHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ParentViewModel(application: Application) : AndroidViewModel(application) {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseDatabase.getInstance().reference

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _maintenanceState = MutableStateFlow(MaintenanceState())
    val maintenanceState: StateFlow<MaintenanceState> = _maintenanceState.asStateFlow()

    private val _children = MutableStateFlow<List<ChildDeviceModel>>(emptyList())
    val children: StateFlow<List<ChildDeviceModel>> = _children.asStateFlow()

    private val _selectedChildId = MutableStateFlow<String?>(null)
    val selectedChildId: StateFlow<String?> = _selectedChildId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBinding = MutableStateFlow(false)
    val isBinding: StateFlow<Boolean> = _isBinding.asStateFlow()

    private var childrenListener: ValueEventListener? = null
    private var attachedParentUid: String? = null

    init {
        observeMaintenanceMode()
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            _currentUser.value = user
            if (user != null) {
                attachChildrenListener(user.uid)
            } else {
                detachChildrenListener()
                _children.value = emptyList()
                _selectedChildId.value = null
            }
        }
        auth.currentUser?.let { attachChildrenListener(it.uid) }
    }

    private fun observeMaintenanceMode() {
        db.child("app_config").child("maintenance").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val enabled = snapshot.child("enabled").getValue(Boolean::class.java) ?: false
                val title = snapshot.child("title").getValue(String::class.java) ?: "System Maintenance"
                val message = snapshot.child("message").getValue(String::class.java)
                    ?: "Vigilant Care is currently undergoing maintenance by Admin. Please wait."
                _maintenanceState.value = MaintenanceState(enabled, title, message)
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun detachChildrenListener() {
        val uid = attachedParentUid
        val listener = childrenListener
        if (uid != null && listener != null) {
            db.child("parents").child(uid).child("children").removeEventListener(listener)
        }
        attachedParentUid = null
        childrenListener = null
    }

    private fun attachChildrenListener(parentUid: String) {
        if (attachedParentUid == parentUid && childrenListener != null) return
        detachChildrenListener()
        attachedParentUid = parentUid

        val ref = db.child("parents").child(parentUid).child("children")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<ChildDeviceModel>()
                for (childSnap in snapshot.children) {
                    val deviceId = childSnap.key ?: continue
                    val appsList = mutableListOf<ChildAppItem>()
                    for (appSnap in childSnap.child("installedApps").children) {
                        val pkg = appSnap.child("packageName").getValue(String::class.java) ?: continue
                        val name = appSnap.child("appName").getValue(String::class.java) ?: pkg
                        val blocked = appSnap.child("blocked").getValue(Boolean::class.java) ?: false
                        val limit = appSnap.child("dailyLimitMinutes").getValue(Int::class.java) ?: 0
                        val used = appSnap.child("usedTodayMinutes").getValue(Int::class.java) ?: 0
                        appsList.add(
                            ChildAppItem(
                                key = appSnap.key ?: pkg.replace(".", "_"),
                                packageName = pkg,
                                appName = name,
                                blocked = blocked,
                                dailyLimitMinutes = limit,
                                usedTodayMinutes = used
                            )
                        )
                    }

                    val logsList = mutableListOf<ActivityLogItem>()
                    for (logSnap in childSnap.child("activityLogs").children) {
                        val ts = logSnap.child("timestamp").getValue(Long::class.java) ?: 0L
                        val title = logSnap.child("title").getValue(String::class.java) ?: "Activity"
                        val detail = logSnap.child("detail").getValue(String::class.java) ?: ""
                        logsList.add(ActivityLogItem(logSnap.key ?: "", ts, title, detail))
                    }

                    val cmdSnap = childSnap.child("commands")
                    val commands = ChildCommandState(
                        lockScreen = cmdSnap.child("lockScreen").getValue(Boolean::class.java) ?: false,
                        kioskFreeze = cmdSnap.child("kioskFreeze").getValue(Boolean::class.java) ?: false,
                        kioskMessage = cmdSnap.child("kioskMessage").getValue(String::class.java)
                            ?: "Device is locked by your Parent. Complete your tasks to unlock.",
                        playSiren = cmdSnap.child("playSiren").getValue(Boolean::class.java) ?: false,
                        wifiDisabled = cmdSnap.child("wifiDisabled").getValue(Boolean::class.java) ?: false,
                        mobileDataDisabled = cmdSnap.child("mobileDataDisabled").getValue(Boolean::class.java) ?: false,
                        mediaMuted = cmdSnap.child("mediaMuted").getValue(Boolean::class.java) ?: false,
                        studyDndEnabled = cmdSnap.child("studyDndEnabled").getValue(Boolean::class.java) ?: false,
                        brightnessLevel = cmdSnap.child("brightnessLevel").getValue(Int::class.java) ?: 128,
                        flashlightMode = cmdSnap.child("flashlightMode").getValue(String::class.java) ?: "OFF",
                        privateDnsBlocked = cmdSnap.child("privateDnsBlocked").getValue(Boolean::class.java) ?: false,
                        notificationMirrorEnabled = cmdSnap.child("notificationMirrorEnabled").getValue(Boolean::class.java) ?: false,
                        antiTamperEnabled = cmdSnap.child("antiTamperEnabled").getValue(Boolean::class.java) ?: true,
                        airplaneAntiTamperEnabled = cmdSnap.child("airplaneAntiTamperEnabled").getValue(Boolean::class.java) ?: false,
                        lastPopupAck = cmdSnap.child("lastPopupAck").getValue(String::class.java) ?: "",
                        lastExecutedAck = cmdSnap.child("lastExecutedAck").getValue(String::class.java) ?: ""
                    )

                    val schSnap = childSnap.child("schedule")
                    val schedule = ChildScheduleState(
                        enabled = schSnap.child("enabled").getValue(Boolean::class.java) ?: false,
                        startHour = schSnap.child("startHour").getValue(Int::class.java) ?: 22,
                        startMinute = schSnap.child("startMinute").getValue(Int::class.java) ?: 0,
                        endHour = schSnap.child("endHour").getValue(Int::class.java) ?: 7,
                        endMinute = schSnap.child("endMinute").getValue(Int::class.java) ?: 0
                    )

                    val geoSnap = childSnap.child("geofence")
                    val geofence = GeofenceConfig(
                        enabled = geoSnap.child("enabled").getValue(Boolean::class.java) ?: false,
                        zoneName = geoSnap.child("zoneName").getValue(String::class.java) ?: "Home / School Safe Zone",
                        latitude = geoSnap.child("latitude").getValue(Double::class.java) ?: 0.0,
                        longitude = geoSnap.child("longitude").getValue(Double::class.java) ?: 0.0,
                        radiusMeters = geoSnap.child("radiusMeters").getValue(Double::class.java) ?: 500.0
                    )

                    list.add(
                        ChildDeviceModel(
                            deviceId = deviceId,
                            childName = childSnap.child("childName").getValue(String::class.java) ?: "Child Device",
                            childEmail = childSnap.child("childEmail").getValue(String::class.java) ?: "",
                            deviceModel = childSnap.child("deviceModel").getValue(String::class.java) ?: "Android Device",
                            online = childSnap.child("online").getValue(Boolean::class.java) ?: false,
                            lastSeen = childSnap.child("lastSeen").getValue(Long::class.java) ?: 0L,
                            batteryLevel = childSnap.child("batteryLevel").getValue(Int::class.java) ?: 0,
                            isCharging = childSnap.child("isCharging").getValue(Boolean::class.java) ?: false,
                            shizukuActive = childSnap.child("shizukuActive").getValue(Boolean::class.java) ?: false,
                            adminActive = childSnap.child("adminActive").getValue(Boolean::class.java) ?: false,
                            currentApp = childSnap.child("currentApp").getValue(String::class.java) ?: "",
                            currentAppLabel = childSnap.child("currentAppLabel").getValue(String::class.java) ?: "Idle",
                            latitude = childSnap.child("latitude").getValue(Double::class.java) ?: 0.0,
                            longitude = childSnap.child("longitude").getValue(Double::class.java) ?: 0.0,
                            locationAddress = childSnap.child("locationAddress").getValue(String::class.java) ?: "Waiting for GPS...",
                            locationUpdatedAt = childSnap.child("locationUpdatedAt").getValue(Long::class.java) ?: 0L,
                            lastSnapshotBase64 = childSnap.child("lastSnapshotBase64").getValue(String::class.java) ?: "",
                            lastSnapshotAt = childSnap.child("lastSnapshotAt").getValue(Long::class.java) ?: 0L,
                            commands = commands,
                            schedule = schedule,
                            geofence = geofence,
                            apps = appsList.sortedByDescending { it.usedTodayMinutes },
                            logs = logsList.sortedByDescending { it.timestamp }
                        )
                    )
                }
                _children.value = list
                if (_selectedChildId.value == null || list.none { it.deviceId == _selectedChildId.value }) {
                    _selectedChildId.value = list.firstOrNull()?.deviceId
                }
            }

            override fun onCancelled(error: DatabaseError) {
                _statusBanner.value = "Sync error: ${error.message}"
            }
        }
        childrenListener = listener
        ref.addValueEventListener(listener)
    }

    fun selectChild(deviceId: String) {
        _selectedChildId.value = deviceId
    }

    fun bindChildByCodeOrQr(rawInput: String, onSuccess: () -> Unit = {}) {
        val parent = auth.currentUser ?: return
        val code = CryptoHelper.extractRawPairingCode(rawInput)
        if (code.length != 8) {
            _statusBanner.value = "Enter a valid 8-digit code or scan Child QR."
            return
        }

        _isBinding.value = true
        db.child("child_pairing_codes").child(code).get()
            .addOnSuccessListener { snap ->
                if (!snap.exists()) {
                    _isBinding.value = false
                    _statusBanner.value = "Code '$code' not found. Open SafeOrbit on Child phone first."
                    return@addOnSuccessListener
                }
                val deviceId = snap.child("deviceId").getValue(String::class.java) ?: ""
                val childName = snap.child("childName").getValue(String::class.java) ?: "Child"
                val childEmail = snap.child("childEmail").getValue(String::class.java) ?: ""
                val deviceModel = snap.child("deviceModel").getValue(String::class.java) ?: "Android Device"

                if (deviceId.isEmpty()) {
                    _isBinding.value = false
                    _statusBanner.value = "Invalid pairing record."
                    return@addOnSuccessListener
                }

                db.child("child_devices").child(deviceId).updateChildren(
                    mapOf(
                        "boundParentUid" to parent.uid,
                        "boundParentEmail" to (parent.email ?: "Parent"),
                        "boundAt" to ServerValue.TIMESTAMP
                    )
                )

                db.child("parents").child(parent.uid).child("children").child(deviceId).updateChildren(
                    mapOf(
                        "deviceId" to deviceId,
                        "childName" to childName,
                        "childEmail" to childEmail,
                        "deviceModel" to deviceModel,
                        "online" to true,
                        "pairedAt" to ServerValue.TIMESTAMP
                    )
                ).addOnSuccessListener {
                    _isBinding.value = false
                    _selectedChildId.value = deviceId
                    _statusBanner.value = "Connected to $childName ($deviceModel)!"
                    onSuccess()
                }.addOnFailureListener { e ->
                    _isBinding.value = false
                    _statusBanner.value = "Binding failed: ${e.localizedMessage}"
                }
            }
            .addOnFailureListener { e ->
                _isBinding.value = false
                _statusBanner.value = "Lookup error: ${e.localizedMessage}"
            }
    }

    fun sendCommand(deviceId: String, key: String, value: Any, feedback: String) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("commands").child(key).setValue(value)
            .addOnSuccessListener {
                _statusBanner.value = feedback
            }
    }

    fun sendCommandBatch(deviceId: String, updates: Map<String, Any>, feedback: String) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("commands").updateChildren(updates)
            .addOnSuccessListener {
                _statusBanner.value = feedback
            }
    }

    fun clearScreenSnapshot(deviceId: String) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .updateChildren(
                mapOf(
                    "lastSnapshotBase64" to "",
                    "lastSnapshotAt" to 0L
                )
            ).addOnSuccessListener {
                _statusBanner.value = "Screen snapshot cleared."
            }
    }

    fun setAppBlocked(deviceId: String, appKey: String, blocked: Boolean) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("installedApps").child(appKey).child("blocked").setValue(blocked)
            .addOnSuccessListener {
                _statusBanner.value = if (blocked) "App Blocked on Child Device" else "App Unblocked"
            }
    }

    fun setAppDailyLimit(deviceId: String, appKey: String, minutes: Int) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("installedApps").child(appKey).child("dailyLimitMinutes").setValue(minutes)
            .addOnSuccessListener {
                _statusBanner.value = if (minutes > 0) "Daily limit set to ${minutes}m" else "Daily limit removed"
            }
    }

    fun updateSchedule(deviceId: String, schedule: ChildScheduleState) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("schedule").setValue(
                mapOf(
                    "enabled" to schedule.enabled,
                    "startHour" to schedule.startHour,
                    "startMinute" to schedule.startMinute,
                    "endHour" to schedule.endHour,
                    "endMinute" to schedule.endMinute
                )
            ).addOnSuccessListener {
                _statusBanner.value = if (schedule.enabled) "Study / Bedtime Schedule Enabled" else "Schedule Disabled"
            }
    }

    fun updateGeofence(deviceId: String, config: GeofenceConfig) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("parents").child(parentUid).child("children").child(deviceId)
            .child("geofence").setValue(
                mapOf(
                    "enabled" to config.enabled,
                    "zoneName" to config.zoneName,
                    "latitude" to config.latitude,
                    "longitude" to config.longitude,
                    "radiusMeters" to config.radiusMeters
                )
            ).addOnSuccessListener {
                _statusBanner.value = if (config.enabled) "Safe Zone Geofence Active (${config.radiusMeters.toInt()}m)" else "Safe Zone Disabled"
            }
    }

    fun removeChildDevice(deviceId: String) {
        val parentUid = auth.currentUser?.uid ?: return
        db.child("child_devices").child(deviceId).removeValue()
        db.child("parents").child(parentUid).child("children").child(deviceId).removeValue()
            .addOnSuccessListener {
                _statusBanner.value = "Child device unlinked."
            }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun signOut() {
        auth.signOut()
    }
}
