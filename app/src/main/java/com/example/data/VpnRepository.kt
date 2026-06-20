package com.example.data

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class VpnRepository(private val vpnDao: VpnDao) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    // --- Configurations ---
    val allConfigurations: Flow<List<VpnConfiguration>> = vpnDao.getAllConfigurations()

    fun getConfigurationsBySubscription(subId: Long): Flow<List<VpnConfiguration>> =
        vpnDao.getConfigurationsBySubscription(subId)

    suspend fun getConfigurationById(id: Long): VpnConfiguration? =
        vpnDao.getConfigurationById(id)

    suspend fun insertConfiguration(config: VpnConfiguration): Long =
        vpnDao.insertConfiguration(config)

    suspend fun insertConfigurations(configs: List<VpnConfiguration>) =
        vpnDao.insertConfigurations(configs)

    suspend fun updateConfiguration(config: VpnConfiguration) =
        vpnDao.updateConfiguration(config)

    suspend fun deleteConfiguration(config: VpnConfiguration) =
        vpnDao.deleteConfiguration(config)

    suspend fun deleteConfigurations(ids: List<Long>) =
        vpnDao.deleteConfigurations(ids)

    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean) =
        vpnDao.updateFavoriteStatus(id, isFavorite)

    suspend fun updatePingResult(id: Long, ping: Int) =
        vpnDao.updatePingResult(id, ping)

    suspend fun updateLastConnected(id: Long, timestamp: Long) =
        vpnDao.updateLastConnected(id, timestamp)


    // --- Subscriptions ---
    val allSubscriptions: Flow<List<Subscription>> = vpnDao.getAllSubscriptions()

    suspend fun getSubscriptionById(id: Long): Subscription? =
        vpnDao.getSubscriptionById(id)

    suspend fun insertSubscription(subscription: Subscription): Long =
        vpnDao.insertSubscription(subscription)

    suspend fun updateSubscription(subscription: Subscription) =
        vpnDao.updateSubscription(subscription)

    suspend fun deleteSubscription(subscription: Subscription) {
        vpnDao.deleteConfigurationsBySubscription(subscription.id)
        vpnDao.deleteSubscription(subscription)
    }


    // --- Connection Logs ---
    val allConnectionLogs: Flow<List<ConnectionLog>> = vpnDao.getAllConnectionLogsFlow()
    val totalUploadBytes: Flow<Long?> = vpnDao.getTotalUploadBytesFlow()
    val totalDownloadBytes: Flow<Long?> = vpnDao.getTotalDownloadBytesFlow()

    suspend fun insertConnectionLog(log: ConnectionLog) =
        vpnDao.insertConnectionLog(log)

    suspend fun getStatsSince(sinceTime: Long): Pair<Long, Long> {
        val up = vpnDao.getUploadBytesSince(sinceTime) ?: 0L
        val down = vpnDao.getDownloadBytesSince(sinceTime) ?: 0L
        return Pair(up, down)
    }


    // --- Sync / Update Subscription ---
    suspend fun updateSubscriptionConfigs(subscriptionId: Long): Result<Int> = withContext(Dispatchers.IO) {
        val subscription = vpnDao.getSubscriptionById(subscriptionId)
            ?: return@withContext Result.failure(Exception("Subscription not found"))

        try {
            // Check if it's a simulated / test subscription
            val rawContent = if (subscription.url.startsWith("mock://") || subscription.url.startsWith("https://sleepyng.mock")) {
                getMockSubscriptionContent(subscription.name)
            } else {
                val request = Request.Builder()
                    .url(subscription.url)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw Exception("HTTP Error: ${response.code}")
                    response.body?.string() ?: ""
                }
            }

            if (rawContent.isEmpty()) {
                return@withContext Result.failure(Exception("Subscription content is empty"))
            }

            val parsedConfigs = VpnConfigParser.parseSubscriptionContent(rawContent)
                .map { it.copy(sourceSubscriptionId = subscriptionId) }

            if (parsedConfigs.isNotEmpty()) {
                // Delete existing configs for this subscription
                vpnDao.deleteConfigurationsBySubscription(subscriptionId)
                // Insert new configs
                vpnDao.insertConfigurations(parsedConfigs)
                // Update subscription timestamp
                vpnDao.updateSubscription(subscription.copy(lastUpdated = System.currentTimeMillis()))
                Result.success(parsedConfigs.size)
            } else {
                Result.failure(Exception("No valid configurations found in subscription content"))
            }
        } catch (e: Exception) {
            Log.e("VpnRepository", "Failed to update subscription", e)
            Result.failure(e)
        }
    }

    private fun getMockSubscriptionContent(name: String): String {
        // Base64-encoded configurations: VLESS, VMESS, Trojan, Shadowsocks, SOCKS, HTTP Proxy
        val configs = listOf(
            "vmess://eyJhZGQiOiI3Ny44OC44OC44OCIsImFpZCI6IjAiLCJob3N0IjoiIiwiaWQiOiJhMmNjNGU5Ni0xYjZkLTRmYjktODc3ZS03YzA3NmM3NWNhMWIiLCJuZXQiOiJ3cyIsInBhdGgiOiIvIiwicG9ydCI6NDQzLCJwcyI6IuKYoSBVU0EtTmV3WW9yay1WTUVTUyIsInNjeSI6ImF1dG8iLCJzbmkiOiIiLCJ0bHMiOiJ0bHMiLCJ2IjoiMiJ9",
            "vless://93fb82fe-33ca-4a0b-80a9-efcc203e878e@198.51.100.55:443?security=tls&type=ws&path=%2Fvless&sni=us.sleepyng.com#🇺🇸 USA-Seattle-VLESS",
            "vless://cbe76985-70ad-44b4-8260-fc4d29cae60f@210.140.10.22:443?security=tls&type=tcp&sni=jp.sleepyng.com#🇯🇵 Tokyo-Premium-VLESS",
            "trojan://sleepyngSecurePass@45.32.44.89:443?security=tls&sni=sg.sleepyng.com#🇸🇬 Singapore-Trojan",
            "ss://YWVzLTI1Ni1nY206c3VwZXJzZWNyZXRwYXNz@142.250.72.14:8388#🇨🇦 Canada-Montreal-Shadowsocks",
            "socks://proxyUser:proxyPass123@103.22.200.15:1080#🇭🇰 HongKong-Fast-SOCKS",
            "vless://8e9cabe8-ec06-4447-b8db-4e9dfc01bc81@185.190.140.2:443?security=tls&type=grpc&path=news&sni=de.sleepyng.com#🇩🇪 Germany-Premium-VLESS",
            "vmess://eyJhZGQiOiI4My4yMjAuOTkuMTEiLCJhaWQiOiIwIiwiaG9zdCI6IiIsImlkIjoiZmYzYTZkOGUtOTBmMS00MDVhLThkNDEtZGIyMmU5OGZhNzU0IiwibmV0IjoidGNwIiwicGF0aCI6IiIsInBvcnQiOjgwLCJwcyI6IuKYoSBGcmFuY2UtUGFyaXMtVk1FU1MiLCJzY3kiOiJhdXRvIiwic25pIjoiIiwidGxzIjoibm9uZSIsInYiOiIyIn0=",
            "trojan://sleepyPassWood@89.207.132.4:443?security=tls&sni=uk.sleepyng.com#🇬🇧 UnitedKingdom-London-Trojan"
        )
        val combined = configs.joinToString("\n")
        return Base64.encodeToString(combined.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
    }
}
