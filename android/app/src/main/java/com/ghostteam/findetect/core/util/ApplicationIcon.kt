package com.ghostteam.findetect.core.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.DONT_KILL_APP
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ghostteam.findetect.MainActivity
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.navigation.LauncherShortcuts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Launcher aliases and their local state in Android's PackageManager. */
internal enum class ApplicationIcon(
    private val aliasSuffix: String,
    @get:DrawableRes val imageRes: Int,
    @get:StringRes val titleRes: Int,
) {
    DEFAULT("Default", R.mipmap.ic_launcher, R.string.app_icon_default),
    MONOGRAM("Monogram", R.mipmap.ic_launcher_monogram, R.string.app_icon_monogram),
    FINANCIAL_DETECTIVE("FinancialDetective", R.mipmap.ic_launcher_financial_detective, R.string.app_icon_financial_detective),
    MONEY_TRAIL("MoneyTrail", R.mipmap.ic_launcher_money_trail, R.string.app_icon_money_trail),
    NIGHT_DETECTIVE("NightDetective", R.mipmap.ic_launcher_night_detective, R.string.app_icon_night_detective);

    private fun component(context: Context) =
        ComponentName(context, "${MainActivity::class.java.name}Launcher$aliasSuffix")

    private fun stateFor(selected: ApplicationIcon) = when {
        this == DEFAULT && this != selected -> COMPONENT_ENABLED_STATE_DISABLED
        this != DEFAULT && this == selected -> COMPONENT_ENABLED_STATE_ENABLED
        else -> COMPONENT_ENABLED_STATE_DEFAULT
    }

    private data class ComponentChange(val component: ComponentName, val previousState: Int, val newState: Int)

    companion object {
        private val componentChanges = Mutex()

        suspend fun current(context: Context): ApplicationIcon = withContext(Dispatchers.IO) {
            componentChanges.withLock { activeIcon(context) }
        }

        suspend fun refreshShortcuts(context: Context) = withContext(Dispatchers.IO) {
            componentChanges.withLock {
                LauncherShortcuts.refresh(context) { activeIcon(context).component(context) }
            }
        }

        private fun activeIcon(context: Context): ApplicationIcon = entries.firstOrNull {
            context.packageManager.getComponentEnabledSetting(it.component(context)) == COMPONENT_ENABLED_STATE_ENABLED
        } ?: DEFAULT

        suspend fun select(context: Context, icon: ApplicationIcon) = withContext(Dispatchers.IO) {
            componentChanges.withLock {
                val manager = context.packageManager
                // Older Android versions apply changes individually. Enable the new entry first.
                val changes = (listOf(icon) + entries.filterNot { it == icon }).mapNotNull { option ->
                    val component = option.component(context)
                    val previousState = manager.getComponentEnabledSetting(component)
                    val newState = option.stateFor(icon)
                    if (previousState == newState) null else ComponentChange(component, previousState, newState)
                }
                if (changes.isNotEmpty()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        manager.setComponentEnabledSettings(changes.map { change ->
                            PackageManager.ComponentEnabledSetting(change.component, change.newState, DONT_KILL_APP)
                        })
                    } else {
                        applyLegacyChanges(manager, changes)
                    }
                }
                LauncherShortcuts.refresh(context) { icon.component(context) }
            }
        }

        private fun applyLegacyChanges(manager: PackageManager, changes: List<ComponentChange>) {
            var applied = 0
            try {
                changes.forEach { change ->
                    manager.setComponentEnabledSetting(change.component, change.newState, DONT_KILL_APP)
                    applied++
                }
            } catch (error: RuntimeException) {
                changes.take(applied).asReversed().forEach { change ->
                    try {
                        manager.setComponentEnabledSetting(change.component, change.previousState, DONT_KILL_APP)
                    } catch (rollbackError: RuntimeException) {
                        if (rollbackError !== error) error.addSuppressed(rollbackError)
                    }
                }
                throw error
            }
        }
    }
}
