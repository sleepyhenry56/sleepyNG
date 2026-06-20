package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "connection_logs")
data class ConnectionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val configId: Long,
    val serverName: String,
    val startTime: Long,
    val endTime: Long,
    val uploadBytes: Long,
    val downloadBytes: Long,
    val durationSecs: Long
)
