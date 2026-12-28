package com.walker.walkercapsule.remote

import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.walker.walkercapsule.IslandHost
import com.walker.walkercapsule.R

data class KnownProvider(
    val packageName: String,
    @StringRes val nameRes: Int,
    @DrawableRes val iconRes: Int,
    val installUrl: String,
) {
    fun isInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun open(context: Context) {
        InlineInstall.openOrInstall(context, packageName, installUrl)
    }
}

object KnownProviders {
    val all: List<KnownProvider> get() = suggested + IslandHost.current.extras.knownProviders

    // Walker Capsule apps: shown here (and openable) once installed
    internal val suggested: List<KnownProvider> =
        listOf(
            KnownProvider(
                packageName = "com.walker.walkerclimate",
                nameRes = R.string.app_walker_climate,
                iconRes = R.drawable.rounded_wb_sunny_24,
                installUrl = "https://github.com/johnwalk61/walker-climate",
            ),
            KnownProvider(
                packageName = "com.walker.medicationmanager",
                nameRes = R.string.app_medication_manager,
                iconRes = R.drawable.rounded_medication_24,
                installUrl = "https://github.com/johnwalk61/medication-manager",
            ),
        )
}
