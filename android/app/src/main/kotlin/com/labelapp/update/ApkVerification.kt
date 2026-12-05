package com.labelapp.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

@Suppress("DEPRECATION")
internal fun verifyUpdate(context: Context, apk: File, advertisedVersion: Long) {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        PackageManager.GET_SIGNATURES
    }
    val installed = pm.getPackageInfo(context.packageName, flags).identity()
    val candidate = pm.getPackageArchiveInfo(apk.absolutePath, flags)?.identity()
    check(candidate != null && canInstallUpdate(installed, candidate, advertisedVersion)) {
        "APK не совпадает с ожидаемой версией или подписью приложения"
    }
}

@Suppress("DEPRECATION")
private fun PackageInfo.identity(): ApkIdentity {
    val (version, certificates) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode to signingInfo?.apkContentsSigners
    } else {
        versionCode.toLong() to signatures
    }
    return ApkIdentity(packageName, version, certificates.orEmpty().map { it.toCharsString() }.toSet())
}
