package com.sosauce.cinnamon.features.phone.data.local.callLogs

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class CallLogDetailsEntity(
    @PrimaryKey
    val callStartMillis: Long,
    val note: String? = null
)
