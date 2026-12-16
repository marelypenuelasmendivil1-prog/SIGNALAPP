
package com.example.signalapp.data

import com.example.signalapp.data.local.ContactDao
import com.example.signalapp.data.local.ContactEntity
import kotlinx.coroutines.flow.Flow

class ContactRepository(
    private val contactDao: ContactDao
) {

    val contacts: Flow<List<ContactEntity>> =
        contactDao.getAllContacts()

    suspend fun saveContact(contact: ContactEntity) {
        contactDao.insertContact(contact)
    }

    suspend fun getContact(contactId: String): ContactEntity? {
        return contactDao.getContactById(contactId)
    }

    suspend fun deleteContact(contactId: String) {
        contactDao.deleteContact(contactId)
    }
}
