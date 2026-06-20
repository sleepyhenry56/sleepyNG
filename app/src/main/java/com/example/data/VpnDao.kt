package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VpnDao {

    // --- Configurations ---
    @Query("SELECT * FROM vpn_configurations ORDER BY isFavorite DESC, name ASC")
    fun getAllConfigurations(): Flow<List<VpnConfiguration>>

    @Query("SELECT * FROM vpn_configurations WHERE sourceSubscriptionId = :subId ORDER BY name ASC")
    fun getConfigurationsBySubscription(subId: Long): Flow<List<VpnConfiguration>>

    @Query("SELECT * FROM vpn_configurations WHERE id = :id LIMIT 1")
    suspend fun getConfigurationById(id: Long): VpnConfiguration?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConfiguration(config: VpnConfiguration): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConfigurations(configs: List<VpnConfiguration>)

    @Update
    suspend fun updateConfiguration(config: VpnConfiguration)

    @Delete
    suspend fun deleteConfiguration(config: VpnConfiguration)

    @Query("DELETE FROM vpn_configurations WHERE sourceSubscriptionId = :subId")
    suspend fun deleteConfigurationsBySubscription(subId: Long)

    @Query("DELETE FROM vpn_configurations WHERE id IN (:ids)")
    suspend fun deleteConfigurations(ids: List<Long>)

    @Query("UPDATE vpn_configurations SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean)

    @Query("UPDATE vpn_configurations SET pingResult = :ping WHERE id = :id")
    suspend fun updatePingResult(id: Long, ping: Int)

    @Query("UPDATE vpn_configurations SET lastConnected = :timestamp WHERE id = :id")
    suspend fun updateLastConnected(id: Long, timestamp: Long)


    // --- Subscriptions ---
    @Query("SELECT * FROM subscriptions ORDER BY name ASC")
    fun getAllSubscriptions(): Flow<List<Subscription>>

    @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
    suspend fun getSubscriptionById(id: Long): Subscription?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(subscription: Subscription): Long

    @Update
    suspend fun updateSubscription(subscription: Subscription)

    @Delete
    suspend fun deleteSubscription(subscription: Subscription)


    // --- Connection Logs ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConnectionLog(log: ConnectionLog)

    @Query("SELECT * FROM connection_logs ORDER BY startTime DESC")
    fun getAllConnectionLogsFlow(): Flow<List<ConnectionLog>>

    @Query("SELECT * FROM connection_logs ORDER BY startTime DESC")
    suspend fun getAllConnectionLogs(): List<ConnectionLog>

    @Query("SELECT SUM(uploadBytes) FROM connection_logs")
    fun getTotalUploadBytesFlow(): Flow<Long?>

    @Query("SELECT SUM(downloadBytes) FROM connection_logs")
    fun getTotalDownloadBytesFlow(): Flow<Long?>

    @Query("SELECT SUM(uploadBytes) FROM connection_logs WHERE startTime >= :sinceTime")
    suspend fun getUploadBytesSince(sinceTime: Long): Long?

    @Query("SELECT SUM(downloadBytes) FROM connection_logs WHERE startTime >= :sinceTime")
    suspend fun getDownloadBytesSince(sinceTime: Long): Long?
}
