package com.example.signalapp.network

data class SignalDevice(
    val id: String,
    val name: String,
    val address: String,
    val signalStrength: Int,
    val connected: Boolean = false
)