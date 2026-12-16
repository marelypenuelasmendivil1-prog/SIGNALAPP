
package com.example.signalapp.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SignalDatabaseTest {

    @Test
    fun saveAndReadMessage() = runBlocking {

        val context =
            InstrumentationRegistry.getInstrumentation().targetContext

        val database = Room.inMemoryDatabaseBuilder(
            context,
            SignalDatabase::class.java
        ).build()

        try {
            val message = MessageEntity(
                messageId = "test-001",
                conversationId = "contact_device-002",
                senderId = "device-001",
                senderName = "Marely",
                receiverId = "device-002",
                content = "Hola desde SIGNAL",
                timestamp = System.currentTimeMillis(),
                status = "PENDING",
                isOutgoing = true
            )

            database.messageDao().insertMessage(message)

            val savedMessage =
                database.messageDao().getMessageById("test-001")

            assertEquals(message, savedMessage)

        } finally {
            database.close()
        }
    }
}
