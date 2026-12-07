package com.ghostteam.findetect

import android.os.Bundle
import android.content.Intent
import android.content.Context
import com.ghostteam.findetect.core.util.ApplicationLanguage
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostteam.findetect.data.session.DevicePreferences
import com.ghostteam.findetect.core.designsystem.theme.FinDetectTheme
import com.ghostteam.findetect.core.navigation.LauncherAction
import com.ghostteam.findetect.core.navigation.LauncherActionRequest
import com.ghostteam.findetect.core.navigation.SessionNavHost
import com.ghostteam.findetect.domain.model.SessionIdentity
import com.ghostteam.findetect.core.security.AppLockManager
import com.ghostteam.findetect.core.util.ApplicationIcon
import com.ghostteam.findetect.data.reminder.ReminderNotifications
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var devicePreferences: DevicePreferences
    @Inject lateinit var lock: AppLockManager
    @Inject lateinit var reminders: ReminderNotifications
    private var homeRequest by mutableIntStateOf(0)
    private var notificationOwner by mutableStateOf<SessionIdentity?>(null)
    private var launcherRequest by mutableStateOf<LauncherActionRequest?>(null)
    private var showStartupSplash by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(ApplicationLanguage.configuration(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reminders.refreshExistingChannel()
        lock.onActivityCreated(restored = savedInstanceState != null)
        enableEdgeToEdge()
        showStartupSplash = savedInstanceState == null && (intent.action == Intent.ACTION_MAIN || intent.action == null)
        homeRequest = savedInstanceState?.getInt(HOME_REQUEST) ?: if (intent.action == ReminderNotifications.ACTION_OPEN_HOME) 1 else 0
        notificationOwner = ownerFrom(intent)
        if (savedInstanceState == null) {
            receiveLauncherAction(intent)
        } else {
            val action = LauncherAction.entries.firstOrNull { it.id == savedInstanceState.getString(LAUNCHER_ACTION) }
            val requestId = savedInstanceState.getString(LAUNCHER_REQUEST_ID)
            if (action != null && requestId != null) {
                launcherRequest = LauncherActionRequest(requestId, action, savedInstanceState.getString(LAUNCHER_SESSION_ID))
            }
        }
        setContent {
            val enhanced by devicePreferences.enhancedReadability.collectAsStateWithLifecycle(initialValue = false)
            FinDetectTheme(enhancedReadability = enhanced) {
                SessionNavHost(
                    lock = lock,
                    homeRequest = homeRequest,
                    notificationOwner = notificationOwner,
                    launcherRequest = launcherRequest,
                    onBindLauncherRequest = ::bindLauncherRequest,
                    onLauncherRequestHandled = ::clearLauncherRequest,
                    showStartupSplash = showStartupSplash,
                    onStartupFinished = { showStartupSplash = false },
                    onExit = {
                        launcherRequest = null
                        showStartupSplash = false
                        moveTaskToBack(true)
                    },
                )
            }
        }
    }

    override fun onStart() {
        lock.onForeground()
        super.onStart()
        lifecycleScope.launch { ApplicationIcon.refreshShortcuts(applicationContext) }
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            showStartupSplash = false
            lock.onBackground()
        }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ReminderNotifications.ACTION_OPEN_HOME) {
            showStartupSplash = false
            notificationOwner = ownerFrom(intent)
            homeRequest += 1
            launcherRequest = null
        } else {
            receiveLauncherAction(intent)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(HOME_REQUEST, homeRequest)
        launcherRequest?.let { request ->
            outState.putString(LAUNCHER_ACTION, request.action.id)
            outState.putString(LAUNCHER_REQUEST_ID, request.id)
            outState.putString(LAUNCHER_SESSION_ID, request.sessionId)
        }
        super.onSaveInstanceState(outState)
    }

    private fun receiveLauncherAction(intent: Intent) {
        val action = LauncherAction.fromIntent(intent) ?: return
        lock.requireUnlock()
        showStartupSplash = false
        launcherRequest = LauncherActionRequest(UUID.randomUUID().toString(), action, lock.state.value.sessionId)
    }

    private fun bindLauncherRequest(requestId: String, sessionId: String) {
        val request = launcherRequest ?: return
        if (request.id == requestId && request.sessionId == null) {
            launcherRequest = request.copy(sessionId = sessionId)
        }
    }

    private fun clearLauncherRequest(requestId: String) {
        if (launcherRequest?.id == requestId) launcherRequest = null
    }

    private companion object {
        const val HOME_REQUEST = "notification_home_request"
        const val LAUNCHER_ACTION = "launcher_action"
        const val LAUNCHER_REQUEST_ID = "launcher_request_id"
        const val LAUNCHER_SESSION_ID = "launcher_session_id"
    }

    private fun ownerFrom(intent: Intent): SessionIdentity? {
        if (intent.action != ReminderNotifications.ACTION_OPEN_HOME) return null
        val user = intent.getStringExtra(ReminderNotifications.EXTRA_USER_ID) ?: return null
        val session = intent.getStringExtra(ReminderNotifications.EXTRA_SESSION_ID) ?: return null
        return SessionIdentity(user, session)
    }
}
