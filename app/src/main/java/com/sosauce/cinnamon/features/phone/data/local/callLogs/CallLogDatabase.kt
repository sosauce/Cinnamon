package com.sosauce.cinnamon.features.phone.data.local.callLogs

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [CallLogDetailsEntity::class],
    version = 1
)
abstract class CallLogDatabase : RoomDatabase() {
    abstract val dao: CallLogDetailsDao
}
