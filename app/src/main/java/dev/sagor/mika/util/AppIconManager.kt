package dev.sagor.mika.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.R
import dev.sagor.mika.model.AppIconPreset

object AppIconManager {

    private val presetAliases: Map<AppIconPreset, String> = mapOf(
        AppIconPreset.DEFAULT to "dev.sagor.mika.MainLauncherDefault",
        AppIconPreset.BOY to "dev.sagor.mika.MainLauncherBoy",
        AppIconPreset.GIRL to "dev.sagor.mika.MainLauncherGirl",
        AppIconPreset.BLACK to "dev.sagor.mika.MainLauncherBlack",
        AppIconPreset.MI to "dev.sagor.mika.MainLauncherMi",
        AppIconPreset.HEADPHONE_M to "dev.sagor.mika.MainLauncherHeadphone",
        AppIconPreset.CYBER to "dev.sagor.mika.MainLauncherCyber",
        AppIconPreset.ROYAL to "dev.sagor.mika.MainLauncherRoyal",
        AppIconPreset.SAKURA to "dev.sagor.mika.MainLauncherSakura",
        AppIconPreset.AURORA to "dev.sagor.mika.MainLauncherAurora",
        AppIconPreset.NEBULA to "dev.sagor.mika.MainLauncherNebula",
        AppIconPreset.OCEAN to "dev.sagor.mika.MainLauncherOcean",
        AppIconPreset.MATCHA to "dev.sagor.mika.MainLauncherMatcha",
        AppIconPreset.OBSIDIAN to "dev.sagor.mika.MainLauncherObsidian"
    )

    fun previewDrawableRes(preset: AppIconPreset): Int = when (preset) {
        AppIconPreset.DEFAULT -> R.drawable.ic_app_preset_default
        AppIconPreset.BOY -> R.drawable.ic_app_preset_boy
        AppIconPreset.GIRL -> R.drawable.ic_app_preset_girl
        AppIconPreset.BLACK -> R.drawable.ic_app_preset_black
        AppIconPreset.MI -> R.drawable.ic_app_preset_mi
        AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
        AppIconPreset.CYBER -> R.drawable.ic_app_preset_cyber
        AppIconPreset.ROYAL -> R.drawable.ic_app_preset_royal
        AppIconPreset.SAKURA -> R.drawable.ic_app_preset_sakura
        AppIconPreset.AURORA -> R.drawable.ic_app_preset_aurora
        AppIconPreset.NEBULA -> R.drawable.ic_app_preset_nebula
        AppIconPreset.OCEAN -> R.drawable.ic_app_preset_ocean
        AppIconPreset.MATCHA -> R.drawable.ic_app_preset_matcha
        AppIconPreset.OBSIDIAN -> R.drawable.ic_app_preset_obsidian
    }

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
