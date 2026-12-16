
package com.example.signalapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.signalapp.data.ContactRepository
import com.example.signalapp.data.local.ContactEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ContactViewModel(
    private val repository: ContactRepository
) : ViewModel() {

    val contacts = repository.contacts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun saveContact(name: String) {
        val cleanName = name.trim()

        if (cleanName.isNotEmpty()) {
            viewModelScope.launch {
                val normalizedName = cleanName
                    .lowercase()
                    .replace(Regex("\\s+"), "_")

                val contact = ContactEntity(
                    contactId = "contact_$normalizedName",
                    name = cleanName,
                    createdAt = System.currentTimeMillis()
                )

                repository.saveContact(contact)
            }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
        }
    }
}
