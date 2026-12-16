
package com.example.signalapp.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MessageEntity::class,
        ContactEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SignalDatabase : RoomDatabase() {

    abstract fun messageDao(): MessageDao

    abstract fun contactDao(): ContactDao

    companion object {

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE messages ADD COLUMN conversationId TEXT NOT NULL DEFAULT 'local'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contacts (
                        contactId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        PRIMARY KEY(contactId)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
