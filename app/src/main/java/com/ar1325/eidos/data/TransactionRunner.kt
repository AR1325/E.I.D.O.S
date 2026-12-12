package com.ar1325.eidos.data

import androidx.room.RoomDatabase
import androidx.room.withTransaction

interface TransactionRunner {
    suspend fun <T> withTransaction(block: suspend () -> T): T
}

class RoomTransactionRunner(
    private val database: RoomDatabase
) : TransactionRunner {
    override suspend fun <T> withTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }
}
