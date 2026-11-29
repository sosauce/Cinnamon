package com.sosauce.cinnamon.features.phone.data.local.callLogs

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface CallLogDetailsDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCallLogDetails(callLogDetailsEntity: CallLogDetailsEntity)

    @Query("UPDATE calllogdetailsentity SET note = :note WHERE callStartMillis = :callStartMillis")
    suspend fun updateNote(callStartMillis: Long, note: String?)

    @Transaction
    suspend fun setNote(callStartMillis: Long, note: String?) {
        insertCallLogDetails(CallLogDetailsEntity(callStartMillis))
        updateNote(callStartMillis, note)
    }

    @Query("SELECT * FROM calllogdetailsentity WHERE callStartMillis BETWEEN :from AND :to")
    suspend fun getCallLogDetailsBetween(from: Long, to: Long): List<CallLogDetailsEntity>
}
