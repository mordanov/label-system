package com.labelapp.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    private val installed = ApkIdentity("com.labelapp", 40, setOf("release-cert"))
    private val next = installed.copy(versionCode = 41)

    @Test fun acceptsOnlyTheAdvertisedNewerBuild() {
        assertTrue(canInstallUpdate(installed, next, 41))
        assertFalse(canInstallUpdate(installed, next, 42))
        assertFalse(canInstallUpdate(installed, installed, 40))
        assertFalse(canInstallUpdate(installed, installed.copy(versionCode = 39), 39))
    }

    @Test fun rejectsDifferentPackageOrSigningCertificate() {
        assertFalse(canInstallUpdate(installed, next.copy(packageName = "com.example"), 41))
        assertFalse(canInstallUpdate(installed, next.copy(signers = setOf("debug-cert")), 41))
        assertFalse(canInstallUpdate(installed.copy(signers = emptySet()), next.copy(signers = emptySet()), 41))
    }
}
