package com.example.signalapp.data

import com.example.signalapp.core.DeviceIdentity
import kotlinx.coroutines.flow.Flow

class IdentityRepository(
    private val identityDataStore: IdentityDataStore
) {

    val identity: Flow<DeviceIdentity?> =
        identityDataStore.identityFlow

    suspend fun saveUsername(username: String): DeviceIdentity {
        return identityDataStore.saveIdentity(username)
    }

    suspend fun getIdentity(): DeviceIdentity? {
        return identityDataStore.getIdentity()
    }
}
