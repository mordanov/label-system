package com.labelapp.update

internal data class ApkIdentity(val packageName: String, val versionCode: Long, val signers: Set<String>)

internal fun canInstallUpdate(installed: ApkIdentity, candidate: ApkIdentity, advertisedVersion: Long): Boolean =
    candidate.versionCode > installed.versionCode &&
        candidate.versionCode == advertisedVersion &&
        candidate.packageName == installed.packageName &&
        installed.signers.isNotEmpty() && candidate.signers == installed.signers
