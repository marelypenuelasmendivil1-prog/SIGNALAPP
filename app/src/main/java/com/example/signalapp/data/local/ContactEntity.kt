
package com.example.signalapp.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey
    val contactId: String,
    val name: String,
    val createdAt: Long
)
