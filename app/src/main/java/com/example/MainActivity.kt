package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.components.CosmicBackground
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.AlarmEditorScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MissionConfigScreen
import com.example.ui.screens.MissionSelectionScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepDashboardScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.missions.BarcodeScannerScreen
import com.example.ui.screens.missions.PhotoVerificationScreen
import com.example.ui.theme.KishanAlarmTheme
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as KishanAlarmApp
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory(app.container))
            KishanAlarmRoot(viewModel = viewModel)
        }
    }
}

private data class TopLevelNavItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun KishanAlarmRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val sleepSoundState by viewModel.sleepSoundState.collectAsStateWithLifecycle()
    val alarmDraft by viewModel.alarmDraft.collectAsStateWithLifecycle()
    val cloudMessage by viewModel.cloudMessage.collectAsStateWithLifecycle()
    val isCloudBusy by viewModel.isCloudBusy.collectAsStateWithLifecycle()

    val strings = stringsFor(settings.language)

    KishanAlarmTheme(
        themeMode = settings.themeMode,
        accentTheme = settings.accentTheme
    ) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDest = backStackEntry?.destination
            val ext = LocalExtendedColors.current

            val topLevelRoutes = listOf(
                TopLevelNavItem(AppRoute.Home, strings.navAlarms, Icons.Rounded.Alarm, "nav_home"),
                TopLevelNavItem(AppRoute.SleepDashboard, strings.navSleep, Icons.Rounded.Bedtime, "nav_sleep"),
                TopLevelNavItem(AppRoute.Premium, strings.navPro, Icons.Rounded.WorkspacePremium, "nav_pro"),
                TopLevelNavItem(AppRoute.Settings, strings.navSettings, Icons.Rounded.Settings, "nav_settings")
            )

            val showTopLevelNav = currentDest.isTopLevelDestination()

            fun navigateToTopLevel(route: AppRoute) {
                navController.navigate(route) {
                    popUpTo(AppRoute.Home) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            CosmicBackground {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (showTopLevelNav && useNavRail) {
                            NavigationRail(
                                containerColor = ext.glassSurface.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                Spacer(modifier = Modifier.weight(0.15f))
                                topLevelRoutes.forEach { item ->
                                    val selected = currentDest.matchesRoute(item.route)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTopLevel(item.route) },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ext.accentSecondary,
                                            selectedTextColor = ext.accentSecondary,
                                            indicatorColor = ext.accentPrimary.copy(alpha = 0.22f)
                                        ),
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = if (showTopLevelNav) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (showTopLevelNav && !useNavRail) {
                                    NavigationBar(
                                        containerColor = ext.glassSurface.copy(alpha = 0.92f),
                                        tonalElevation = 0.dp,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        topLevelRoutes.forEach { item ->
                                            val selected = currentDest.matchesRoute(item.route)
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { navigateToTopLevel(item.route) },
                                                icon = { Icon(item.icon, contentDescription = item.label) },
                                                label = { Text(item.label) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = ext.accentSecondary,
                                                    selectedTextColor = ext.accentSecondary,
                                                    indicatorColor = ext.accentPrimary.copy(alpha = 0.22f),
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.testTag(item.tag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = AppRoute.Splash
                                ) {
                                    composable<AppRoute.Splash> {
                                        SplashScreen(
                                            onboardingCompleted = settings.onboardingCompleted,
                                            onNavigateToOnboarding = {
                                                navController.navigate(AppRoute.Onboarding) {
                                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                                }
                                            },
                                            onNavigateToHome = {
                                                navController.navigate(AppRoute.Home) {
                                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable<AppRoute.Onboarding> {
                                        OnboardingScreen(
                                            onFinishOnboarding = {
                                                viewModel.completeOnboarding()
                                                navController.navigate(AppRoute.Home) {
                                                    popUpTo(AppRoute.Onboarding) { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable<AppRoute.Home> {
                                        HomeDashboardScreen(
                                            alarms = alarms,
                                            onAddAlarm = {
                                                viewModel.startNewAlarmDraft()
                                                navController.navigate(AppRoute.AddAlarm)
                                            },
                                            onEditAlarm = { alarmId ->
                                                viewModel.loadAlarmDraft(alarmId)
                                                navController.navigate(AppRoute.EditAlarm(alarmId))
                                            },
                                            onToggleAlarm = { alarm, enabled ->
                                                viewModel.toggleAlarm(alarm, enabled)
                                            },
                                            onDeleteAlarm = { alarm ->
                                                viewModel.deleteAlarm(alarm)
                                            },
                                            onTestAlarm = { alarm ->
                                                viewModel.triggerMissionPreview(context, alarm)
                                            }
                                        )
                                    }

                                    composable<AppRoute.AddAlarm> {
                                        AlarmEditorScreen(
                                            isEditMode = false,
                                            draft = alarmDraft,
                                            onUpdateDraft = viewModel::updateDraft,
                                            onOpenMissionSelection = {
                                                navController.navigate(AppRoute.MissionSelection)
                                            },
                                            onOpenMissionConfig = {
                                                navController.navigate(AppRoute.MissionConfig)
                                            },
                                            onSave = {
                                                viewModel.saveDraft {
                                                    navController.popBackStack()
                                                }
                                            },
                                            onDelete = { navController.popBackStack() },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.EditAlarm> { entry ->
                                        val route = entry.toRoute<AppRoute.EditAlarm>()
                                        LaunchedEffect(route.alarmId) {
                                            if (alarmDraft.id != route.alarmId) {
                                                viewModel.loadAlarmDraft(route.alarmId)
                                            }
                                        }
                                        AlarmEditorScreen(
                                            isEditMode = true,
                                            draft = alarmDraft,
                                            onUpdateDraft = viewModel::updateDraft,
                                            onOpenMissionSelection = {
                                                navController.navigate(AppRoute.MissionSelection)
                                            },
                                            onOpenMissionConfig = {
                                                navController.navigate(AppRoute.MissionConfig)
                                            },
                                            onSave = {
                                                viewModel.saveDraft {
                                                    navController.popBackStack()
                                                }
                                            },
                                            onDelete = {
                                                viewModel.deleteDraftAlarm {
                                                    navController.popBackStack()
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.MissionSelection> {
                                        MissionSelectionScreen(
                                            selectedMission = alarmDraft.missionType,
                                            isProUnlocked = settings.isProUnlocked,
                                            onSelectMission = { mission ->
                                                viewModel.updateDraft { it.copy(missionType = mission) }
                                                navController.navigate(AppRoute.MissionConfig) {
                                                    popUpTo(AppRoute.MissionSelection) { inclusive = true }
                                                }
                                            },
                                            onOpenPremium = {
                                                navigateToTopLevel(AppRoute.Premium)
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.MissionConfig> {
                                        MissionConfigScreen(
                                            draft = alarmDraft,
                                            onUpdateDraft = viewModel::updateDraft,
                                            onOpenBarcodeScannerSetup = {
                                                navController.navigate(AppRoute.BarcodeSetup)
                                            },
                                            onOpenPhotoCaptureSetup = {
                                                navController.navigate(AppRoute.PhotoSetup)
                                            },
                                            onDone = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.BarcodeSetup> {
                                        BarcodeScannerScreen(
                                            isSetupMode = true,
                                            onBarcodeCaptured = { value, format ->
                                                viewModel.updateDraft { draft ->
                                                    draft.copy(
                                                        missionConfig = draft.missionConfig.copy(
                                                            barcodeValue = value,
                                                            barcodeFormat = format
                                                        )
                                                    )
                                                }
                                                navController.popBackStack()
                                            },
                                            onMissionCompleted = {},
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.PhotoSetup> {
                                        PhotoVerificationScreen(
                                            isSetupMode = true,
                                            onReferenceCaptured = { path, signature, labels ->
                                                viewModel.updateDraft { draft ->
                                                    draft.copy(
                                                        missionConfig = draft.missionConfig.copy(
                                                            photoPath = path,
                                                            photoSignature = signature,
                                                            photoLabels = labels
                                                        )
                                                    )
                                                }
                                                navController.popBackStack()
                                            },
                                            onMissionCompleted = {},
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AppRoute.SleepDashboard> {
                                        SleepDashboardScreen(
                                            settings = settings,
                                            history = history,
                                            soundState = sleepSoundState,
                                            onUpdateSchedule = viewModel::updateSleepSchedule,
                                            onPlaySound = { sound, mins ->
                                                viewModel.playSleepSound(context, sound, mins)
                                            },
                                            onStopSound = {
                                                viewModel.stopSleepSound(context)
                                            },
                                            onClearHistory = viewModel::clearAlarmHistory,
                                            onOpenPremium = { navigateToTopLevel(AppRoute.Premium) }
                                        )
                                    }

                                    composable<AppRoute.Premium> {
                                        PremiumScreen(
                                            settings = settings,
                                            billingState = billingState,
                                            onSelectMonthly = { act ->
                                                viewModel.launchBilling(act, com.example.billing.BillingManager.PRODUCT_PRO_MONTHLY)
                                            },
                                            onSelectYearly = { act ->
                                                viewModel.launchBilling(act, com.example.billing.BillingManager.PRODUCT_PRO_YEARLY)
                                            },
                                            onRestorePurchases = viewModel::restorePurchases,
                                            onToggleDevProMode = viewModel::setProDevMode,
                                            onSelectAccentTheme = viewModel::setAccentTheme
                                        )
                                    }

                                    composable<AppRoute.Settings> {
                                        SettingsScreen(
                                            settings = settings,
                                            isCloudBusy = isCloudBusy,
                                            cloudMessage = cloudMessage,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetLanguage = viewModel::setLanguage,
                                            onSetDefaultVolume = viewModel::setDefaultVolume,
                                            onSetDefaultVibrate = viewModel::setDefaultVibrate,
                                            onSetDefaultDifficulty = viewModel::setDefaultDifficulty,
                                            onSetAnalyticsConsent = viewModel::setAnalyticsConsent,
                                            onSetCloudAutoSync = viewModel::setCloudAutoSync,
                                            onBackupToCloud = viewModel::backupToCloud,
                                            onRestoreFromCloud = viewModel::restoreFromCloud,
                                            onClearCloudMessage = viewModel::clearCloudMessage
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NavDestination?.isTopLevelDestination(): Boolean {
    if (this == null) return false
    return hasRoute<AppRoute.Home>() ||
        hasRoute<AppRoute.SleepDashboard>() ||
        hasRoute<AppRoute.Premium>() ||
        hasRoute<AppRoute.Settings>()
}

private fun NavDestination?.matchesRoute(route: AppRoute): Boolean {
    if (this == null) return false
    return when (route) {
        AppRoute.Home -> hasRoute<AppRoute.Home>()
        AppRoute.SleepDashboard -> hasRoute<AppRoute.SleepDashboard>()
        AppRoute.Premium -> hasRoute<AppRoute.Premium>()
        AppRoute.Settings -> hasRoute<AppRoute.Settings>()
        else -> false
    }
}
