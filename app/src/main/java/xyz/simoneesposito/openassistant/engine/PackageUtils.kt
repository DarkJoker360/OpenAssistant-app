/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

internal fun queryAppPackage(context: Context, appName: String): String? {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
    }
    return resolveInfos.firstOrNull {
        it.loadLabel(pm).toString().equals(appName, ignoreCase = true)
    }?.activityInfo?.packageName
}
