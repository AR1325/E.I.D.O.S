package com.ar1325.eidos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MemoryEntity::class],
    version = 1,
    exportSchema = true
)
abstract class EidosDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
}
