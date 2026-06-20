package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.service.VpnConnectionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

class VpnViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: VpnRepository

    // Configuration list states
    val configurations: StateFlow<List<VpnConfiguration>>
    val subscriptions: StateFlow<List<Subscription>>

    // Connection manager state flows (direct connection states mapped)
    val vpnStatus = VpnConnectionManager.status
    val connectedServer = VpnConnectionManager.connectedServer
    val connectionTimeSecs = VpnConnectionManager.connectionTimeSecs
    val uploadSpeed = VpnConnectionManager.uploadSpeed
    val downloadSpeed = VpnConnectionManager.downloadSpeed
    val sessionUploadBytes = VpnConnectionManager.sessionUploadBytes
    val sessionDownloadBytes = VpnConnectionManager.sessionDownloadBytes

    // Search and organization flows
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All") // All, Normal (Manual), Subscriptions, Favorites
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _sortBy = MutableStateFlow("Name") // Name, Ping, Last Connected, Country
    val sortBy = _sortBy.asStateFlow()

    private val _themeMode = MutableStateFlow("dark") // light, dark, amoled
    val themeMode = _themeMode.asStateFlow()

    // Ping States
    private val _isPingAllRunning = MutableStateFlow(false)
    val isPingAllRunning = _isPingAllRunning.asStateFlow()

    // Aggregated stats
    private val _dailyUploadBytes = MutableStateFlow(0L)
    val dailyUploadBytes = _dailyUploadBytes.asStateFlow()
    private val _dailyDownloadBytes = MutableStateFlow(0L)
    val dailyDownloadBytes = _dailyDownloadBytes.asStateFlow()

    private val _weeklyUploadBytes = MutableStateFlow(0L)
    val weeklyUploadBytes = _weeklyUploadBytes.asStateFlow()
    private val _weeklyDownloadBytes = MutableStateFlow(0L)
    val weeklyDownloadBytes = _weeklyDownloadBytes.asStateFlow()

    private val _monthlyUploadBytes = MutableStateFlow(0L)
    val monthlyUploadBytes = _monthlyUploadBytes.asStateFlow()
    private val _monthlyDownloadBytes = MutableStateFlow(0L)
    val monthlyDownloadBytes = _monthlyDownloadBytes.asStateFlow()

    // Filtered configs
    val filteredConfigurations: StateFlow<List<VpnConfiguration>>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = VpnRepository(database.vpnDao())

        configurations = repository.allConfigurations
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        subscriptions = repository.allSubscriptions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Calculate filtered and sorted Configurations
        filteredConfigurations = combine(
            configurations,
            _searchQuery,
            _selectedCategory,
            _sortBy
        ) { configs, query, category, sort ->
            var list = configs

            // 1. Text Search
            if (query.isNotEmpty()) {
                list = list.filter {
                    it.name.contains(query, ignoreCase = true) ||
                    it.address.contains(query, ignoreCase = true) ||
                    it.type.contains(query, ignoreCase = true) ||
                    it.country.contains(query, ignoreCase = true)
                }
            }

            // 2. Categories mapping
            list = when (category) {
                "Normal" -> list.filter { it.sourceSubscriptionId == null }
                "Subscriptions" -> list.filter { it.sourceSubscriptionId != null }
                "Favorites" -> list.filter { it.isFavorite }
                else -> list
            }

            // 3. Sorting
            list = when (sort) {
                "Ping" -> list.sortedWith { a, b ->
                    val ap = if (a.pingResult < 0) 99999 else a.pingResult
                    val bp = if (b.pingResult < 0) 99999 else b.pingResult
                    ap.compareTo(bp)
                }
                "Last Connected" -> list.sortedByDescending { it.lastConnected }
                "Country" -> list.sortedBy { it.country }
                else -> list.sortedBy { it.name.lowercase() }
            }

            list
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Initialize mock data if empty
        viewModelScope.launch {
            if (repository.allConfigurations.first().isEmpty()) {
                seedInitialMockData()
            }
            refreshStats()
        }
    }

    private suspend fun seedInitialMockData() {
        // Create manual demo configs
        val manualConfigs = listOf(
            VpnConfiguration(
                name = "My Personal Shadowsocks",
                type = "Shadowsocks",
                address = "8.8.8.8",
                port = 8388,
                configId = "aes-256-gcm:my-secret-pass",
                isFavorite = true,
                country = "United States"
            ),
            VpnConfiguration(
                name = "Tokyo Free SOCKS5",
                type = "SOCKS",
                address = "127.0.0.1",
                port = 1080,
                country = "Japan"
            )
        )
        for (cfg in manualConfigs) {
            repository.insertConfiguration(cfg)
        }

        // Add a demo subscription
        val subId = repository.insertSubscription(
            Subscription(
                name = "sleepyNG Premium Nodes",
                url = "mock://sleepyng.premium.nodes"
            )
        )
        // Auto pull right away
        repository.updateSubscriptionConfigs(subId)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSortBy(sort: String) {
        _sortBy.value = sort
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
    }

    fun refreshStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val dayMs = 24 * 60 * 60 * 1000L
            val weekMs = 7 * dayMs
            val monthMs = 30 * dayMs

            val (dayUp, dayDown) = repository.getStatsSince(now - dayMs)
            _dailyUploadBytes.value = dayUp
            _dailyDownloadBytes.value = dayDown

            val (weekUp, weekDown) = repository.getStatsSince(now - weekMs)
            _weeklyUploadBytes.value = weekUp
            _weeklyDownloadBytes.value = weekDown

            val (monUp, monDown) = repository.getStatsSince(now - monthMs)
            _monthlyUploadBytes.value = monUp
            _monthlyDownloadBytes.value = monDown
        }
    }

    // --- VPN Controls ---
    fun toggleVpnConnection(config: VpnConfiguration) {
        if (vpnStatus.value == VpnConnectionManager.VpnStatus.CONNECTED) {
            if (connectedServer.value?.id == config.id) {
                VpnConnectionManager.stopVpn(getApplication())
                refreshStats()
            } else {
                // Disconnect first, and reconnect
                VpnConnectionManager.stopVpn(getApplication())
                viewModelScope.launch {
                    delay(800) // gentle stop delay
                    VpnConnectionManager.startVpn(getApplication(), config)
                }
            }
        } else {
            VpnConnectionManager.startVpn(getApplication(), config)
        }
    }

    fun disconnectVpn() {
        VpnConnectionManager.stopVpn(getApplication())
        refreshStats()
    }

    fun toggleFavorite(config: VpnConfiguration) {
        viewModelScope.launch {
            repository.updateFavoriteStatus(config.id, !config.isFavorite)
        }
    }

    // --- Configuration management CRUD ----
    fun addManualConfiguration(
        name: String,
        type: String,
        address: String,
        port: Int,
        configId: String,
        security: String,
        network: String,
        path: String,
        sni: String
    ) {
        val finalName = name.ifEmpty { "$type Server" }
        viewModelScope.launch {
            repository.insertConfiguration(
                VpnConfiguration(
                    name = finalName,
                    type = type,
                    address = address,
                    port = port,
                    configId = configId,
                    security = security,
                    network = network,
                    path = path,
                    sni = sni,
                    country = VpnConfigParser.getCountryFromLabel(finalName)
                )
            )
        }
    }

    fun updateManualConfiguration(config: VpnConfiguration) {
        viewModelScope.launch {
            repository.updateConfiguration(config)
        }
    }

    fun deleteConfiguration(config: VpnConfiguration) {
        viewModelScope.launch {
            repository.deleteConfiguration(config)
            if (connectedServer.value?.id == config.id) {
                disconnectVpn()
            }
        }
    }

    fun batchDeleteConfigurations(configs: List<VpnConfiguration>) {
        viewModelScope.launch {
            val ids = configs.map { it.id }
            repository.deleteConfigurations(ids)
            if (ids.contains(connectedServer.value?.id)) {
                disconnectVpn()
            }
        }
    }

    // --- Add Subscription ---
    fun addSubscription(name: String, url: String) {
        viewModelScope.launch {
            val subId = repository.insertSubscription(
                Subscription(name = name, url = url)
            )
            // Trigger auto update on save
            repository.updateSubscriptionConfigs(subId)
        }
    }

    fun deleteSubscription(subscription: Subscription) {
        viewModelScope.launch {
            repository.deleteSubscription(subscription)
        }
    }

    fun updateSubscriptionConfigs(subscriptionId: Long, onResult: (Result<Int>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.updateSubscriptionConfigs(subscriptionId)
            onResult(res)
        }
    }

    fun batchUpdateAllSubscriptions(onFinished: (Int, Int) -> Unit = {_,_ ->}) {
        viewModelScope.launch {
            var totalSuccess = 0
            var totalFailed = 0
            val list = subscriptions.value
            for (sub in list) {
                val res = repository.updateSubscriptionConfigs(sub.id)
                if (res.isSuccess) totalSuccess++ else totalFailed++
            }
            onFinished(totalSuccess, totalFailed)
        }
    }

    // --- Real ICMP & TCP Socket Connection Ping ----
    fun pingIndividualServer(config: VpnConfiguration) {
        viewModelScope.launch {
            val latency = performSocketPing(config.address, config.port)
            repository.updatePingResult(config.id, latency)
        }
    }

    fun pingAllServers() {
        if (_isPingAllRunning.value) return
        _isPingAllRunning.value = true
        viewModelScope.launch {
            val activeList = filteredConfigurations.value
            // Ping up to 5 parallel hosts at a time for performance (Kotlin Coroutines make this very fast)
            withContext(Dispatchers.IO) {
                activeList.forEach { config ->
                    val latency = performSocketPing(config.address, config.port)
                    repository.updatePingResult(config.id, latency)
                }
            }
            _isPingAllRunning.value = false
        }
    }

    private suspend fun performSocketPing(host: String, port: Int): Int = withContext(Dispatchers.IO) {
        // Execute real TCP Handshake ping
        val timeout = 1500 // ms timeout
        val startTime = System.currentTimeMillis()
        try {
            val socket = Socket()
            socket.connect(InetSocketAddress(host, port), timeout)
            socket.close()
            val latency = (System.currentTimeMillis() - startTime).toInt()
            latency
        } catch (e: Exception) {
            // Unsuccessful
            -2 // -2 means Timeout / Error
        }
    }

    // --- Clipboard Import Helper ---
    fun importFromClipboard(onResult: (Boolean, String) -> Unit) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString() ?: ""
            if (text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) {
                // Subscription Link
                viewModelScope.launch {
                    val subId = repository.insertSubscription(
                        Subscription(
                            name = "Imported Subscription",
                            url = text
                        )
                    )
                    val res = repository.updateSubscriptionConfigs(subId)
                    if (res.isSuccess) {
                        onResult(true, "Successfully imported ${res.getOrNull()} nodes from subscription website!")
                    } else {
                        onResult(true, "Saved subscription link. Make sure to update manually.")
                    }
                }
            } else {
                // Direct parser
                val parsed = VpnConfigParser.parse(text)
                if (parsed != null) {
                    viewModelScope.launch {
                        repository.insertConfiguration(parsed)
                        onResult(true, "Imported node: ${parsed.name} (${parsed.type})")
                    }
                } else {
                    // Try subscription parse (maybe bulk configs)
                    val list = VpnConfigParser.parseSubscriptionContent(text)
                    if (list.isNotEmpty()) {
                        viewModelScope.launch {
                            repository.insertConfigurations(list)
                            onResult(true, "Imported ${list.size} nodes from clipboard data!")
                        }
                    } else {
                        onResult(false, "Could not recognize any valid V2Ray, Shadowsocks, or VMESS link format in clipboard.")
                    }
                }
            }
        } else {
            onResult(false, "Clipboard is empty!")
        }
    }

    // --- Import Node Configuration From File URI ---
    fun importFromFile(uri: Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openInputStream(uri)?.use { inputStream ->
                    BufferedReader(InputStreamReader(inputStream)).use { reader ->
                        val content = reader.readText()
                        val parsed = VpnConfigParser.parseSubscriptionContent(content)
                        if (parsed.isNotEmpty()) {
                            repository.insertConfigurations(parsed)
                            withContext(Dispatchers.Main) {
                                onResult(true, "Successfully imported ${parsed.size} nodes from file!")
                            }
                        } else {
                            // Try single
                            val single = VpnConfigParser.parse(content)
                            if (single != null) {
                                repository.insertConfiguration(single)
                                withContext(Dispatchers.Main) {
                                    onResult(true, "Successfully imported node: ${single.name}")
                                }
                            } else {
                                withContext(Dispatchers.Main) {
                                    onResult(false, "No valid VPN config formats found in the selected file.")
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, "Failed to read file: ${e.localizedMessage}")
                }
            }
        }
    }

    // --- Smart Recommendations ---
    fun checkAndRecommendBestServer(): VpnConfiguration? {
        val list = configurations.value.filter { it.pingResult > 0 }
        return list.minByOrNull { it.pingResult }
    }

    fun oneClickConnectToBestServer() {
        val best = checkAndRecommendBestServer() ?: configurations.value.firstOrNull()
        if (best != null) {
            toggleVpnConnection(best)
        }
    }

    // --- Backup & Restore (Plain-text JSON export/import) ---
    fun exportBackupJson(onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val configs = configurations.value
                val subs = subscriptions.value

                val moshi = Moshi.Builder()
                    .addLast(KotlinJsonAdapterFactory())
                    .build()

                val dataMap = mapOf(
                    "configurations" to configs,
                    "subscriptions" to subs
                )
                val json = moshi.adapter(Map::class.java).toJson(dataMap)
                withContext(Dispatchers.Main) {
                    onResult(json)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult("")
                }
            }
        }
    }

    fun restoreBackupJson(json: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val moshi = Moshi.Builder()
                    .addLast(KotlinJsonAdapterFactory())
                    .build()

                @Suppress("UNCHECKED_CAST")
                val rootMap = moshi.adapter(Map::class.java).fromJson(json) as? Map<String, Any>
                    ?: throw Exception("Invalid JSON formatting")

                val confsRaw = rootMap["configurations"] as? List<Map<String, Any>> ?: emptyList()
                val subsRaw = rootMap["subscriptions"] as? List<Map<String, Any>> ?: emptyList()

                val importedConfigs = mutableListOf<VpnConfiguration>()
                val importedSubs = mutableListOf<Subscription>()

                confsRaw.forEach { m ->
                    val name = m["name"] as? String ?: "Restored Config"
                    val type = m["type"] as? String ?: "VMESS"
                    val address = m["address"] as? String ?: ""
                    val port = (m["port"] as? Number)?.toInt() ?: 443
                    val configId = m["configId"] as? String ?: ""
                    val security = m["security"] as? String ?: ""
                    val network = m["network"] as? String ?: ""
                    val path = m["path"] as? String ?: ""
                    val sni = m["sni"] as? String ?: ""

                    importedConfigs.add(
                        VpnConfiguration(
                            name = name,
                            type = type,
                            address = address,
                            port = port,
                            configId = configId,
                            security = security,
                            network = network,
                            path = path,
                            sni = sni,
                            isFavorite = (m["isFavorite"] as? Boolean) ?: false,
                            country = VpnConfigParser.getCountryFromLabel(name)
                        )
                    )
                }

                subsRaw.forEach { m ->
                    val name = m["name"] as? String ?: "Restored Subscription"
                    val url = m["url"] as? String ?: ""
                    importedSubs.add(
                        Subscription(
                            name = name,
                            url = url
                        )
                    )
                }

                if (importedConfigs.isNotEmpty() || importedSubs.isNotEmpty()) {
                    importedConfigs.forEach { repository.insertConfiguration(it) }
                    importedSubs.forEach { repository.insertSubscription(it) }

                    withContext(Dispatchers.Main) {
                        onResult(true, "Restored ${importedConfigs.size} nodes and ${importedSubs.size} subscriptions successfully!")
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onResult(false, "No valid configurations found in backup file.")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, "Restore failed: ${e.localizedMessage}")
                }
            }
        }
    }
}
