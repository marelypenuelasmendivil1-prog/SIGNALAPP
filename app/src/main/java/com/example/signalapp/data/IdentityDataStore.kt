package com.example.signalapp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.signalapp.core.DeviceIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.identityDataStore by preferencesDataStore(
    name = "signal_identity"
)

class IdentityDataStore(
    private val context: Context
) {

    companion object {
        private val DEVICE_ID = stringPreferencesKey("device_id")
        private val USERNAME = stringPreferencesKey("username")
    }

    val identityFlow: Flow<DeviceIdentity?> =
        context.identityDataStore.data.map { preferences ->

            val deviceId = preferences[DEVICE_ID]
            val username = preferences[USERNAME]

            if (!deviceId.isNullOrBlank() &&
                !username.isNullOrBlank()
            ) {
                DeviceIdentity(
                    deviceId = deviceId,
                    username = username
                )
            } else {
                null
            }
        }

    suspend fun saveIdentity(username: String): DeviceIdentity {

        require(username.isNotBlank()) {
            "El nombre de usuario no puede estar vacío"
        }

        val cleanUsername = username.trim()

        var savedIdentity: DeviceIdentity? = null

        context.identityDataStore.edit { preferences ->

            val existingId = preferences[DEVICE_ID]

            val deviceId = existingId
                ?: UUID.randomUUID().toString()

            preferences[DEVICE_ID] = deviceId
            preferences[USERNAME] = cleanUsername

            savedIdentity = DeviceIdentity(
                deviceId = deviceId,
                username = cleanUsername
            )
        }

        return checkNotNull(savedIdentity)
    }

    suspend fun getIdentity(): DeviceIdentity? {
        return identityFlow.first()
    }
}
