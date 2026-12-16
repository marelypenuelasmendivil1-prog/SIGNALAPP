
package com.example.signalapp

import android.app.Application
import com.example.signalapp.data.ContactRepository
import com.example.signalapp.data.IdentityDataStore
import com.example.signalapp.data.IdentityRepository
import com.example.signalapp.data.MessageRepository
import com.example.signalapp.data.local.DatabaseProvider
import com.example.signalapp.network.SignalBleManager

class SignalApplication : Application() {

    val database by lazy {
        DatabaseProvider.getDatabase(this)
    }

    val messageRepository by lazy {
        MessageRepository(database.messageDao())
    }

    val contactRepository by lazy {
        ContactRepository(database.contactDao())
    }

    val identityDataStore by lazy {
        IdentityDataStore(this)
    }

    val identityRepository by lazy {
        IdentityRepository(identityDataStore)
    }

    val bleManager by lazy {
        SignalBleManager(
            context = this,
            messageRepository = messageRepository,
            contactRepository = contactRepository,
            identityRepository = identityRepository
        )
    }
}
