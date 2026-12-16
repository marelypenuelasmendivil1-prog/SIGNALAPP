
package com.example.signalapp.data.local

import android.content.Context
import androidx.room.Room

object DatabaseProvider {

    @Volatile
    private var INSTANCE: SignalDatabase? = null

    fun getDatabase(context: Context): SignalDatabase {

        return INSTANCE ?: synchronized(this) {

            val instance = Room.databaseBuilder(
                context.applicationContext,
                SignalDatabase::class.java,
                "signal_database"
            )
                .addMigrations(
                    SignalDatabase.MIGRATION_1_2,
                    SignalDatabase.MIGRATION_2_3
                )
                .build()

            INSTANCE = instance
            instance
        }
    }
}
