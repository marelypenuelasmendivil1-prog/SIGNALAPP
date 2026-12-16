
package com.example.signalapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(

    @PrimaryKey
    val messageId: String,

    val conversationId: String,

    val senderId: String,

    val senderName: String,

    val receiverId: String?,

    val content: String,

    val timestamp: Long,

    val status: String,

    val isOutgoing: Boolean
)
