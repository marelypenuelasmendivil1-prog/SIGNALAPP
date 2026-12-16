
package com.example.signalapp.network

import java.util.UUID

object SignalBleProtocol {

    val SERVICE_UUID: UUID =
        UUID.fromString("7b8e2f10-4c21-4a90-9d32-6f12a8c50101")

    val MESSAGE_UUID: UUID =
        UUID.fromString("7b8e2f10-4c21-4a90-9d32-6f12a8c50102")

    val DEVICE_UUID: UUID =
        UUID.fromString("7b8e2f10-4c21-4a90-9d32-6f12a8c50103")

    const val DEVICE_NAME = "SIGNAL"

    const val MAX_MESSAGE_LENGTH = 512
    const val HEADER_SIZE = 4
    const val MAX_FRAGMENTS = 128
    const val DEFAULT_MTU = 23
    const val REQUESTED_MTU = 517
}
