package com.ghostteam.findetect.core.navigation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ghostteam.findetect.MainActivity
import com.ghostteam.findetect.R
import com.ghostteam.findetect.core.util.ApplicationLanguage

internal enum class LauncherAction(
    val id: String,
    val destination: Destination,
    @get:StringRes val label: Int,
    @get:DrawableRes val icon: Int,
) {
    ADD_EXPENSE("add_expense", Destination.Expenses, R.string.ui_add_expense, R.drawable.ic_expenses),
    ADD_INCOME("add_income", Destination.Incomes, R.string.ui_add_income, R.drawable.ic_income),
    ADD_ACCOUNT("add_account", Destination.Accounts, R.string.ui_add_account, R.drawable.ic_accounts);

    private val intentAction = "com.ghostteam.findetect.shortcut.$id"

    fun createIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
        .setAction(intentAction)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    companion object {
        fun fromIntent(intent: Intent): LauncherAction? = entries.firstOrNull { it.intentAction == intent.action }
    }
}

internal data class LauncherActionRequest(
    val id: String,
    val action: LauncherAction,
    val sessionId: String?,
)

internal object LauncherShortcuts {
    fun refresh(context: Context, launcherActivity: () -> ComponentName) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        try {
            val manager = context.getSystemService(ShortcutManager::class.java) ?: return
            val activity = launcherActivity()
            val strings = ApplicationLanguage.localized(context)
            val actions = LauncherAction.entries.take(manager.maxShortcutCountPerActivity)
            val published = manager.dynamicShortcuts.associateBy { it.id }
            val needsRefresh = published.size != actions.size || actions.withIndex().any { (rank, action) ->
                val shortcut = published[action.id]
                shortcut == null || shortcut.activity != activity || shortcut.rank != rank ||
                    shortcut.shortLabel?.toString() != strings.getString(action.label)
            }
            if (needsRefresh) {
                manager.setDynamicShortcuts(actions.mapIndexed { rank, action ->
                    ShortcutInfo.Builder(context, action.id)
                        .setActivity(activity)
                        .setShortLabel(strings.getString(action.label))
                        .setIcon(Icon.createWithResource(context, action.icon))
                        .setIntent(action.createIntent(context))
                        .setRank(rank)
                        .build()
                })
            }
        } catch (error: RuntimeException) {
            Log.w("LauncherShortcuts", "Could not refresh app shortcuts", error)
        }
    }
}
