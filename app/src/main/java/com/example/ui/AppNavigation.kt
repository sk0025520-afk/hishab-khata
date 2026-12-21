package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.model.LedgerEntry
import com.example.data.model.UiState
import com.example.data.repository.LedgerRepository
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.LedgerViewModel
import com.example.util.BengaliFormat
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class AppTab(
    val labelBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("হিসাব", Icons.Rounded.Home, Icons.Outlined.Home),
    REPORTS("রিপোর্ট", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    SETTINGS("সেটিংস", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedLedgerShell(
                userId = user.uid,
                displayName = user.displayName,
                email = user.email,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedLedgerShell(
    userId: String,
    displayName: String?,
    email: String?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            addInitializer(LedgerViewModel::class) {
                LedgerViewModel(
                    userId = userId,
                    repository = LedgerRepository(context.applicationContext)
                )
            }
        }
    )

    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val summary by viewModel.summaryState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<LedgerEntry?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == AppTab.HOME) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingEntry = null
                            editorVisible = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "নতুন হিসাব যোগ করুন"
                            )
                        },
                        text = { Text("নতুন হিসাব") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        modifier = Modifier.testTag("add_transaction_fab")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelBn
                                    )
                                },
                                label = { Text(tab.labelBn) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = currentTab,
                        modifier = Modifier.widthIn(max = 720.dp),
                        label = "tabCrossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                transactionsState = transactionsState,
                                filteredEntries = filteredEntries,
                                summary = summary,
                                preferences = preferences,
                                filterState = filterState,
                                userName = displayName,
                                onDateRangeSelected = viewModel::setDateRange,
                                onSpecificDateSelected = viewModel::selectSpecificDate,
                                onSearchQueryChanged = viewModel::setSearchQuery,
                                onTypeFilterChanged = viewModel::setTypeFilter,
                                onEntryClick = { entry ->
                                    editingEntry = entry
                                    editorVisible = true
                                }
                            )

                            AppTab.REPORTS -> ReportsScreen(
                                transactionsState = transactionsState,
                                reportsState = reportsState,
                                preferences = preferences,
                                computeBreakdown = viewModel::computeCategoryBreakdown,
                                computeTrend = viewModel::computeLast7DaysTrend,
                                onShiftMonth = viewModel::shiftReportMonth,
                                onBreakdownTypeChanged = viewModel::setReportBreakdownType,
                                onExportMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                displayName = displayName,
                                email = email,
                                preferences = preferences,
                                allEntries = (transactionsState as? UiState.Success)?.data ?: emptyList(),
                                isSaving = isSaving,
                                shareTextProvider = {
                                    val entries = (transactionsState as? UiState.Success)?.data ?: emptyList()
                                    val (y, m) = BengaliFormat.currentYearMonth()
                                    viewModel.buildShareSummaryText(
                                        entries = entries,
                                        year = y,
                                        monthZeroBased = m,
                                        useBengali = preferences.useBengaliDigits
                                    )
                                },
                                onSavePreferences = viewModel::savePreferences,
                                onExportMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onSignOutClick = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (editorVisible) {
        TransactionEditorSheet(
            editingEntry = editingEntry,
            isSaving = isSaving,
            useBengaliDigits = preferences.useBengaliDigits,
            onDismiss = {
                editorVisible = false
                editingEntry = null
            },
            onSave = { existingId, title, amount, type, category, paymentMethod, note, dateMillis ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    dateEpochMillis = dateMillis,
                    onComplete = {
                        editorVisible = false
                        editingEntry = null
                    }
                )
            },
            onDelete = { txId ->
                viewModel.deleteTransaction(
                    transactionId = txId,
                    onComplete = {
                        editorVisible = false
                        editingEntry = null
                    }
                )
            }
        )
    }
}
