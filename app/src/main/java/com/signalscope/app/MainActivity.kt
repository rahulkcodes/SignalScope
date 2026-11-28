package com.signalscope.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.signalscope.app.ui.SignalScopeApp
import com.signalscope.app.viewmodel.SignalViewModel
import com.signalscope.app.viewmodel.SpeedTestViewModel
import com.signalscope.app.viewmodel.WifiViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SignalViewModel by viewModels()
    private val speedTestViewModel: SpeedTestViewModel by viewModels()
    private val wifiViewModel: WifiViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.start()
        } else {
            viewModel.onPhonePermissionDenied()
        }
    }

    private val cellInfoPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setCellInfoPermissionGranted(granted)
        if (granted) viewModel.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val hasTelephony = packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        viewModel.setCellInfoPermissionGranted(
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )

        setContent {
            SignalScopeApp(
                viewModel = viewModel,
                speedTestViewModel = speedTestViewModel,
                wifiViewModel = wifiViewModel,
                canRequestPhonePermission = hasTelephony,
                onRequestPermissions = ::requestSignalPermissions,
                onRequestCellInfoPermission = ::requestCellInfoPermission,
                onOpenAppSettings = ::openAppSettings
            )
        }

        if (!hasTelephony) {
            viewModel.onTelephonyUnavailable()
        } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.start()
        } else {
            viewModel.onPhonePermissionDenied()
        }
    }

    override fun onStart() {
        super.onStart()
        wifiViewModel.start()
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.start()
        }
    }

    override fun onStop() {
        viewModel.stop()
        speedTestViewModel.cancelTest()
        wifiViewModel.stop()
        super.onStop()
    }

    private fun requestSignalPermissions() {
        permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
    }

    private fun requestCellInfoPermission() {
        cellInfoPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
        )
    }
}
