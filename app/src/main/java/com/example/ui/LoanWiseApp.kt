package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppRoute
import com.example.ui.components.LoanWiseBrandMark
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApplicantFormScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ModelComparisonScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RiskAnalysisScreen
import com.example.ui.screens.SettingsAboutScreen
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.LoanWiseTheme
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.RiskHighCoral
import com.example.ui.theme.RiskLowGreen
import kotlinx.coroutines.launch
import java.util.Locale

private fun routeIcon(route: AppRoute): ImageVector = when (route) {
    AppRoute.DASHBOARD -> Icons.Outlined.Dashboard
    AppRoute.APPLICANT_INFO -> Icons.Outlined.PersonAddAlt
    AppRoute.RISK_ANALYSIS -> Icons.Outlined.Assessment
    AppRoute.MODEL_COMPARISON -> Icons.Outlined.Balance
    AppRoute.ANALYTICS -> Icons.Outlined.Analytics
    AppRoute.ASSESSMENT_HISTORY -> Icons.Outlined.History
    AppRoute.REPORTS -> Icons.Outlined.Description
    AppRoute.SETTINGS_ABOUT -> Icons.Outlined.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanWiseApp(viewModel: LoanWiseViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    LoanWiseTheme(darkTheme = settings.darkMode) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        var sidebarOpen by remember { mutableStateOf(true) }

        if (state.currentRoute != AppRoute.DASHBOARD) {
            BackHandler { viewModel.navigateTo(AppRoute.DASHBOARD) }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp

            val scaffold: @Composable () -> Unit = {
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
                                        if (isWide) sidebarOpen = !sidebarOpen
                                        else scope.launch { drawerState.open() }
                                    },
                                    modifier = Modifier.testTag("nav_menu_button")
                                ) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu")
                                }
                            },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LoanWiseBrandMark(sizeDp = 30)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            state.currentRoute.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "LoanWise AI  •  Educational Edition",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AccentTeal
                                        )
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        if (state.isTraining || state.isAnalyzing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AccentTeal)
                        }

                        state.errorMessage?.let { msg ->
                            BannerStrip(msg, RiskHighCoral) { viewModel.dismissBanner() }
                        }
                        state.statusMessage?.let { msg ->
                            BannerStrip(msg, RiskLowGreen) { viewModel.dismissBanner() }
                        }

                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            AnimatedContent(
                                targetState = state.currentRoute,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "loanwise_nav",
                                modifier = Modifier.fillMaxSize().widthIn(max = 960.dp)
                            ) { route ->
                                when (route) {
                                    AppRoute.DASHBOARD -> DashboardScreen(
                                        state = state,
                                        settings = settings,
                                        history = history,
                                        onNavigate = viewModel::navigateTo,
                                        onOpenHistory = viewModel::loadHistoryRecord
                                    )
                                    AppRoute.APPLICANT_INFO -> ApplicantFormScreen(
                                        state = state,
                                        settings = settings,
                                        onUpdateForm = viewModel::updateApplicantForm,
                                        onApplyPreset = viewModel::applyFictionalPreset,
                                        onSelectModel = viewModel::selectModel,
                                        onSubmit = viewModel::submitAssessment
                                    )
                                    AppRoute.RISK_ANALYSIS -> RiskAnalysisScreen(
                                        state = state,
                                        settings = settings,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.MODEL_COMPARISON -> ModelComparisonScreen(
                                        state = state,
                                        onRetrain = { viewModel.trainModels(showToast = true) }
                                    )
                                    AppRoute.ANALYTICS -> AnalyticsScreen(state = state)
                                    AppRoute.ASSESSMENT_HISTORY -> HistoryScreen(
                                        state = state,
                                        settings = settings,
                                        history = history,
                                        onSearchChange = viewModel::setHistorySearch,
                                        onFilterChange = viewModel::setHistoryRiskFilter,
                                        onOpenRecord = viewModel::loadHistoryRecord,
                                        onDeleteRecord = viewModel::deleteHistoryRecord,
                                        onNavigate = viewModel::navigateTo
                                    )
                                    AppRoute.REPORTS -> ReportsScreen(
                                        state = state,
                                        history = history,
                                        historyCsvBytes = viewModel::historyCsvBytes,
                                        modelsCsvBytes = viewModel::modelsCsvBytes,
                                        pdfBytes = viewModel::pdfReportBytes,
                                        onShareCsv = viewModel::shareHistoryCsv,
                                        onSharePdf = viewModel::sharePdfReport
                                    )
                                    AppRoute.SETTINGS_ABOUT -> SettingsAboutScreen(
                                        state = state,
                                        settings = settings,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onPingBackend = viewModel::pingBackend,
                                        onClearHistory = viewModel::clearAllHistory
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (sidebarOpen) {
                        Surface(modifier = Modifier.width(248.dp).fillMaxHeight(), color = MaterialTheme.colorScheme.surface) {
                            LoanWiseSidebar(state.currentRoute, viewModel::navigateTo)
                        }
                        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
                    }
                    Box(modifier = Modifier.weight(1f)) { scaffold() }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(280.dp)
                        ) {
                            LoanWiseSidebar(state.currentRoute) { route ->
                                viewModel.navigateTo(route)
                                scope.launch { drawerState.close() }
                            }
                        }
                    },
                    content = scaffold
                )
            }
        }
    }
}

@Composable
private fun LoanWiseSidebar(current: AppRoute, onSelect: (AppRoute) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            LoanWiseBrandMark(sizeDp = 34)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("LOANWISE AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavy)
                Text("Risk Analysis Suite", style = MaterialTheme.typography.labelSmall, color = AccentTeal)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(10.dp))

        AppRoute.entries.forEach { route ->
            val selected = route == current
            NavigationDrawerItem(
                label = { Text(route.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                icon = { Icon(routeIcon(route), contentDescription = route.title) },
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
                modifier = Modifier.padding(vertical = 2.dp).testTag("nav_${route.name.lowercase(Locale.US)}")
            )
        }
    }
}

@Composable
private fun BannerStrip(text: String, color: Color, onDismiss: () -> Unit) {
    Surface(color = color.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = color, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss message", tint = color, modifier = Modifier.size(18.dp))
            }
        }
    }
}
