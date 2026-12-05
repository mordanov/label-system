package com.labelapp

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.labelapp.ui.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    private fun openPreparedUpdate() {
        if (!packageManager.canRequestPackageInstalls()) return
        val apk = vm.takePreparedUpdate() ?: return
        runCatching {
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", apk)
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        }.onFailure { vm.showUpdateError("Не удалось открыть установщик Android") }
    }

    private fun requestUpdateInstall() {
        if (vm.preparedUpdate.value == null) {
            vm.checkForUpdate()
        } else if (packageManager.canRequestPackageInstalls()) {
            openPreparedUpdate()
        } else {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            }.onFailure { vm.showUpdateError("Не удалось открыть настройки установки Android") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        requestPermissions.launch(permissions)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                vm.preparedUpdate.collect { if (it != null) openPreparedUpdate() }
            }
        }

        setContent {
            MaterialTheme {
                App(vm, ::requestUpdateInstall)
            }
        }
    }
}

@Composable
private fun App(vm: AppViewModel, onUpdate: () -> Unit) {
    var screen by remember { mutableStateOf("list") }
    var showAdd by remember { mutableStateOf(false) }

    when (screen) {
        "list" -> ProductListScreen(
            vm = vm,
            onSettings = { screen = "settings" },
            onAdd = { showAdd = true },
            onUpdate = onUpdate,
        )
        "settings" -> SettingsScreen(vm = vm, onBack = { screen = "list" })
    }

    if (showAdd) {
        AddProductSheet(vm = vm, onDone = { showAdd = false })
    }
}
