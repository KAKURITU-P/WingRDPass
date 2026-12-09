package com.kakuritu.wingrdpass

enum class BridgeMode {
    TcpToRfcomm,
    RfcommToTcp,
    ;

    companion object {
        fun fromStoredName(value: String?): BridgeMode =
            values().firstOrNull { it.name == value } ?: TcpToRfcomm
    }
}

object BridgePreferences {
    const val NAME = "wingrdpass_bridge"
    const val KEY_DEVICE_ADDRESS = "bluetooth_device_address"
    const val KEY_DEVICE_NAME = "bluetooth_device_name"
    const val KEY_MODE = "bridge_mode"
}

object BridgeConfig {
    const val TCP_HOST = "127.0.0.1"
    const val TCP_PORT = 3390
    const val SERVICE_NAME = "WingRDPass"
    val SPP_UUID = java.util.UUID.fromString("6f4f95b4-3d6d-4c1e-9f38-7b0d93d0a501")
}
