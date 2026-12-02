package com.example.settings.icon

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.R

data class LauncherIconOption(
    val id: String,
    @StringRes val labelRes: Int,
    val aliasClassName: String,
    @DrawableRes val previewForegroundRes: Int,
    @ColorRes val previewBackgroundColorRes: Int,
    val isDefault: Boolean = false
)

val LAUNCHER_ICON_OPTIONS: List<LauncherIconOption> = listOf(
    LauncherIconOption(
        id = "flat_flex",
        labelRes = R.string.app_icon_flat_flex,
        aliasClassName = "com.example.MainActivityAliasA",
        previewForegroundRes = R.drawable.ic_launcher_a_foreground,
        previewBackgroundColorRes = R.color.ic_launcher_a_background,
        isDefault = true
    ),
    LauncherIconOption(
        id = "sculpted_flex",
        labelRes = R.string.app_icon_sculpted_flex,
        aliasClassName = "com.example.MainActivityAliasB",
        previewForegroundRes = R.drawable.ic_launcher_b_foreground,
        previewBackgroundColorRes = R.color.ic_launcher_b_background,
        isDefault = false
    )
)
