package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import com.example.data.Subscription
import com.example.data.VpnConfiguration
import com.example.data.VpnConfigParser
import com.example.service.VpnConnectionManager
import kotlinx.coroutines.launch
import java.util.*
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: VpnViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State bindings
    val configurations by viewModel.filteredConfigurations.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val connectedServer by viewModel.connectedServer.collectAsStateWithLifecycle()
    val durationSecs by viewModel.connectionTimeSecs.collectAsStateWithLifecycle()
    val upSpeed by viewModel.uploadSpeed.collectAsStateWithLifecycle()
    val downSpeed by viewModel.downloadSpeed.collectAsStateWithLifecycle()
    val totalUpBytes by viewModel.sessionUploadBytes.collectAsStateWithLifecycle()
    val totalDownBytes by viewModel.sessionDownloadBytes.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val sortBy by viewModel.sortBy.collectAsStateWithLifecycle()
    val isPingAllRunning by viewModel.isPingAllRunning.collectAsStateWithLifecycle()
    val currentTheme by viewModel.themeMode.collectAsStateWithLifecycle()

    // Aggregated stats
    val dailyUp by viewModel.dailyUploadBytes.collectAsStateWithLifecycle()
    val dailyDown by viewModel.dailyDownloadBytes.collectAsStateWithLifecycle()
    val weeklyUp by viewModel.weeklyUploadBytes.collectAsStateWithLifecycle()
    val weeklyDown by viewModel.weeklyDownloadBytes.collectAsStateWithLifecycle()
    val monthlyUp by viewModel.monthlyUploadBytes.collectAsStateWithLifecycle()
    val monthlyDown by viewModel.monthlyDownloadBytes.collectAsStateWithLifecycle()

    // Screen sheets / dialog triggers
    var showAddManualDialog by remember { mutableStateOf(false) }
    var showAddSubscriptionDialog by remember { mutableStateOf(false) }
    var showQrGeneratorDialog by remember { mutableStateOf<VpnConfiguration?>(null) }
    var showEditNodeDialog by remember { mutableStateOf<VpnConfiguration?>(null) }
    var showQrScannerMockDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var showStatsDetailsDialog by remember { mutableStateOf(false) }

    // Backup import / export file pickers
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.importFromFile(it) { success, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                viewModel.refreshStats()
            }
        }
    }

    // Active Bottom section state (Tab selection)
    var bottomTab by remember { mutableStateOf("Nodes") } // Nodes, Subscriptions, Favorites

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CompassCalibration,
                            contentDescription = "Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "sleepyNG",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.5.sp
                        )
                    }
                },
                actions = {
                    // Theme Switcher button
                    IconButton(onClick = {
                        val next = when (currentTheme) {
                            "dark" -> "amoled"
                            "amoled" -> "light"
                            else -> "dark"
                        }
                        viewModel.setThemeMode(next)
                    }) {
                        Icon(
                            imageVector = when (currentTheme) {
                                "dark" -> Icons.Default.DarkMode
                                "amoled" -> Icons.Default.BrightnessLow
                                else -> Icons.Default.LightMode
                            },
                            contentDescription = "Switch Theme"
                        )
                    }

                    // Backup & Restore button
                    IconButton(onClick = { showBackupRestoreDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = "Backup & Restore"
                        )
                    }

                    // Ping All button
                    IconButton(
                        onClick = { viewModel.pingAllServers() },
                        enabled = !isPingAllRunning
                    ) {
                        if (isPingAllRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Ping All Servers",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            var expandedFab by remember { mutableStateOf(false) }
            Column(horizontalAlignment = Alignment.End) {
                if (expandedFab) {
                    FloatingActionButton(
                        onClick = {
                            expandedFab = false
                            showAddSubscriptionDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RssFeed, contentDescription = "Add Subscription")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Subscription")
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            expandedFab = false
                            showQrScannerMockDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR Code")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan QR Code")
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            expandedFab = false
                            // Trigger clipboard import
                            viewModel.importFromClipboard { success, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                viewModel.refreshStats()
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Import Clipboard")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Import Clipboard")
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            expandedFab = false
                            showAddManualDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = "Manual Add")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Manual Add Node")
                        }
                    }
                }

                FloatingActionButton(
                    onClick = { expandedFab = !expandedFab },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = if (expandedFab) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Add node configuration menu"
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ------------------ Top Section: VPN Status Indicator & Selected Server --------------------
            item {
                VpnStatusIndicatorHeader(
                    status = vpnStatus,
                    selectedConfig = connectedServer ?: checkAndRecommendDefault(configurations, viewModel),
                    onRecommendClick = {
                        val recommended = viewModel.checkAndRecommendBestServer()
                        if (recommended != null) {
                            Toast.makeText(context, "Recommended: ${recommended.name} (${recommended.pingResult}ms)", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Please run a ping test first to detect fastest server!", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }

            // ------------------ Middle Section: Large Circular Connect Button --------------------
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularPowerButton(
                        status = vpnStatus,
                        onClick = {
                            val activeCfg = connectedServer ?: viewModel.checkAndRecommendBestServer() ?: configurations.firstOrNull()
                            if (activeCfg == null) {
                                Toast.makeText(context, "No server nodes available. Please add some configurations first!", Toast.LENGTH_LONG).show()
                            } else {
                                viewModel.toggleVpnConnection(activeCfg)
                            }
                        }
                    )
                }
            }

            // ------------------ Statistics Section: Speed, Duration & Data usage --------------------
            item {
                VpnStatsDashboardView(
                    vpnStatus = vpnStatus,
                    durationSecs = durationSecs,
                    upSpeed = upSpeed,
                    downSpeed = downSpeed,
                    sessionUpBytes = totalUpBytes,
                    sessionDownBytes = totalDownBytes,
                    onStatsClick = { showStatsDetailsDialog = true }
                )
            }

            // ------------------ Filters Box (Search & Category list & Sort selectors) ------------------
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search node name, country, IP address...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        singleLine = true
                    )

                    // Tab-based Category selectors for bottom list (Nodes, Subscriptions, Favorites)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Nodes", "Subscriptions", "Favorites").forEach { category ->
                            val isSelected = bottomTab == category
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    bottomTab = category
                                    when (category) {
                                        "Nodes" -> viewModel.setSelectedCategory("All")
                                        "Subscriptions" -> viewModel.setSelectedCategory("Subscriptions")
                                        "Favorites" -> viewModel.setSelectedCategory("Favorites")
                                    }
                                },
                                label = { Text(category) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Sorting selectors row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sort by: ${sortBy}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Name", "Ping", "Last Connected").forEach { sortOption ->
                                val isSelected = sortBy == sortOption
                                SuggestionChip(
                                    onClick = { viewModel.setSortBy(sortOption) },
                                    label = { Text(sortOption) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                        labelColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // ------------------ Bottom Section: Servers / Subscriptions List --------------------
            if (bottomTab == "Subscriptions") {
                if (subscriptions.isEmpty()) {
                    item {
                        EmptyListPlaceholder(
                            imageVector = Icons.Outlined.RssFeed,
                            message = "No subscription sources. Add base64 or mixed links to sync nodes!"
                        )
                    }
                } else {
                    items(subscriptions) { sub ->
                        SubscriptionGroupItem(
                            subscription = sub,
                            onUpdateClick = {
                                Toast.makeText(context, "Updating ${sub.name}...", Toast.LENGTH_SHORT).show()
                                viewModel.updateSubscriptionConfigs(sub.id) { res ->
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "Synchronized success! Loaded ${res.getOrNull()} configurations.", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Synchronization failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            onDeleteClick = { viewModel.deleteSubscription(sub) }
                        )
                    }
                }
            } else {
                // Nodes / Favorites view
                if (configurations.isEmpty()) {
                    item {
                        EmptyListPlaceholder(
                            imageVector = Icons.Outlined.Dns,
                            message = "No VPN server hosts configured yet. Press the corner (+) FAB button to add configurations!"
                        )
                    }
                } else {
                    items(configurations) { config ->
                        val isConnected = connectedServer?.id == config.id && vpnStatus == VpnConnectionManager.VpnStatus.CONNECTED
                        ServerConfigItemCard(
                            config = config,
                            isConnected = isConnected,
                            onSelect = { viewModel.toggleVpnConnection(config) },
                            onFavoriteToggle = { viewModel.toggleFavorite(config) },
                            onPingClick = { viewModel.pingIndividualServer(config) },
                            onEditClick = { showEditNodeDialog = config },
                            onDeleteClick = { viewModel.deleteConfiguration(config) },
                            onQrClick = { showQrGeneratorDialog = config }
                        )
                    }
                }
            }

            // Quick footer bottom spacing
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    // -------------------------------------------------------------
    // All UI Sheet Dialog definitions
    // -------------------------------------------------------------

    // 1. ADD MANUAL NODE DIALOG
    if (showAddManualDialog) {
        ManualNodeAddEditDialog(
            isEdit = false,
            onDismiss = { showAddManualDialog = false },
            onSave = { name, type, address, port, configId, security, network, path, sni ->
                viewModel.addManualConfiguration(name, type, address, port, configId, security, network, path, sni)
                showAddManualDialog = false
            }
        )
    }

    // 2. EDIT NODE DIALOG
    if (showEditNodeDialog != null) {
        val editingConfig = showEditNodeDialog!!
        ManualNodeAddEditDialog(
            isEdit = true,
            initialConfig = editingConfig,
            onDismiss = { showEditNodeDialog = null },
            onSave = { name, type, address, port, configId, security, network, path, sni ->
                viewModel.updateManualConfiguration(
                    editingConfig.copy(
                        name = name,
                        type = type,
                        address = address,
                        port = port,
                        configId = configId,
                        security = security,
                        network = network,
                        path = path,
                        sni = sni
                    )
                )
                showEditNodeDialog = null
            }
        )
    }

    // 3. ADD SUBSCRIPTION DIALOG
    if (showAddSubscriptionDialog) {
        AddSubscriptionDialog(
            onDismiss = { showAddSubscriptionDialog = false },
            onSave = { name, url ->
                viewModel.addSubscription(name, url)
                showAddSubscriptionDialog = false
                Toast.makeText(context, "Downloading node configs from subscription url...", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 4. QR GENERATOR DIALOG
    if (showQrGeneratorDialog != null) {
        QrGeneratorViewDialog(
            config = showQrGeneratorDialog!!,
            onDismiss = { showQrGeneratorDialog = null }
        )
    }

    // 5. BACKUP & RESTORE DIALOG
    if (showBackupRestoreDialog) {
        BackupRestoreDialog(
            viewModel = viewModel,
            onFilePickerClick = { filePickerLauncher.launch(arrayOf("application/json", "text/*")) },
            onDismiss = { showBackupRestoreDialog = false }
        )
    }

    // 6. DETAILED TRAFFIC STATISTICS DIALOG
    if (showStatsDetailsDialog) {
        TrafficHistoryStatsDialog(
            dailyUp = dailyUp,
            dailyDown = dailyDown,
            weeklyUp = weeklyUp,
            weeklyDown = weeklyDown,
            monthlyUp = monthlyUp,
            monthlyDown = monthlyDown,
            onReset = { viewModel.refreshStats() },
            onDismiss = { showStatsDetailsDialog = false }
        )
    }

    // 7. QR CODE SCANNER SIMULATOR DIALOG (No emulator camera sandbox fallback helper)
    if (showQrScannerMockDialog) {
        QrScannerMockDialog(
            onDismiss = { showQrScannerMockDialog = false },
            onScanResultText = { resultText ->
                showQrScannerMockDialog = false
                // Parse and add
                val parsed = VpnConfigParser.parse(resultText)
                if (parsed != null) {
                    viewModel.addManualConfiguration(
                        parsed.name, parsed.type, parsed.address, parsed.port,
                        parsed.configId, parsed.security, parsed.network, parsed.path, parsed.sni
                    )
                    Toast.makeText(context, "Nodes parsed from scanned QR: ${parsed.name}", Toast.LENGTH_LONG).show()
                } else {
                    val batch = VpnConfigParser.parseSubscriptionContent(resultText)
                    if (batch.isNotEmpty()) {
                        scope.launch {
                            viewModel.batchDeleteConfigurations(emptyList()) // trigger update
                            batch.forEach { cfg ->
                                viewModel.addManualConfiguration(
                                    cfg.name, cfg.type, cfg.address, cfg.port,
                                    cfg.configId, cfg.security, cfg.network, cfg.path, cfg.sni
                                )
                            }
                            Toast.makeText(context, "Loaded ${batch.size} configurations from bulk QR!", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        Toast.makeText(context, "QR input did not represent a valid shadowsocks, VMESS, or VLESS string.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

// ----------------- HELPERS & SMALL VIEW ITEMS BELOW -----------------

@Composable
fun checkAndRecommendDefault(configs: List<VpnConfiguration>, viewModel: VpnViewModel): VpnConfiguration? {
    return remember(configs) {
        viewModel.checkAndRecommendBestServer() ?: configs.firstOrNull()
    }
}

@Composable
fun VpnStatusIndicatorHeader(
    status: VpnConnectionManager.VpnStatus,
    selectedConfig: VpnConfiguration?,
    onRecommendClick: () -> Unit
) {
    val statusText = when (status) {
        VpnConnectionManager.VpnStatus.CONNECTED -> "CONNECTED"
        VpnConnectionManager.VpnStatus.CONNECTING -> "TUNNELING"
        VpnConnectionManager.VpnStatus.DISCONNECTED -> "SAFE & DISCONNECTED"
    }

    val statusColor = when (status) {
        VpnConnectionManager.VpnStatus.CONNECTED -> MaterialTheme.colorScheme.secondary
        VpnConnectionManager.VpnStatus.CONNECTING -> MaterialTheme.colorScheme.primary
        VpnConnectionManager.VpnStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val pingResult = selectedConfig?.pingResult ?: -1
    val isConnected = status == VpnConnectionManager.VpnStatus.CONNECTED

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Rounded badge matching: VLESS • TOKYO-S04
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = selectedConfig?.let { "${it.type.uppercase()} • ${it.name.uppercase()}" } 
                        ?: "NO ACTIVE CONFIGURATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Connected text with glowy green dot
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                        .then(
                            if (isConnected) {
                                Modifier.drawBehind {
                                    drawCircle(
                                        color = statusColor.copy(alpha = 0.4f),
                                        radius = size.minDimension * 1.2f
                                    )
                                }
                            } else Modifier
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = statusText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Latency row
            val latencyText = when {
                pingResult == -1 -> "--"
                pingResult == -2 -> "Timeout"
                else -> "${pingResult}ms"
            }
            val latencyColor = when {
                pingResult == -1 -> MaterialTheme.colorScheme.onSurfaceVariant
                pingResult < 100 -> MaterialTheme.colorScheme.secondary
                else -> Color(0xFFE03131)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Latency: ",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = latencyText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = latencyColor
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                // Smart select tool
                TextButton(
                    onClick = onRecommendClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Smart Node Selector",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Smart Select", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun CircularPowerButton(
    status: VpnConnectionManager.VpnStatus,
    onClick: () -> Unit
) {
    val activeColor = when (status) {
        VpnConnectionManager.VpnStatus.CONNECTED -> MaterialTheme.colorScheme.primary
        VpnConnectionManager.VpnStatus.CONNECTING -> MaterialTheme.colorScheme.primary
        VpnConnectionManager.VpnStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    }

    val isConnected = status == VpnConnectionManager.VpnStatus.CONNECTED
    val isConnecting = status == VpnConnectionManager.VpnStatus.CONNECTING

    val scopeAnimation = rememberInfiniteTransition(label = "powerPulse")
    val pulseRatio by scopeAnimation.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseFloat"
    )

    val scaleFactor = if (isConnecting || isConnected) pulseRatio else 1.0f

    Box(
        modifier = Modifier
            .size(220.dp)
            .clickable(
                onClick = onClick,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Glowing halo
        if (isConnected || isConnecting) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .drawBehind {
                        drawCircle(
                            color = activeColor.copy(alpha = 0.08f * scaleFactor),
                            radius = (size.minDimension / 1.4f) * scaleFactor
                        )
                    }
            )
        }

        // Circular Outer border + core Button
        Box(
            modifier = Modifier
                .size(180.dp)
                .border(
                    width = 4.dp,
                    color = if (isConnected || isConnecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "VPN Connect Lightning Bolt",
                    tint = if (isConnected || isConnecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (status) {
                        VpnConnectionManager.VpnStatus.CONNECTED -> "TAP TO STOP"
                        VpnConnectionManager.VpnStatus.CONNECTING -> "TUNNELING"
                        VpnConnectionManager.VpnStatus.DISCONNECTED -> "TAP TO START"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isConnected || isConnecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@Composable
fun VpnStatsDashboardView(
    vpnStatus: VpnConnectionManager.VpnStatus,
    durationSecs: Long,
    upSpeed: Long,
    downSpeed: Long,
    sessionUpBytes: Long,
    sessionDownBytes: Long,
    onStatsClick: () -> Unit
) {
    val totalBytesStr = formatTrafficBytes(sessionUpBytes + sessionDownBytes)
    val isConnected = vpnStatus == VpnConnectionManager.VpnStatus.CONNECTED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onStatsClick() }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: Duration & Total Data (Bento style symmetric grid cards)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Duration Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "DURATION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (isConnected) formatDurationString(durationSecs) else "00:00",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Total Data Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "TOTAL DATA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (isConnected) totalBytesStr else "0.00 KB",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Row 2: Upload Speed & Download Speed
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Upload Speed Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Up Arrow graphic box matching purple accent
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Upload speed icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "UPLOAD",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isConnected) formatSpeedString(upSpeed) else "0.0 KB/s",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Download Speed Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Down Arrow graphic box matching lavender accent
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Download speed icon",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "DOWNLOAD",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isConnected) formatSpeedString(downSpeed) else "0.0 KB/s",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

fun formatSpeedString(bytesPerSec: Long): String {
    val kb = bytesPerSec / 1024.0
    return if (kb >= 1024) {
        String.format(Locale.getDefault(), "%.1f MB/s", kb / 1024.0)
    } else {
        String.format(Locale.getDefault(), "%.1f KB/s", kb)
    }
}

fun formatDurationString(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", m, s)
    }
}

fun formatTrafficBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> String.format(Locale.getDefault(), "%.2f GB", gb)
        mb >= 1 -> String.format(Locale.getDefault(), "%.1f MB", mb)
        else -> String.format(Locale.getDefault(), "%.0f KB", kb)
    }
}

@Composable
fun ServerConfigItemCard(
    config: VpnConfiguration,
    isConnected: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onPingClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onQrClick: () -> Unit
) {
    var expandedMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flag/Emblem representation
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                val emblem = when (config.country.lowercase()) {
                    "united states" -> "🇺🇸"
                    "japan" -> "🇯🇵"
                    "singapore" -> "🇸🇬"
                    "hong kong" -> "🇭🇰"
                    "germany" -> "🇩🇪"
                    "united kingdom" -> "🇬🇧"
                    "canada" -> "🇨🇦"
                    "france" -> "🇫🇷"
                    "south korea" -> "🇰🇷"
                    "netherlands" -> "🇳🇱"
                    else -> "🌐"
                }
                Text(text = emblem, fontSize = 24.sp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Info column
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = config.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Protocol Tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = config.type,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${config.address}:${config.port}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Ping test widget
            Box(
                modifier = Modifier
                    .clickable { onPingClick() }
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val ping = config.pingResult
                val (pingLabel, pingColor) = when {
                    ping == -1 -> Pair("Ping", MaterialTheme.colorScheme.onSurfaceVariant)
                    ping == -2 -> Pair("T/O", Color(0xFFE03131))
                    ping < 100 -> Pair("${ping}ms", Color(0xFF2B8A3E))  // Green
                    ping < 300 -> Pair("${ping}ms", Color(0xFFF59F00))  // Yellow
                    else -> Pair("${ping}ms", Color(0xFFE03131))        // Red
                }

                Text(
                    text = pingLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = pingColor
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Favorite star button
            IconButton(onClick = onFavoriteToggle) {
                Icon(
                    imageVector = if (config.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Favorite star toggle",
                    tint = if (config.isFavorite) Color(0xFFFAB005) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // More item menu
            Box {
                IconButton(onClick = { expandedMenu = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Configuration details menu"
                    )
                }

                DropdownMenu(
                    expanded = expandedMenu,
                    onDismissRequest = { expandedMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Display QR Code") },
                        onClick = {
                            expandedMenu = false
                            onQrClick()
                        },
                        leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Configuration") },
                        onClick = {
                            expandedMenu = false
                            onEditClick()
                        },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Node") },
                        onClick = {
                            expandedMenu = false
                            onDeleteClick()
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) }
                    )
                }
            }
        }
    }
}

@Composable
fun SubscriptionGroupItem(
    subscription: Subscription,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.RssFeed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subscription.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subscription.url,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (subscription.lastUpdated > 0) "Last synced: ${android.text.format.DateFormat.format("yyyy-MM-dd HH:mm", subscription.lastUpdated)}" else "Never synced",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(onClick = onUpdateClick) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "Sync subscription link",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete subscription node list",
                    tint = Color(0xFFC92A2A)
                )
            }
        }
    }
}

@Composable
fun EmptyListPlaceholder(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium
        )
    }
}

// -------------------------------------------------------------
// Dialog Component Implementations
// -------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Nodes Subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paste in a Base64 or plain V2Ray subscription web URL.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subscription Name") },
                    placeholder = { Text("e.g. My Premium Servers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL Link") },
                    placeholder = { Text("https://example.com/sub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Mock test helper
                TextButton(
                    onClick = {
                        name = "sleepyNG Premium Trial Feed"
                        url = "https://sleepyng.mock/premium-trial"
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Auto fill sleepyNG simulation URL")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (url.isNotEmpty()) onSave(name.ifEmpty { "Shared Node Subscription" }, url) },
                enabled = url.isNotEmpty()
            ) {
                Text("Import Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualNodeAddEditDialog(
    isEdit: Boolean,
    initialConfig: VpnConfiguration? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialConfig?.name ?: "") }
    var type by remember { mutableStateOf(initialConfig?.type ?: "VMESS") }
    var address by remember { mutableStateOf(initialConfig?.address ?: "") }
    var portRaw by remember { mutableStateOf(initialConfig?.port?.toString() ?: "443") }
    var configId by remember { mutableStateOf(initialConfig?.configId ?: "") }
    var security by remember { mutableStateOf(initialConfig?.security ?: "none") }
    var network by remember { mutableStateOf(initialConfig?.network ?: "tcp") }
    var path by remember { mutableStateOf(initialConfig?.path ?: "") }
    var sni by remember { mutableStateOf(initialConfig?.sni ?: "") }

    val protocols = listOf("VMESS", "VLESS", "Trojan", "Shadowsocks", "SOCKS", "HTTP Proxy")
    var typeDropdown by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Vpn Config" else "Add Manual Node") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(scrollState)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Protocol Dropdown
                ExposedDropdownMenuBox(
                    expanded = typeDropdown,
                    onExpandedChange = { typeDropdown = !typeDropdown }
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = type,
                        onValueChange = {},
                        label = { Text("Protocol") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdown) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = typeDropdown,
                        onDismissRequest = { typeDropdown = false }
                    ) {
                        protocols.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p) },
                                onClick = {
                                    type = p
                                    typeDropdown = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Server Label") },
                    placeholder = { Text("My Fast Connection") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address/IP") },
                        placeholder = { Text("198.51.100.22") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )

                    OutlinedTextField(
                        value = portRaw,
                        onValueChange = { portRaw = it },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = configId,
                    onValueChange = { configId = it },
                    label = { Text(when(type) {
                        "Shadowsocks" -> "Encryption Method & Password"
                        "Trojan" -> "Password"
                        else -> "Credentials/UUID"
                    }) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Advanced VMESS / VLESS details mapping
                if (type == "VMESS" || type == "VLESS" || type == "Trojan") {
                    Text("TCP/WS Obfuscation", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = security,
                            onValueChange = { security = it },
                            label = { Text("Security (tls/none)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = network,
                            onValueChange = { network = it },
                            label = { Text("Network (tcp/ws)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it },
                        label = { Text("WS Path (e.g. /ws)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = sni,
                        onValueChange = { sni = it },
                        label = { Text("SNI (Host Header)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = portRaw.toIntOrNull() ?: 443
                    if (address.isNotEmpty()) {
                        onSave(name, type, address, p, configId, security, network, path, sni)
                    }
                },
                enabled = address.isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun QrGeneratorViewDialog(
    config: VpnConfiguration,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    // Build standard URI config text representation
    val configUriString = config.rawConfigUrl.ifEmpty {
        val tagEncoded = Uri.encode(config.name)
        when (config.type.lowercase()) {
            "vless" -> "vless://${config.configId}@${config.address}:${config.port}?security=${config.security}&type=${config.network}&path=${Uri.encode(config.path)}&sni=${config.sni}#$tagEncoded"
            "trojan" -> "trojan://${config.configId}@${config.address}:${config.port}?security=${config.security}&sni=${config.sni}#$tagEncoded"
            "shadowsocks" -> "ss://${config.configId}@${config.address}:${config.port}#$tagEncoded"
            "socks" -> "socks://${config.configId}@${config.address}:${config.port}#$tagEncoded"
            else -> "vmess://[JSON BASE64 ENCODED]"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Node QR Code",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = config.name,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                // High fidelity vector QR code mockup drawn on Canvas
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Generate a clean pseudo-random QR pattern based on the string hash so it changes with configuration details
                        val hash = abs(configUriString.hashCode())
                        val sizeCells = 15
                        val cellW = size.width / sizeCells
                        val cellH = size.height / sizeCells

                        // Draw QR standard corner anchors
                        listOf(
                            Offset(0f, 0f),
                            Offset(0f, size.height - cellH * 4),
                            Offset(size.width - cellW * 4, 0f)
                        ).forEach { corner ->
                            // Outer anchor index box
                            drawRect(
                                color = Color.Black,
                                topLeft = corner,
                                size = androidx.compose.ui.geometry.Size(cellW * 4, cellH * 4)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(corner.x + cellW, corner.y + cellH),
                                size = androidx.compose.ui.geometry.Size(cellW * 2, cellH * 2)
                            )
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(corner.x + cellW * 1.5f, corner.y + cellH * 1.5f),
                                size = androidx.compose.ui.geometry.Size(cellW, cellH)
                            )
                        }

                        // Fill in remaining cells pseudo-randomly
                        val rand = Random(hash.toLong())
                        for (i in 0 until sizeCells) {
                            for (j in 0 until sizeCells) {
                                // Skip corner anchor quadrants
                                val isAnchor = (i < 4 && j < 4) || (i < 4 && j >= sizeCells - 4) || (i >= sizeCells - 4 && j < 4)
                                if (!isAnchor) {
                                    if (rand.nextBoolean()) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(i * cellW, j * cellH),
                                            size = androidx.compose.ui.geometry.Size(cellW + 0.5f, cellH + 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Copy configuration trigger
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("VPN configuration Link", configUriString)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Config Link copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy Node URL")
                }

                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun BackupRestoreDialog(
    viewModel: VpnViewModel,
    onFilePickerClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup & Restore") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Export your current nodes and subscriptions into a portable JSON string, or restore them from file.", fontSize = 13.sp)

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        viewModel.exportBackupJson { json ->
                            if (json.isNotEmpty()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("sleepyNG Backup", json)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Full backup string copied to clipboard! Save it safely.", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Failed to compile backup", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CopyAll, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy Full Backup JSON")
                }

                OutlinedButton(
                    onClick = onFilePickerClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Backup File (.json)")
                }

                // Quick input restorer
                var showPasteBox by remember { mutableStateOf(false) }
                if (!showPasteBox) {
                    TextButton(onClick = { showPasteBox = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Paste backup text manually")
                    }
                } else {
                    var manualBackupText by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = manualBackupText,
                        onValueChange = { manualBackupText = it },
                        placeholder = { Text("Paste JSON backup here") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            viewModel.restoreBackupJson(manualBackupText) { ok, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (ok) {
                                    onDismiss()
                                    viewModel.refreshStats()
                                }
                            }
                        },
                        enabled = manualBackupText.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Verify & Build Restore")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun TrafficHistoryStatsDialog(
    dailyUp: Long,
    dailyDown: Long,
    weeklyUp: Long,
    weeklyDown: Long,
    monthlyUp: Long,
    monthlyDown: Long,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bandwidth statistics")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Analyzed local data volumes based on active connection logs:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                // Today
                StatsRow(title = "Today statistics", upload = dailyUp, download = dailyDown)
                // This Week
                StatsRow(title = "This Week statistics", upload = weeklyUp, download = weeklyDown)
                // This Month
                StatsRow(title = "This Month statistics", upload = monthlyUp, download = monthlyDown)

                Text(
                    text = "Total Usage: ${formatTrafficBytes(monthlyUp + monthlyDown)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onReset()
            }) {
                Text("Force Refresh")
            }
        }
    )
}

@Composable
fun StatsRow(title: String, upload: Long, download: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .padding(10.dp)
    ) {
        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Download:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = formatTrafficBytes(download), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Upload:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = formatTrafficBytes(upload), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerMockDialog(
    onDismiss: () -> Unit,
    onScanResultText: (String) -> Unit
) {
    var rawInputText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import from QR Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Simulates camera frame parsing. Paste raw configuration URL string or a base64 subscription link that you'd scan as a QR code:", fontSize = 12.sp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(40.dp))
                        Text("[Camera Mock Scanner View]", color = Color.White, fontSize = 11.sp)
                    }
                }

                OutlinedTextField(
                    value = rawInputText,
                    onValueChange = { rawInputText = it },
                    label = { Text("Camera Scan Input Text") },
                    placeholder = { Text("ss://YWVzLTI1Ni... Or base64 text feed") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick mock generator triggers
                Text(text = "Quick Demo Scans:", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { rawInputText = "ss://YWVzLTI1Ni1nY206c3VwZXJzZWNyZXRwYXNz@142.250.72.14:8388#🇨🇦 Montreal-SS-QR" },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("SS Node", fontSize = 10.sp)
                    }
                    Button(
                        onClick = { rawInputText = "vless://93fb82fe-33ca-4a0b-80a9-efcc203e878e@198.51.100.55:443?security=tls&type=ws&path=%2Fvless&sni=us.sleepyng.com#🇺🇸 Seattle-VLESS-QR" },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("VLESS Node", fontSize = 10.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (rawInputText.isNotEmpty()) onScanResultText(rawInputText) },
                enabled = rawInputText.isNotEmpty()
            ) {
                Text("Process Scan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
