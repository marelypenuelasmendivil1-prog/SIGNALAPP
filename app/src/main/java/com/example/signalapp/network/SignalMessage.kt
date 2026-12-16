package com.example.signalapp.network

data class SignalMessage(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val content: String,
    val timestamp: Long,
    val delivered: Boolean = false,
    val relayed: Boolean = false
)