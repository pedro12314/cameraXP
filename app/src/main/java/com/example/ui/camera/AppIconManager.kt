package com.example.ui.camera

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class AppIconOption(
    val id: String,
    val label: String,
    @DrawableRes val previewRes: Int,
    val componentClassName: String
) {
    BLACK_XP(
        id = "blackXP",
        label = "blackXP",
        previewRes = R.drawable.ic_launcher_art_black,
        componentClassName = "com.example.LauncherBlackXP"
    ),
    ORIGINAL_XP(
        id = "originalXP",
        label = "originalXP",
        previewRes = R.drawable.ic_launcher_art_original,
        componentClassName = "com.example.LauncherOriginalXP"
    ),
    GLOSSY_XP(
        id = "glossyXP",
        label = "glossyXP",
        previewRes = R.drawable.ic_launcher_art,
        componentClassName = "com.example.MainActivity"
    ),
    CHRISTMAS_XP(
        id = "christmasXP",
        label = "christmasXP",
        previewRes = R.drawable.ic_launcher_art_christmas,
        componentClassName = "com.example.LauncherChristmasXP"
    );

    companion object {
        fun fromId(id: String?): AppIconOption =
            entries.firstOrNull { it.id == id } ?: GLOSSY_XP
    }
}

object AppIconManager {
    fun getSelectedIcon(context: Context): AppIconOption {
        val pm = context.packageManager
        val pkg = context.packageName
        AppIconOption.entries.forEach { option ->
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, option.componentClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return option
            }
        }
        return AppIconOption.fromId(CameraPreferences.getAppIcon(context))
    }

    fun applyIcon(context: Context, option: AppIconOption) {
        CameraPreferences.setAppIcon(context, option.id)
        val pm = context.packageManager
        val pkg = context.packageName
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, option.componentClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconOption.entries.forEach { other ->
                if (other != option) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, other.componentClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
