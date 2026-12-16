
package com.example.signalapp.core

import java.util.UUID

data class DeviceIdentity(
    val deviceId: String,
    val username: String
) {
    companion object {
        fun create(username: String): DeviceIdentity {
            return DeviceIdentity(
                deviceId = UUID.randomUUID().toString(),
                username = username.trim()
            )
        }
    }
}
