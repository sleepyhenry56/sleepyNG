package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "vpn_configurations")
data class VpnConfiguration(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // VLESS, VMESS, Trojan, Shadowsocks, SOCKS, HTTP
    val address: String,
    val port: Int,
    val configId: String = "", // UUID or password
    val security: String = "none", // tls or none
    val network: String = "tcp", // tcp, ws, grpc
    val path: String = "",
    val sni: String = "",
    val isFavorite: Boolean = false,
    val pingResult: Int = -1, // latency in ms (-1 means Untested, -2 means Timeout)
    val lastConnected: Long = 0,
    val country: String = "Unknown",
    val sourceSubscriptionId: Long? = null, // null if manual
    val rawConfigUrl: String = ""
) : Serializable
