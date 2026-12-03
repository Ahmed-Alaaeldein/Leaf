package com.example.settings.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

internal const val ALIAS_STATE_DEFAULT = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
internal const val ALIAS_STATE_ENABLED = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
internal const val ALIAS_STATE_DISABLED = PackageManager.COMPONENT_ENABLED_STATE_DISABLED

interface LauncherIconManager {
    val options: List<LauncherIconOption>
    fun current(): LauncherIconOption
    fun select(option: LauncherIconOption)
}

object NoOpLauncherIconManager : LauncherIconManager {
    override val options: List<LauncherIconOption> = LAUNCHER_ICON_OPTIONS
    private var selectedOption: LauncherIconOption =
        options.firstOrNull { it.isDefault } ?: options.first()

    override fun current(): LauncherIconOption = selectedOption

    override fun select(option: LauncherIconOption) {
        selectedOption = option
    }
}

fun resolveCurrentLauncherIcon(
    aliasStates: Map<String, Int>,
    options: List<LauncherIconOption> = LAUNCHER_ICON_OPTIONS
): LauncherIconOption {
    require(options.isNotEmpty()) { "options must not be empty" }
    val enabled = options.filter { option ->
        when (aliasStates[option.aliasClassName] ?: ALIAS_STATE_DEFAULT) {
            ALIAS_STATE_ENABLED -> true
            ALIAS_STATE_DEFAULT -> option.isDefault
            else -> false
        }
    }
    return if (enabled.size == 1) {
        enabled.first()
    } else {
        options.firstOrNull { it.isDefault } ?: options.first()
    }
}

internal inline fun applyLauncherIconSelection(
    target: LauncherIconOption,
    options: List<LauncherIconOption>,
    setEnabledState: (aliasClassName: String, enabledState: Int) -> Unit
) {
    setEnabledState(target.aliasClassName, ALIAS_STATE_ENABLED)
    for (other in options) {
        if (other.id != target.id) {
            setEnabledState(other.aliasClassName, ALIAS_STATE_DISABLED)
        }
    }
}

class DefaultLauncherIconManager(
    context: Context,
    override val options: List<LauncherIconOption> = LAUNCHER_ICON_OPTIONS
) : LauncherIconManager {

    private val appContext = context.applicationContext

    override fun current(): LauncherIconOption {
        val pm = appContext.packageManager
        val states = options.associate { option ->
            val componentName = ComponentName(appContext.packageName, option.aliasClassName)
            option.aliasClassName to pm.getComponentEnabledSetting(componentName)
        }
        return resolveCurrentLauncherIcon(states, options)
    }

    override fun select(option: LauncherIconOption) {
        require(options.any { it.id == option.id }) { "Unknown launcher icon option: ${option.id}" }
        val pm = appContext.packageManager
        applyLauncherIconSelection(option, options) { aliasClassName, enabledState ->
            val componentName = ComponentName(appContext.packageName, aliasClassName)
            pm.setComponentEnabledSetting(componentName, enabledState, PackageManager.DONT_KILL_APP)
        }
    }
}
