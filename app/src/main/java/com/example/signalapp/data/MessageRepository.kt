package com.example.signalapp.data

import com.example.signalapp.data.local.MessageDao
import com.example.signalapp.data.local.MessageEntity
import kotlinx.coroutines.flow.Flow

class MessageRepository(
    private val messageDao: MessageDao
) {

    val allMessages: Flow<List<MessageEntity>> =
        messageDao.getAllMessages()

    suspend fun saveMessage(message: MessageEntity) {
        messageDao.insertMessage(message)
    }

    suspend fun saveMessages(messages: List<MessageEntity>) {
        messageDao.insertMessages(messages)
    }

    suspend fun getMessage(messageId: String): MessageEntity? {
        return messageDao.getMessageById(messageId)
    }

    suspend fun deleteMessage(messageId: String) {
        messageDao.deleteMessage(messageId)
    }

    suspend fun deleteAllMessages() {
        messageDao.deleteAllMessages()
    }
}