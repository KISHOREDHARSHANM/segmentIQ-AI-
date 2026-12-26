package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ScatterPlot
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppRoute
import com.example.model.AsyncOperationState
import com.example.model.CustomerClusterPoint
import com.example.model.segmentColorCompose
import com.example.ui.components.SegmentIQBrandMark
import com.example.ui.components.StatusBadge
import com.example.ui.screens.AnalysisHistoryScreen
import com.example.ui.screens.CustomerAnalyticsScreen
import com.example.ui.screens.DataCleaningScreen
import com.example.ui.screens.MarketingIntelligenceScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SegmentInsightsScreen
import com.example.ui.screens.SegmentationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UploadDatasetScreen
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SegmentIQTheme
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun iconForRoute(route: AppRoute): ImageVector = when (route) {
    AppRoute.OVERVIEW -> Icons.Outlined.Dashboard
    AppRoute.CUSTOMER_ANALYTICS -> Icons.Outlined.Analytics
    AppRoute.UPLOAD_DATASET -> Icons.Outlined.UploadFile
    AppRoute.DATA_CLEANING -> Icons.Outlined.CleaningServices
    AppRoute.SEGMENTATION -> Icons.Outlined.ScatterPlot
    AppRoute.SEGMENT_INSIGHTS -> Icons.Outlined.Insights
    AppRoute.MARKETING_INTELLIGENCE -> Icons.Outlined.Campaign
    AppRoute.REPORTS -> Icons.Outlined.Description
    AppRoute.ANALYSIS_HISTORY -> Icons.Outlined.History
    AppRoute.SETTINGS -> Icons.Outlined.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentIQApp(viewModel: SegmentIQViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    SegmentIQTheme(darkTheme = settings.darkMode) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        var showNotifications by remember { mutableStateOf(false) }
        var showProfileMenu by remember { mutableStateOf(false) }
        var sidebarCollapsed by remember { mutableStateOf(false) }

        // Return to Overview on system back from secondary screens
        if (state.currentRoute != AppRoute.OVERVIEW) {
            BackHandler {
                viewModel.navigateTo(AppRoute.OVERVIEW)
            }
        }

        if (showNotifications) {
            NotificationsDialog(
                notes = state.notifications,
                onClear = {
                    viewModel.clearNotifications()
                    showNotifications = false
                },
                onDismiss = { showNotifications = false }
            )
        }

        state.inspectedCustomer?.let { customer ->
            CustomerDetailDialog(
                customer = customer,
                onDismiss = { viewModel.setInspectedCustomer(null) }
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp

            val mainScaffold: @Composable () -> Unit = {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        if (isExpandedScreen) {
                                            sidebarCollapsed = !sidebarCollapsed
                                        } else {
                                            scope.launch { drawerState.open() }
                                        }
                                    },
                                    modifier = Modifier.testTag("menu_toggle_button")
                                ) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Toggle navigation menu")
                                }
                            },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SegmentIQBrandMark(sizeDp = 30)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = state.currentRoute.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "SegmentIQ AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryTeal
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showNotifications = true },
                                    modifier = Modifier.testTag("notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (state.notifications.isNotEmpty()) {
                                                Badge(containerColor = PrimaryTeal) {
                                                    Text("${state.notifications.size.coerceAtMost(9)}")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                                    }
                                }
                                Box {
                                    IconButton(
                                        onClick = { showProfileMenu = true },
                                        modifier = Modifier.testTag("profile_menu_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryNavy.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Person,
                                                contentDescription = "Account menu",
                                                tint = PrimaryNavy,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showProfileMenu,
                                        onDismissRequest = { showProfileMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(settings.analystName, fontWeight = FontWeight.SemiBold)
                                                    Text(settings.analystEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            },
                                            onClick = { showProfileMenu = false }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Analysis History") },
                                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                                            onClick = {
                                                showProfileMenu = false
                                                viewModel.navigateTo(AppRoute.ANALYSIS_HISTORY)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings") },
                                            leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                            onClick = {
                                                showProfileMenu = false
                                                viewModel.navigateTo(AppRoute.SETTINGS)
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // Operation status / progress bar
                        when (val op = state.operationState) {
                            is AsyncOperationState.Running -> {
                                Surface(color = PrimaryTeal.copy(alpha = 0.08f), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        Text(op.message, style = MaterialTheme.typography.labelMedium, color = PrimaryNavy)
                                        Spacer(Modifier.height(4.dp))
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = PrimaryTeal)
                                    }
                                }
                            }
                            is AsyncOperationState.Success -> {
                                StatusToastStrip(
                                    text = op.message,
                                    color = StatusSuccess,
                                    onDismiss = { viewModel.clearOperationBanner() }
                                )
                            }
                            is AsyncOperationState.Error -> {
                                StatusToastStrip(
                                    text = op.message,
                                    color = StatusDanger,
                                    onDismiss = { viewModel.clearOperationBanner() }
                                )
                            }
                            AsyncOperationState.Idle -> Unit
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            AnimatedContent(
                                targetState = state.currentRoute,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "route_transition",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 980.dp)
                            ) { route ->
                                when (route) {
                                    AppRoute.OVERVIEW -> OverviewScreen(
                                        state = state,
                                        settings = settings,
                                        history = history,
                                        onNavigate = viewModel::navigateTo,
                                        onStepTap = viewModel::navigateToWorkflowStep,
                                        onLoadSample = viewModel::loadSampleDataset,
                                        onOpenHistoryRecord = viewModel::loadAnalysisFromHistory
                                    )
                                    AppRoute.CUSTOMER_ANALYTICS -> CustomerAnalyticsScreen(
                                        state = state,
                                        settings = settings,
                                        onSelectAxes = viewModel::setScatterAxes,
                                        onInspectCustomer = viewModel::setInspectedCustomer,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.UPLOAD_DATASET -> UploadDatasetScreen(
                                        state = state,
                                        settings = settings,
                                        onFileSelected = viewModel::uploadDatasetFromUri,
                                        onLoadSample = viewModel::loadSampleDataset,
                                        onUpdateMapping = viewModel::updateColumnMapping,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.DATA_CLEANING -> DataCleaningScreen(
                                        state = state,
                                        onUpdateConfig = viewModel::updateCleaningConfig,
                                        onToggleFeature = viewModel::toggleFeatureSelection,
                                        onRunCleaning = viewModel::runDataCleaning,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.SEGMENTATION -> SegmentationScreen(
                                        state = state,
                                        settings = settings,
                                        onAnalysisNameChange = viewModel::setAnalysisName,
                                        onKChange = viewModel::setSelectedK,
                                        onRunElbow = viewModel::runElbowEvaluation,
                                        onRunSegmentation = { viewModel.runSegmentation(true) },
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.SEGMENT_INSIGHTS -> SegmentInsightsScreen(
                                        state = state,
                                        settings = settings,
                                        onSelectFilter = viewModel::setSegmentFilter,
                                        onSearchChange = viewModel::setCustomerSearch,
                                        onInspectCustomer = viewModel::setInspectedCustomer,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.MARKETING_INTELLIGENCE -> MarketingIntelligenceScreen(
                                        state = state,
                                        isLiveGeminiEnabled = viewModel.isLiveGeminiEnabled,
                                        onGenerateAiNarrative = viewModel::generateAiExecutiveSummary,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.REPORTS -> ReportsScreen(
                                        state = state,
                                        settings = settings,
                                        onShareCsv = viewModel::exportCsvAndShare,
                                        onSharePdf = viewModel::exportPdfAndShare,
                                        buildAssignmentsCsvBytes = viewModel::buildAssignmentsCsvBytes,
                                        buildSummaryCsvBytes = viewModel::buildSummaryCsvBytes,
                                        buildPdfBytes = viewModel::buildPdfBytes,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.ANALYSIS_HISTORY -> AnalysisHistoryScreen(
                                        history = history,
                                        onRestore = viewModel::loadAnalysisFromHistory,
                                        onDelete = viewModel::deleteHistoryRecord,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.SETTINGS -> SettingsScreen(
                                        state = state,
                                        settings = settings,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onPingRemote = viewModel::testRemoteBackendConnection,
                                        onClearAllData = viewModel::clearAllData
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isExpandedScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (!sidebarCollapsed) {
                        Surface(
                            modifier = Modifier
                                .width(248.dp)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            SidebarContent(
                                currentRoute = state.currentRoute,
                                onSelect = viewModel::navigateTo
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        mainScaffold()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(284.dp)
                        ) {
                            SidebarContent(
                                currentRoute = state.currentRoute,
                                onSelect = { route ->
                                    viewModel.navigateTo(route)
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    },
                    content = mainScaffold
                )
            }
        }
    }
}

@Composable
private fun SidebarContent(
    currentRoute: AppRoute,
    onSelect: (AppRoute) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            SegmentIQBrandMark(sizeDp = 36)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("SEGMENTIQ AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavy)
                Text("Analytics Suite", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(12.dp))

        AppRoute.entries.forEach { route ->
            val selected = route == currentRoute
            NavigationDrawerItem(
                label = {
                    Text(
                        route.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                icon = {
                    Icon(
                        imageVector = iconForRoute(route),
                        contentDescription = route.title
                    )
                },
                selected = selected,
                onClick = { onSelect(route) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = PrimaryNavy.copy(alpha = 0.1f),
                    selectedIconColor = PrimaryNavy,
                    selectedTextColor = PrimaryNavy,
                    unselectedContainerColor = Color.Transparent,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .testTag("nav_${route.name.lowercase(Locale.US)}")
            )
        }
    }
}

@Composable
private fun StatusToastStrip(
    text: String,
    color: Color,
    onDismiss: () -> Unit
) {
    Surface(
        color = color.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = color,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss message", tint = color, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NotificationsDialog(
    notes: List<com.example.model.AnalysisNotification>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (notes.isEmpty()) {
                Text("No notifications yet. Activity updates from uploads, cleaning, and clustering appear here.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    notes.take(8).forEach { n ->
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (n.isWarning) StatusDanger else PrimaryNavy)
                                Text(fmt.format(Date(n.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (notes.isNotEmpty()) {
                TextButton(onClick = onClear) { Text("Clear All") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CustomerDetailDialog(
    customer: CustomerClusterPoint,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(customer.customerId, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                StatusBadge("Cluster ${customer.clusterId + 1}", segmentColorCompose(customer.clusterId))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(customer.segmentName, style = MaterialTheme.typography.titleSmall, color = segmentColorCompose(customer.clusterId))
                Text(
                    "Centroid Distance: ${String.format(Locale.US, "%.3f", customer.distanceToCentroid)}  •  Silhouette Fit: ${String.format(Locale.US, "%.3f", customer.silhouetteValue)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                customer.rawAttributes.entries.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(v.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
