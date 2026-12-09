package com.ghostteam.findetect.core.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.core.designsystem.theme.FinTheme
import com.ghostteam.findetect.core.designsystem.theme.FinDimens
import com.ghostteam.findetect.core.designsystem.component.FinAlertDialog
import com.ghostteam.findetect.core.designsystem.component.FinSnackbarHost
import com.ghostteam.findetect.R
import com.ghostteam.findetect.data.session.SyncNotice
import com.ghostteam.findetect.domain.model.SessionState
import com.ghostteam.findetect.domain.model.OnboardingStep
import com.ghostteam.findetect.feature.session.LogoutPrompt
import com.ghostteam.findetect.feature.session.UserSessionViewModel
import com.ghostteam.findetect.core.util.Period
import com.ghostteam.findetect.feature.accounts.AccountsRoute
import com.ghostteam.findetect.feature.analytics.AnalyticsRoute
import com.ghostteam.findetect.feature.analytics.CategoryDetailRoute
import com.ghostteam.findetect.feature.expenses.ExpensesRoute
import com.ghostteam.findetect.feature.home.HomeRoute
import com.ghostteam.findetect.feature.forecast.*
import com.ghostteam.findetect.feature.incomes.IncomeRoute
import com.ghostteam.findetect.feature.settings.IncomeScheduleRoute
import com.ghostteam.findetect.feature.onboarding.OnboardingPinScreen
import com.ghostteam.findetect.feature.profile.ProfileRoute
import com.ghostteam.findetect.feature.password.ChangePasswordRoute
import com.ghostteam.findetect.feature.streak.StreakRoute
import com.ghostteam.findetect.feature.achievements.AchievementsRoute
import com.ghostteam.findetect.feature.settings.AppearanceSettingsScreen
import com.ghostteam.findetect.feature.settings.CategorySettingsScreen
import com.ghostteam.findetect.feature.settings.CurrencySettingsScreen
import com.ghostteam.findetect.feature.settings.GamificationSettingsScreen
import com.ghostteam.findetect.feature.settings.RemindersSettingsScreen
import com.ghostteam.findetect.feature.settings.SecuritySettingsScreen
import com.ghostteam.findetect.feature.settings.SettingsScreen
import com.ghostteam.findetect.feature.settings.SettingsViewModel
import com.ghostteam.findetect.feature.transaction.AddTransactionMode
import com.ghostteam.findetect.feature.transaction.AddTransactionRoute
import com.ghostteam.findetect.feature.transaction.EditTransactionRoute
import com.ghostteam.findetect.feature.transaction.EditTransactionViewModel
import com.ghostteam.findetect.feature.transaction.FinancePeriodViewModel
import com.ghostteam.findetect.feature.transaction.MonthRangePeriodSheet
import java.util.UUID
import com.ghostteam.findetect.feature.onboarding.PinOfferDialog

/** Нижняя навигация показывается только на четырёх главных вкладках */
private val mainRoutes = setOf(
    Destination.Home.route,
    Destination.Expenses.route,
    Destination.Incomes.route,
    Destination.Accounts.route,
)

@Composable
internal fun AppNavHost(
    session: SessionState.Active,
    sessionModel: UserSessionViewModel,
    homeRequest: Int = 0,
    onExit: () -> Unit = {},
    launcherRequest: LauncherActionRequest? = null,
    onLauncherRequestHandled: (String) -> Unit = {},
) {
    val sessionUi by sessionModel.state.collectAsStateWithLifecycle()
    val forecastModel: ForecastViewModel = hiltViewModel()
    val forecast by forecastModel.state.collectAsStateWithLifecycle()
    val start = remember(session.identity) {
        when (session.onboarding) {
            OnboardingStep.INCOME -> Destination.Onboarding.route
            OnboardingStep.PIN_OFFER, OnboardingStep.PIN_FIRST -> Destination.PinOffer.route
            OnboardingStep.PIN, OnboardingStep.OPTIONAL_PIN -> Destination.OnboardingPin.route
            OnboardingStep.DONE -> Destination.Home.route
        }
    }
    val editTransactionViewModel: EditTransactionViewModel = hiltViewModel()
    val editingTransactionId = if (launcherRequest != null) {
        editTransactionViewModel.state.collectAsStateWithLifecycle().value.transactionId
    } else null
    val transactionSnackbar = remember { SnackbarHostState() }
    val syncNotice by sessionModel.syncNotice.collectAsStateWithLifecycle()
    val syncUnavailable = stringResource(R.string.sync_temporarily_unavailable)
    val syncRecovered = stringResource(R.string.sync_connection_restored)

    LaunchedEffect(syncNotice) {
        when (syncNotice) {
            SyncNotice.NONE -> Unit
            SyncNotice.UNAVAILABLE -> transactionSnackbar.showSnackbar(syncUnavailable, withDismissAction = true)
            SyncNotice.RECOVERED -> {
                transactionSnackbar.showSnackbar(syncRecovered, withDismissAction = true, duration = SnackbarDuration.Short)
                sessionModel.acknowledgeSyncRecovery()
            }
        }
    }

    val financePeriodViewModel: FinancePeriodViewModel = hiltViewModel()
    val financePeriod by financePeriodViewModel.state.collectAsStateWithLifecycle()
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    var sheetMode by rememberSaveable { mutableStateOf<String?>(null) }
    var transactionSessionId by rememberSaveable { mutableStateOf("") }
    var handledHomeRequest by rememberSaveable { mutableIntStateOf(0) }

    val openTransaction: (AddTransactionMode) -> Unit = { mode ->
        transactionSessionId = UUID.randomUUID().toString()
        sheetMode = mode.name
    }

    val currentRoute = entry?.destination?.route
    val showBottomBar = currentRoute in mainRoutes

    fun selectTab(route: String) {
        // A warm shortcut can arrive while a detail screen is covering its tab.
        while (controller.currentDestination?.route !in mainRoutes && controller.previousBackStackEntry != null) {
            if (!controller.popBackStack()) break
        }
        if (controller.currentDestination?.route == route) return
        controller.navigate(route) {
            popUpTo(Destination.Home.route) { saveState = true }
            launchSingleTop = true
            // Home is the stack root. Restoring its saved stack can reopen the tab we just left.
            restoreState = route != Destination.Home.route
        }
    }

    val back: () -> Unit = { controller.popBackStack() }
    val open: (Destination) -> Unit = {
        controller.navigate(it.route) {
            launchSingleTop = true
        }
    }
    val launcherTransactionMode = when (launcherRequest?.action) {
        LauncherAction.ADD_EXPENSE -> AddTransactionMode.Expense
        LauncherAction.ADD_INCOME -> AddTransactionMode.Income
        LauncherAction.ADD_ACCOUNT, null -> null
    }
    // Keep an existing draft while opening another form from the launcher.
    val readyLauncherRequest = launcherRequest?.takeIf {
        session.onboarding == OnboardingStep.DONE && currentRoute != null &&
                (sheetMode == null || sheetMode == launcherTransactionMode?.name) && editingTransactionId == null &&
                sessionUi.logoutPrompt == null
    }
    LaunchedEffect(readyLauncherRequest, currentRoute, sheetMode) {
        val request = readyLauncherRequest ?: return@LaunchedEffect
        if (sheetMode != null) {
            onLauncherRequestHandled(request.id)
            return@LaunchedEffect
        }
        financePeriodViewModel.dismiss()
        if (currentRoute != request.action.destination.route) {
            selectTab(request.action.destination.route)
            return@LaunchedEffect
        }
        if (launcherTransactionMode != null) {
            openTransaction(launcherTransactionMode)
            onLauncherRequestHandled(request.id)
        }
    }
    val accountCreationRequestId by rememberUpdatedState(readyLauncherRequest?.takeIf {
        it.action == LauncherAction.ADD_ACCOUNT && currentRoute == Destination.Accounts.route
    }?.id)

    fun advance(step: OnboardingStep, destination: Destination) {
        sessionModel.advance(step) {
            controller.navigate(destination.route) {
                popUpTo(controller.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val openSettings = { open(Destination.Settings) }

    /** Иконка графика в шапке: тип по умолчанию зависит от вкладки-источника. */
    val openAnalytics: (Boolean) -> Unit = { income ->
        controller.navigate(
            Destination.Analytics.createRoute(income, financePeriod.selected),
        ) {
            launchSingleTop = true
        }
    }

    val openAnalyticsCategory: (Boolean, String, Period) -> Unit =
        { income, categoryId, period ->
            controller.navigate(
                Destination.CategoryDetail.createRoute(income, categoryId, period),
            ) {
                launchSingleTop = true
            }
        }

    val openIncomeMonth: (Period) -> Unit = { period ->
        controller.navigate(Destination.IncomeMonth.createRoute(period)) {
            launchSingleTop = true
        }
    }

    LaunchedEffect(homeRequest, session.onboarding) {
        if (
            session.onboarding == OnboardingStep.DONE &&
            homeRequest > 0 &&
            homeRequest != handledHomeRequest
        ) {
            sheetMode = null
            financePeriodViewModel.dismiss()
            editTransactionViewModel.dismiss()
            controller.navigate(Destination.Home.route) {
                popUpTo(controller.graph.id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
            handledHomeRequest = homeRequest
        }
    }

    Scaffold(
        containerColor = FinTheme.colors.paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            FinSnackbarHost(transactionSnackbar, Modifier.padding(horizontal = FinDimens.screenPadding))
        },
        bottomBar = {
            if (showBottomBar) {
                BottomBar(currentRoute, ::selectTab)
            }
        },
    ) { padding ->
        NavHost(controller, start, Modifier.padding(padding)) {
            composable(Destination.ChangePassword.route) { ChangePasswordRoute(onBack = back) }
            composable(Destination.Onboarding.route) {
                IncomeScheduleRoute(
                    onboarding = true,
                    advancing = sessionUi.working,
                    onBack = onExit,
                    onSaved = { advance(OnboardingStep.DONE, Destination.Home) },
                )
            }

            composable(Destination.PinOffer.route) {
                // PIN_FIRST — сразу после регистрации: «Позже» ведёт к настройке дохода, а не на главную.
                val registration = session.onboarding == OnboardingStep.PIN_FIRST
                PinOfferDialog(
                    onLater = {
                        if (registration) advance(OnboardingStep.INCOME, Destination.Onboarding)
                        else advance(OnboardingStep.DONE, Destination.Home)
                    },
                    onEnable = {
                        if (registration) {
                            controller.navigate(Destination.OnboardingPin.route) {
                                popUpTo(controller.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        } else {
                            advance(OnboardingStep.OPTIONAL_PIN, Destination.OnboardingPin)
                        }
                    },
                )
            }

            composable(Destination.OnboardingPin.route) {
                OnboardingPinScreen(
                    onBack = {
                        if (session.onboarding == OnboardingStep.OPTIONAL_PIN) {
                            advance(OnboardingStep.DONE, Destination.Home)
                        } else {
                            onExit()
                        }
                    },
                    onDone = {
                        if (session.onboarding == OnboardingStep.PIN_FIRST) {
                            advance(OnboardingStep.INCOME, Destination.Onboarding)
                        } else {
                            advance(OnboardingStep.DONE, Destination.Home)
                        }
                    },
                )
            }

            composable(Destination.Home.route) {
                HomeRoute(
                    userName = session.user.name,
                    forecast = forecast,
                    onOpenForecast = { open(Destination.Forecast) },
                    onRetryForecast = forecastModel::retry,
                    onRefresh = forecastModel::refresh,
                    onAddTransaction = {
                        openTransaction(AddTransactionMode.Switchable)
                    },
                    onOpenProfile = {
                        open(Destination.Profile)
                    },
                    onOpenStreak = {
                        open(Destination.Streak)
                    },
                    onOpenAchievements = {
                        open(Destination.Achievements)
                    },
                    onOpenSettings = openSettings,
                    onOpenAnalytics = {
                        openAnalytics(false)
                    },
                )
            }

            composable(Destination.Streak.route) {
                StreakRoute(onBack = back)
            }

            composable(Destination.Achievements.route) {
                AchievementsRoute(onBack = back)
            }

            composable(Destination.Expenses.route) {
                ExpensesRoute(
                    period = financePeriod.selected,
                    onOpenPeriod = financePeriodViewModel::open,
                    onAddTransaction = {
                        openTransaction(AddTransactionMode.Expense)
                    },
                    onEditTransaction = editTransactionViewModel::open,
                    onOpenSettings = openSettings,
                    onOpenAnalytics = {
                        openAnalytics(false)
                    },
                )
            }

            composable(Destination.Incomes.route) {
                IncomeRoute(
                    periodSelection = financePeriodViewModel.incomeSelection,
                    onApplyPeriod = financePeriodViewModel::applyIncome,
                    onAddTransaction = {
                        openTransaction(AddTransactionMode.Income)
                    },
                    onEditTransaction = editTransactionViewModel::open,
                    onOpenSettings = openSettings,
                    onOpenAnalytics = {
                        openAnalytics(true)
                    },
                )
            }

            composable(Destination.Accounts.route) {
                AccountsRoute(
                    creationRequestId = accountCreationRequestId,
                    onCreationRequestHandled = onLauncherRequestHandled,
                    onOpenSettings = openSettings,
                    onOpenAnalytics = {
                        openAnalytics(false)
                    },
                )
            }

            composable(Destination.Forecast.route) {
                ForecastScreen(forecast, back, forecastModel::retry, { open(Destination.SettingsIncome) },
                    { open(Destination.Accounts) }, forecastModel::save)
            }

            composable(
                Destination.Analytics.route,
                arguments = listOf(
                    navArgument(Destination.Analytics.ARG_TYPE) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.Analytics.ARG_START) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.Analytics.ARG_END) {
                        type = NavType.StringType
                    },
                ),
            ) {
                AnalyticsRoute(
                    onBack = back,
                    onOpenCategory = openAnalyticsCategory,
                    onOpenMonth = openIncomeMonth,
                    onEditTransaction = editTransactionViewModel::open,
                )
            }

            composable(
                Destination.CategoryDetail.route,
                arguments = listOf(
                    navArgument(Destination.CategoryDetail.ARG_TYPE) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.CategoryDetail.ARG_CATEGORY_ID) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.CategoryDetail.ARG_START) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.CategoryDetail.ARG_END) {
                        type = NavType.StringType
                    },
                ),
            ) {
                CategoryDetailRoute(
                    onBack = back,
                    onEditTransaction = editTransactionViewModel::open,
                )
            }

            composable(
                Destination.IncomeMonth.route,
                arguments = listOf(
                    navArgument(Destination.IncomeMonth.ARG_START) {
                        type = NavType.StringType
                    },
                    navArgument(Destination.IncomeMonth.ARG_END) {
                        type = NavType.StringType
                    },
                    navArgument("type") {
                        type = NavType.StringType
                        defaultValue = "income"
                    },
                    navArgument("monthDetail") {
                        type = NavType.BoolType
                        defaultValue = true
                    },
                ),
            ) {
                AnalyticsRoute(
                    onBack = back,
                    onOpenCategory = openAnalyticsCategory,
                    onOpenMonth = openIncomeMonth,
                    onEditTransaction = editTransactionViewModel::open,
                )
            }

            composable(Destination.Profile.route) {
                val settingsViewModel: SettingsViewModel = hiltViewModel()
                val settings by settingsViewModel.state.collectAsStateWithLifecycle()

                ProfileRoute(
                    onChangePassword = { open(Destination.ChangePassword) },
                    gameElementsEnabled = settings.settings?.gameElementsEnabled == true,
                    onBack = back,
                    onLogout = {
                        sessionModel.requestLogout()
                    },
                    logoutWorking = sessionUi.working,
                )
            }

            composable(Destination.Settings.route) {
                SettingsScreen(
                    onBack = back,
                    onOpenIncome = { open(Destination.SettingsIncome) },
                    onOpenAppearance = {
                        open(Destination.SettingsAppearance)
                    },
                    onOpenCurrency = {
                        open(Destination.SettingsCurrency)
                    },
                    onOpenCategories = {
                        open(Destination.SettingsCategories)
                    },
                    onOpenSecurity = {
                        open(Destination.SettingsSecurity)
                    },
                    onOpenReminders = {
                        open(Destination.SettingsReminders)
                    },
                    onOpenGamification = {
                        open(Destination.SettingsGamification)
                    },
                )
            }

            composable(Destination.SettingsIncome.route) {
                IncomeScheduleRoute(onBack = back, onSaved = back)
            }

            composable(Destination.SettingsAppearance.route) {
                val model: SettingsViewModel = hiltViewModel()
                val state by model.state.collectAsStateWithLifecycle()
                AppearanceSettingsScreen(
                    onBack = back,
                    onReadabilityChange = model::setEnhancedReadability,
                    saving = state.saving,
                    writeError = state.writeError,
                )
            }

            composable(Destination.SettingsCurrency.route) {
                CurrencySettingsScreen(onBack = back)
            }

            composable(Destination.SettingsCategories.route) {
                CategorySettingsScreen(onBack = back)
            }

            composable(Destination.SettingsSecurity.route) {
                SecuritySettingsScreen(onBack = back)
            }

            composable(Destination.SettingsReminders.route) {
                RemindersSettingsScreen(onBack = back)
            }

            composable(Destination.SettingsGamification.route) {
                GamificationSettingsScreen(onBack = back)
            }
        }
    }

    sheetMode?.let { mode ->
        AddTransactionRoute(
            transactionSessionId.ifEmpty { mode },
            AddTransactionMode.valueOf(mode),
            onDismiss = {
                sheetMode = null
            },
        )
    }

    if (financePeriod.open) {
        MonthRangePeriodSheet(financePeriodViewModel.selection)
    }

    EditTransactionRoute(editTransactionViewModel, transactionSnackbar)

    val sessionError = stringResource(R.string.session_action_error)
    LaunchedEffect(sessionUi.error) {
        if (sessionUi.error) {
            transactionSnackbar.showSnackbar(sessionError)
        }
    }

    sessionUi.logoutPrompt?.let { prompt ->
        val unsynced = prompt == LogoutPrompt.UNSYNCED
        FinAlertDialog(
            title = stringResource(if (unsynced) R.string.session_logout_title else R.string.session_logout_confirm_title),
            text = stringResource(if (unsynced) R.string.session_logout_pending else R.string.session_logout_confirm_text),
            dismissText = stringResource(R.string.session_stay),
            confirmText = stringResource(R.string.ui_sign_out),
            onDismiss = sessionModel::dismissLogout,
            onConfirm = { sessionModel.logout(confirmed = unsynced) },
        )
    }
}
