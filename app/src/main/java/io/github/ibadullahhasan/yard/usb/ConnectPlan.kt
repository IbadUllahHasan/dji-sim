package io.github.ibadullahhasan.yard.usb

/** Which plugged-in device to open, before Android permission dialogs. */
object ConnectPlan {
    const val PREFERRED_VENDOR = 0x2CA3

    data class Device(val vendorId: Int, val productId: Int, val key: String)

    sealed interface Choice {
        data object None : Choice
        data class Ask(val device: Device) : Choice
        data class Ready(val device: Device) : Choice
    }

    fun decide(devices: List<Device>, permitted: Set<String>): Choice {
        if (devices.isEmpty()) return Choice.None
        val device = devices.firstOrNull { it.vendorId == PREFERRED_VENDOR } ?: devices.first()
        return if (device.key in permitted) Choice.Ready(device) else Choice.Ask(device)
    }

    /** Android 12 and later require a mutable pending intent for USB permission. */
    fun mutablePermission(sdkInt: Int): Boolean = sdkInt >= 31
}
