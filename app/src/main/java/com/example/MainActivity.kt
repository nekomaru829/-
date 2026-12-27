package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.HealthConnectRepository
import com.example.data.configureAppCheck
import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.LeftBottomMode
import com.example.ui.DashboardScreen
import com.example.ui.theme.AppTheme
import com.example.viewmodel.DashboardViewModel
import com.example.widget.WidgetSnapshotStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            val vm: DashboardViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val themeMode = AppThemeMode.fromKey(uiState.widgetConfig.themeMode)
            val themePalette = AppThemePalette.fromKey(uiState.widgetConfig.themePalette)
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            AppTheme(
                darkTheme = isDark,
                dynamicColor = themePalette == AppThemePalette.DYNAMIC,
                palette = themePalette
            ) {
                val lifecycleOwner = LocalLifecycleOwner.current

                val authResolutionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    vm.onAuthorizationIntentResult(this@MainActivity, result.data)
                }

                val activityPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    vm.onActivityPermissionChanged(granted)
                }

                val healthConnectLauncher = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    rememberLauncherForActivityResult(
                        contract = PermissionController.createRequestPermissionResultContract()
                    ) { granted ->
                        vm.onHealthConnectPermissionsResult(granted)
                    }
                } else {
                    null
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            vm.refreshHealthConnect()
                            vm.refreshScreenTime()
                            vm.refreshStaleDataIfNeeded()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(Unit) {
                    val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACTIVITY_RECOGNITION
                        ) == PackageManager.PERMISSION_GRANTED
                    } else {
                        true
                    }
                    vm.onActivityPermissionChanged(granted)
                    vm.refreshHealthConnect()
                    when (intent?.getStringExtra(WidgetSnapshotStore.EXTRA_OPEN_TARGET)) {
                        WidgetSnapshotStore.TARGET_TIMELINE -> vm.selectLeftBottomMode(LeftBottomMode.TIMELINE)
                        WidgetSnapshotStore.TARGET_TIMETABLE -> vm.selectLeftBottomMode(LeftBottomMode.TIMETABLE)
                        WidgetSnapshotStore.TARGET_TASKS -> vm.selectLeftBottomMode(LeftBottomMode.TASKS)
                    }
                }

                LaunchedEffect(Unit) {
                    vm.pendingAuthResolution.collect { intentSender ->
                        authResolutionLauncher.launch(
                            IntentSenderRequest.Builder(intentSender).build()
                        )
                    }
                }

                DashboardScreen(
                    uiState = uiState,
                    onCycleLeftBottomMode = vm::cycleLeftBottomMode,
                    onSelectLeftBottomMode = vm::selectLeftBottomMode,
                    onShowDock = vm::showDock,
                    onHideDock = vm::hideDock,
                    onSelectDockPanel = vm::selectDockPanel,
                    onSelectCity = vm::selectCity,
                    onSearchCities = vm::searchCities,
                    onSelectRssFeed = vm::selectRssFeed,
                    onOpenArticle = vm::openArticle,
                    onCloseArticle = vm::closeArticle,
                    onNextArticle = vm::cycleNewsArticle,
                    onSelectArticleIndex = vm::selectNewsArticleIndex,
                    onRefreshNews = vm::refreshNews,
                    onSignInGoogle = { vm.signInWithGoogle(this@MainActivity) },
                    onAuthorizeCalendarDirectly = { vm.authorizeCalendarDirectly(this@MainActivity) },
                    onSignOutGoogle = vm::signOutGoogle,
                    onSyncCalendar = {
                        vm.syncCalendarOrSilentRefresh(this@MainActivity)
                    },
                    onSaveWorkerUrl = vm::saveWorkerUrl,
                    onSaveWebClientId = vm::saveWebClientIdOverride,
                    onUpdateWidgetConfig = vm::updateWidgetConfig,
                    onToggleTask = vm::toggleTaskCompleted,
                    onAddTask = { title, taskListId, listName, dueIsoDate, dueTimeLabel ->
                        vm.addTask(
                            title = title,
                            taskListId = taskListId,
                            listName = listName,
                            dueIsoDate = dueIsoDate,
                            dueTimeLabel = dueTimeLabel
                        )
                    },
                    onEditEvent = vm::editScheduleEvent,
                    onRequestActivityPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        } else {
                            vm.onActivityPermissionChanged(true)
                        }
                    },
                    onConnectHealthConnect = {
                        healthConnectLauncher?.launch(HealthConnectRepository.REQUIRED_PERMISSIONS)
                    },
                    onRefreshHealthConnect = vm::refreshHealthConnect,
                    onOpenHealthConnectSettings = {
                        vm.healthConnectRepo.openSettings(this@MainActivity)
                    },
                    onInstallHealthConnect = {
                        vm.healthConnectRepo.openInstallOrUpdatePage(this@MainActivity)
                    },
                    onUpdateActivityGoals = vm::saveActivityGoals,
                    onRefreshAll = vm::refreshAll,
                    onGenerateAiHabit = vm::generateAiHabit,
                    onStartPresetRoutine = vm::startPresetRoutine,
                    onAdvanceHabitStep = vm::advanceHabitStep,
                    onExitHabitSession = vm::exitHabitSession,
                    onRestartHabitRoutine = vm::restartHabitRoutine,
                    onClearHabitAiError = vm::clearHabitAiError,
                    onSaveHabitConfig = vm::saveHabitConfig,
                    onSuggestHabitStep = vm::suggestHabitStepFromText,
                    onToggleTodayGoal = vm::toggleTodayGoal,
                    onAddTodayGoal = vm::addTodayGoal,
                    onRemoveTodayGoal = vm::removeTodayGoal,
                    onArrangeTodayGoals = vm::arrangeTodayGoals,
                    onUpdateReflectionDraft = vm::updateReflectionDraft,
                    onGenerateReflection = vm::generateDailyReflection,
                    onMarkReflectionExportedToKeep = vm::markReflectionExportedToKeep,
                    onDismissReflectionForTonight = vm::dismissReflectionForTonight,
                    onReopenReflectionForTonight = vm::reopenReflectionForTonight
                )
            }
        }
    }
}
