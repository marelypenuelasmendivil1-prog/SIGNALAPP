package com.example.signalapp.network

interface ConnectionTransport {

    val transportName: String

    fun startDiscovery()

    fun stopDiscovery()

    fun connect(deviceId: String)

    fun disconnect()

    fun sendMessage(
        deviceId: String,
        message: String
    )
}
