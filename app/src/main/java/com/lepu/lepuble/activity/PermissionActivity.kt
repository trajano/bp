package com.lepu.lepuble.activity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.lepu.lepuble.BuildConfig
import com.lepu.lepuble.R
import com.lepu.lepuble.objs.Bluetooth
import com.lepu.lepuble.vals.curModel

class PermissionActivity : AppCompatActivity() {

    private val permissionRequestCode = 521
    private val requiredPermissions = arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permission)
        checkModel()

        val settingsButton = findViewById<Button>(R.id.permission_settings)
        settingsButton.setOnClickListener {
            val appUri = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
        }
        if (hasRequiredPermissions()) {
            openMainScreen()
        } else if (savedInstanceState == null) {
            ActivityCompat.requestPermissions(this, requiredPermissions, permissionRequestCode)
        } else if (savedInstanceState.getBoolean("permissionDenied")) {
            showPermissionExplanation()
        }
    }

    private fun checkModel() {
        when(BuildConfig.FLAVOR) {
            "er1" -> curModel = Bluetooth.MODEL_ER1
            "er2" -> curModel = Bluetooth.MODEL_ER2
            "er3" -> curModel = Bluetooth.MODEL_ER3
            "oxy" -> curModel = Bluetooth.MODEL_CHECKO2
            "airbp" -> curModel = Bluetooth.MODEL_AIRBP
            "bp2" -> curModel = Bluetooth.MODEL_BP2
            "kca" -> curModel = Bluetooth.MODEL_KCA
            "s1" -> curModel = Bluetooth.MODEL_S1
            "p1" -> curModel = Bluetooth.MODEL_P1
            "am300b" -> curModel = Bluetooth.MODEL_300B
            "aed" -> curModel = Bluetooth.MODEL_AED
            "monitor" -> curModel = Bluetooth.MODEL_MONITOR

            else -> curModel = Bluetooth.MODEL_ER1
        }
    }

    private fun hasRequiredPermissions(): Boolean = requiredPermissions.all { permission ->
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != permissionRequestCode) return

        if (hasRequiredPermissions()) {
            openMainScreen()
        } else {
            showPermissionExplanation()
        }
    }

    private fun openMainScreen() {
        if (isFinishing) return
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun showPermissionExplanation() {
        val message = findViewById<TextView>(R.id.permission_explanation)
        message.setText(R.string.permission_nearby_devices)
        message.visibility = View.VISIBLE
        findViewById<Button>(R.id.permission_settings).visibility = View.VISIBLE
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(
            "permissionDenied",
            findViewById<TextView>(R.id.permission_explanation).visibility == View.VISIBLE
        )
    }

    override fun onResume() {
        super.onResume()
        if (hasRequiredPermissions()) openMainScreen()
    }
}
