package com.ar1325.eidos

import android.app.Application
import androidx.room.Room
import com.ar1325.eidos.data.MemoryRepository
import com.ar1325.eidos.data.local.EidosDatabase

class EidosApplication : Application() {
    lateinit var memoryRepository: MemoryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            applicationContext,
            EidosDatabase::class.java,
            "eidos-memory.db"
        ).build()
        memoryRepository = MemoryRepository(database.memoryDao())
    }
}
