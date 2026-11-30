package com.qlic.mobile.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navOptions
import com.qlic.mobile.R
import com.qlic.mobile.core.localization.AppLanguage
import com.qlic.mobile.feature.account.AccountScreen
import com.qlic.mobile.feature.account.AccountUiState
import com.qlic.mobile.feature.account.AccountViewModel
import com.qlic.mobile.feature.alerts.presentation.AlertDetailScreen
import com.qlic.mobile.feature.alerts.presentation.AlertSettingsScreen
import com.qlic.mobile.feature.alerts.presentation.AlertsScreen
import com.qlic.mobile.feature.alerts.presentation.AlertsUiState
import com.qlic.mobile.feature.alerts.presentation.AlertsViewModel
import com.qlic.mobile.feature.alerts.domain.AlertState
import com.qlic.mobile.feature.auth.presentation.QlicLanguagePicker
import com.qlic.mobile.feature.dashboard.presentation.DashboardError
import com.qlic.mobile.feature.dashboard.presentation.DashboardScreen
import com.qlic.mobile.feature.dashboard.presentation.DashboardSection
import com.qlic.mobile.feature.dashboard.presentation.DashboardUiState
import com.qlic.mobile.feature.dashboard.presentation.DashboardViewModel
import com.qlic.mobile.feature.devices.presentation.DeviceRegistrationScreen
import com.qlic.mobile.feature.devices.presentation.DevicesScreen
import com.qlic.mobile.feature.devices.presentation.DevicesUiState
import com.qlic.mobile.feature.devices.presentation.DevicesViewModel
import com.qlic.mobile.feature.consumption.presentation.ConsumptionScreen
import com.qlic.mobile.feature.consumption.presentation.ConsumptionUiState
import com.qlic.mobile.feature.consumption.presentation.ConsumptionViewModel
import com.qlic.mobile.feature.sharing.presentation.SharingScreen
import com.qlic.mobile.feature.sharing.presentation.SharingUiState
import com.qlic.mobile.feature.sharing.presentation.SharingViewModel
import com.qlic.mobile.feature.reports.presentation.ReportsScreen
import com.qlic.mobile.feature.reports.presentation.ReportsViewModel
import com.qlic.mobile.feature.tanks.presentation.TanksScreen
import com.qlic.mobile.feature.tanks.presentation.TanksViewModel
import com.qlic.mobile.feature.subscriptions.presentation.SubscriptionScreen
import com.qlic.mobile.feature.support.presentation.SupportScreen
import com.qlic.mobile.feature.support.presentation.SupportUiState
import com.qlic.mobile.feature.support.presentation.SupportViewModel
import com.qlic.mobile.feature.subscriptions.presentation.SubscriptionUiState
import com.qlic.mobile.feature.subscriptions.presentation.SubscriptionViewModel

@Composable
fun QlicNavHost(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    dashboardViewModel: DashboardViewModel?,
    devicesViewModel: DevicesViewModel?,
    alertsViewModel: AlertsViewModel?,
    subscriptionViewModel: SubscriptionViewModel?,
    consumptionViewModel: ConsumptionViewModel?,
    supportViewModel: SupportViewModel?,
    sharingViewModel: SharingViewModel?,
    accountState: AccountUiState,
    onSignOut: () -> Unit,
    accountViewModel: AccountViewModel? = null,
    reportsViewModel: ReportsViewModel? = null,
    tanksViewModel: TanksViewModel? = null,
    canWrite: Boolean = true,
    isOwner: Boolean = true,
    requiresSignIn: Boolean = false,
    onSwitchAccount: (String?, String?) -> Unit = { _, _ -> },
) {
    val dashboardState = if (dashboardViewModel != null) {
        val state by dashboardViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        DashboardUiState(
            devices = DashboardSection(isLoading = false, error = DashboardError.Server),
            alerts = DashboardSection(isLoading = false, error = DashboardError.Server),
            subscription = DashboardSection(isLoading = false, error = DashboardError.Server),
        )
    }
    val devicesState = if (devicesViewModel != null) {
        val state by devicesViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        DevicesUiState()
    }
    val alertsState = if (alertsViewModel != null) {
        val state by alertsViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        AlertsUiState()
    }
    val subscriptionState = if (subscriptionViewModel != null) {
        val state by subscriptionViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        SubscriptionUiState()
    }

    val consumptionState = if (consumptionViewModel != null) {
        val state by consumptionViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        ConsumptionUiState()
    }
    val supportState = if (supportViewModel != null) {
        val state by supportViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        SupportUiState()
    }
    val sharingState = if (sharingViewModel != null) {
        val state by sharingViewModel.state.collectAsStateWithLifecycle()
        state
    } else {
        SharingUiState()
    }

    val navController = rememberNavController()
    val pointNames = (devicesState.waterPoints + supportState.waterPoints).associate { it.id to it.name }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedTab = when (currentRoute) {
        QlicDestination.AlertDetail.route, QlicDestination.AlertSettings.route -> QlicDestination.Alerts.route
        QlicDestination.ActivityHours.route -> QlicDestination.Reports.route
        QlicDestination.Devices.route, QlicDestination.DeviceRegistration.route,
        QlicDestination.Tanks.route, QlicDestination.Subscription.route -> QlicDestination.Business.route
        QlicDestination.Support.route, QlicDestination.Sharing.route,
        QlicDestination.Account.route -> QlicDestination.More.route
        else -> currentRoute
    }

    fun navigateTab(destination: QlicDestination) {
        navController.navigate(
            destination.route,
            navOptions {
                popUpTo(QlicDestination.Dashboard.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            },
        )
    }

    Scaffold(
        topBar = {
            Column {
                QlicAppHeader(
                    accountName = accountState.fullName,
                    openAlerts = alertsState.alerts.count { it.state == AlertState.Active },
                    onDashboard = { navigateTab(QlicDestination.Dashboard) },
                    onAlerts = { navigateTab(QlicDestination.Alerts) },
                    onAccount = { navController.navigate(QlicDestination.Account.route) { launchSingleTop = true } },
                )
                if (requiresSignIn) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(stringResource(R.string.sprint_legacy_session))
                            TextButton(onClick = onSignOut) { Text(stringResource(R.string.sprint_sign_in_again)) }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(
                    modifier = Modifier.height(70.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0),
                ) {
                    QlicDestination.primary.forEach { destination ->
                        NavigationBarItem(
                            selected = selectedTab == destination.route,
                            onClick = { navigateTab(destination) },
                            icon = {
                                Icon(
                                    painter = painterResource(requireNotNull(destination.iconRes)),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                            },
                            label = {
                                Text(
                                    stringResource(destination.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag("bottom-nav-${destination.route}"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = QlicDestination.Dashboard.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(QlicDestination.Dashboard.route) {
                LaunchedEffect(dashboardViewModel) { dashboardViewModel?.refreshOnReturn() }
                DashboardScreen(
                    state = dashboardState,
                    onRetryDevices = { dashboardViewModel?.retryDevices() },
                    onRetryAlerts = { dashboardViewModel?.retryAlerts() },
                    onRetrySubscription = { dashboardViewModel?.retrySubscription() },
                    modifier = Modifier.testTag("screen-dashboard"),
                    onSelectLocation = { dashboardViewModel?.selectLocation(it) },
                    onRetryTelemetry = { dashboardViewModel?.retryTelemetry() },
                )
            }
            composable(QlicDestination.Alerts.route) {
                AlertsScreen(
                    state = alertsState,
                    onRetry = { alertsViewModel?.retry() },
                    onFilterSelected = { alertsViewModel?.selectFilter(it) },
                    onAlertClick = { alertId ->
                        alertsViewModel?.openAlert(alertId)
                        navController.navigate(QlicDestination.AlertDetail.createRoute(alertId))
                    },
                    onSettingsClick = {
                        alertsViewModel?.loadSettings()
                        navController.navigate(QlicDestination.AlertSettings.route)
                    },
                    modifier = Modifier.testTag("screen-alerts"),
                    canWrite = canWrite,
                    pointNames = pointNames,
                )
            }
            composable(QlicDestination.Reports.route) {
                if (reportsViewModel != null) {
                    ReportsScreen(
                        viewModel = reportsViewModel,
                        onOpenActivityHours = { navController.navigate(QlicDestination.ActivityHours.route) },
                        modifier = Modifier.testTag("screen-reports"),
                    )
                } else {
                    Text(stringResource(R.string.nav_reports), Modifier.testTag("screen-reports"))
                }
            }
            composable(QlicDestination.ActivityHours.route) {
                ConsumptionScreen(
                    state = consumptionState,
                    onRetry = { consumptionViewModel?.retry() },
                    onOpeningChanged = { consumptionViewModel?.onOpeningChanged(it) },
                    onClosingChanged = { consumptionViewModel?.onClosingChanged(it) },
                    onDayToggled = { consumptionViewModel?.toggleDay(it) },
                    onSave = { consumptionViewModel?.saveSchedule() },
                    modifier = Modifier.testTag("screen-activity-hours"),
                    canWrite = canWrite,
                    onRetryReport = { consumptionViewModel?.retryReport() },
                )
            }
            composable(QlicDestination.Business.route) {
                BusinessScreen(
                    onDevicesClick = { navController.navigate(QlicDestination.Devices.route) },
                    onTanksClick = { navController.navigate(QlicDestination.Tanks.route) },
                    onSubscriptionClick = { navController.navigate(QlicDestination.Subscription.route) },
                )
            }
            composable(QlicDestination.More.route) {
                MoreScreen(
                    selectedLanguage = selectedLanguage,
                    onLanguageSelected = onLanguageSelected,
                    onSupportClick = { navController.navigate(QlicDestination.Support.route) },
                    onSharingClick = { navController.navigate(QlicDestination.Sharing.route) },
                    onAccountClick = { navController.navigate(QlicDestination.Account.route) },
                )
            }
            composable(QlicDestination.Devices.route) {
                DevicesScreen(
                    state = devicesState,
                    onRetry = { devicesViewModel?.retry() },
                    onRegisterClick = {
                        if (canWrite) navController.navigate(QlicDestination.DeviceRegistration.route)
                    },
                    onAssignClick = { deviceId, waterPointId ->
                        devicesViewModel?.assignWaterPoint(deviceId, waterPointId)
                    },
                    modifier = Modifier.testTag("screen-devices"),
                    canWrite = canWrite,
                    onSelectLocation = { devicesViewModel?.selectLocation(it) },
                    onRenameDevice = { deviceId, name -> devicesViewModel?.renameDevice(deviceId, name) },
                    onDeleteDevice = { deviceId -> devicesViewModel?.deleteDevice(deviceId) },
                    onCreateLocation = { devicesViewModel?.createLocation(it) },
                    onCreateWaterPoint = { locationId, name -> devicesViewModel?.createWaterPoint(locationId, name) },
                )
            }
            composable(QlicDestination.DeviceRegistration.route) {
                if (canWrite) {
                    DeviceRegistrationScreen(
                        state = devicesState,
                        onSubmit = { qr, serial, model -> devicesViewModel?.registerDevice(qr, serial, model) },
                        modifier = Modifier.testTag("screen-device-registration"),
                    )
                }
            }
            composable(QlicDestination.Tanks.route) {
                if (tanksViewModel != null) {
                    TanksScreen(
                        viewModel = tanksViewModel,
                        modifier = Modifier.testTag("screen-tanks"),
                        onOpenDevices = { navController.navigate(QlicDestination.Devices.route) },
                    )
                } else {
                    Text(stringResource(R.string.nav_tanks), Modifier.testTag("screen-tanks"))
                }
            }
            composable(QlicDestination.Support.route) {
                LaunchedEffect(supportViewModel) { supportViewModel?.loadTargets() }
                SupportScreen(
                    state = supportState,
                    devices = supportState.devices,
                    onRetry = {
                        supportViewModel?.retry()
                        supportViewModel?.loadTargets()
                    },
                    onDescriptionChanged = { supportViewModel?.onDescriptionChanged(it) },
                    onTargetSelected = { type, id -> supportViewModel?.onTargetSelected(type, id) },
                    onSubmit = { supportViewModel?.submit() },
                    modifier = Modifier.testTag("screen-support"),
                    canWrite = canWrite,
                    waterPoints = supportState.waterPoints,
                    alerts = alertsState.alerts,
                    onOpenIncident = { supportViewModel?.openIncident(it) },
                    onCloseIncident = { supportViewModel?.closeIncident() },
                    onRequestVisit = { date, from, to, notes -> supportViewModel?.requestVisit(date, from, to, notes) },
                    visitCovered = subscriptionState.plans.firstOrNull {
                        it.plan == subscriptionState.subscription?.currentPlan
                    }?.technicalVisitsIncluded,
                )
            }
            composable(QlicDestination.Sharing.route) {
                SharingScreen(
                    state = sharingState,
                    onRetry = { sharingViewModel?.retry() },
                    onEmailChanged = { sharingViewModel?.onEmailChanged(it) },
                    onPermissionChanged = { sharingViewModel?.onPermissionChanged(it) },
                    onInvite = { sharingViewModel?.invite() },
                    onAccept = { sharingViewModel?.accept(it) },
                    onRevoke = { sharingViewModel?.revoke(it) },
                    modifier = Modifier.testTag("screen-sharing"),
                    canManage = isOwner,
                    activeAccountId = accountState.accountId,
                    isSharedSession = !isOwner,
                    onSwitchAccount = onSwitchAccount,
                )
            }
            composable(QlicDestination.Account.route) {
                AccountScreen(accountState, onSignOut, viewModel = accountViewModel)
            }
            composable(
                route = QlicDestination.AlertDetail.route,
                arguments = listOf(navArgument("alertId") { type = NavType.StringType }),
            ) {
                AlertDetailScreen(
                    state = alertsState,
                    onBack = navController::navigateUp,
                    onAcknowledge = { alertsViewModel?.acknowledgeSelectedAlert(it) },
                    modifier = Modifier.testTag("screen-alert-detail"),
                    canWrite = canWrite,
                    pointNames = pointNames,
                )
            }
            composable(QlicDestination.AlertSettings.route) {
                if (canWrite) AlertSettingsScreen(
                    state = alertsState,
                    onBack = navController::navigateUp,
                    onSaveThreshold = { waterPoint, period, limit, baseline ->
                        alertsViewModel?.saveThreshold(waterPoint, period, limit, baseline)
                    },
                    onSavePreference = { window, urgency ->
                        alertsViewModel?.saveNotificationPreference(window, urgency)
                    },
                    onAddRecipient = { name, email, token, enabled ->
                        alertsViewModel?.addRecipient(name, email, token, enabled)
                    },
                    onToggleRecipient = { id, enabled -> alertsViewModel?.toggleRecipient(id, enabled) },
                    modifier = Modifier.testTag("screen-alert-settings"),
                )
            }
            composable(QlicDestination.Subscription.route) {
                SubscriptionScreen(
                    state = subscriptionState,
                    onRetry = { subscriptionViewModel?.retry() },
                    onStartTrial = { subscriptionViewModel?.startTrial() },
                    onPurchase = { subscriptionViewModel?.purchase(it) },
                    onChangePlan = { subscriptionViewModel?.changePlan(it) },
                    onCancel = { subscriptionViewModel?.cancel() },
                    modifier = Modifier.testTag("screen-subscription"),
                    canWrite = canWrite,
                )
            }
        }
    }
}

@Composable
private fun BusinessScreen(
    onDevicesClick: () -> Unit,
    onTanksClick: () -> Unit,
    onSubscriptionClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen-business")
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.business_title), style = MaterialTheme.typography.headlineMedium)
        NavigationTile(
            title = R.string.nav_devices,
            icon = R.drawable.ic_device_tile,
            onClick = onDevicesClick,
            modifier = Modifier.testTag("business-devices"),
        )
        NavigationTile(
            title = R.string.nav_tanks,
            icon = R.drawable.ic_tank_tile,
            onClick = onTanksClick,
            modifier = Modifier.testTag("business-tanks"),
            subtitle = R.string.tanks_body,
        )
        NavigationTile(
            title = R.string.subscription_title,
            icon = R.drawable.ic_billing_tile,
            onClick = onSubscriptionClick,
            modifier = Modifier.testTag("business-subscription"),
        )
    }
}

@Composable
private fun MoreScreen(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSupportClick: () -> Unit,
    onSharingClick: () -> Unit,
    onAccountClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen-more")
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.more_title), style = MaterialTheme.typography.headlineMedium)
        NavigationTile(R.string.nav_support, R.drawable.ic_support_tile, onSupportClick, subtitle = R.string.support_body)
        NavigationTile(
            R.string.sharing_title,
            R.drawable.ic_account_tile,
            onSharingClick,
            modifier = Modifier.testTag("more-sharing"),
        )
        NavigationTile(
            R.string.nav_account,
            R.drawable.ic_account_tile,
            onAccountClick,
            modifier = Modifier.testTag("more-account"),
            subtitle = R.string.account_body,
        )
        Text(stringResource(R.string.language_heading), style = MaterialTheme.typography.titleMedium)
        QlicLanguagePicker(selectedLanguage, onLanguageSelected)
    }
}

@Composable
private fun NavigationTile(
    title: Int,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: Int? = null,
) {
    OutlinedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                subtitle?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(
                painterResource(R.drawable.ic_chevron_tile),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
