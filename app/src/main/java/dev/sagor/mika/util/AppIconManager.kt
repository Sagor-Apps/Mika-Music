package dev.sagor.mika.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.sagor.mika.model.AppIconPreset

object AppIconManager {

    private val presetAliases: Map<AppIconPreset, String> = mapOf(
        AppIconPreset.DEFAULT to "dev.sagor.mika.MainLauncherDefault",
        AppIconPreset.BOY to "dev.sagor.mika.MainLauncherBoy",
        AppIconPreset.GIRL to "dev.sagor.mika.MainLauncherGirl",
        AppIconPreset.BLACK to "dev.sagor.mika.MainLauncherBlack",
        AppIconPreset.MI to "dev.sagor.mika.MainLauncherMi",
        AppIconPreset.HEADPHONE_M to "dev.sagor.mika.MainLauncherHeadphone"
    )

    fun applyLauncherPreset(context: Context, preset: AppIconPreset): Boolean {
        val targetAlias = presetAliases[preset] ?: return false
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val targetComp = ComponentName(pkg, targetAlias)
            if (pm.getComponentEnabledSetting(targetComp) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComp,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            presetAliases.forEach { (_, className) ->
                if (className != targetAlias) {
                    val comp = ComponentName(pkg, className)
                    if (pm.getComponentEnabledSetting(comp) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            comp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
            true
        }.getOrDefault(false)
    }
}
