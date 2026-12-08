package com.example.carlauncher

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        const val PREFS = "cfg"
        const val KEY_ADDR = "addr"
        const val KEY_NAME = "name"
        const val KEY_PKG1 = "pkg1"
        const val KEY_PKG2 = "pkg2"
        const val KEY_DELAY = "delay"
    }

    private data class AppItem(val label: String, val pkg: String)

    private var devices: List<BluetoothDevice> = emptyList()
    private var apps: List<AppItem> = emptyList()

    private lateinit var spDevice: Spinner
    private lateinit var spApp1: Spinner
    private lateinit var spApp2: Spinner
    private lateinit var etDelay: EditText
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        loadLists()
        updateStatus()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        loadLists()
        updateStatus()
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 16f
        setPadding(0, 32, 0, 8)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        spDevice = Spinner(this)
        spApp1 = Spinner(this)
        spApp2 = Spinner(this)
        etDelay = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText("5")
        }
        tvStatus = TextView(this)

        root.addView(label("汽車藍牙(需先在手機配對)"))
        root.addView(spDevice)
        root.addView(label("連線時先開啟(斷線時會關閉此 App,例如神盾)"))
        root.addView(spApp1)
        root.addView(label("延遲秒數(0~8)"))
        root.addView(etDelay)
        root.addView(label("延遲後再開啟(例如 Google 地圖)"))
        root.addView(spApp2)

        root.addView(Button(this).apply {
            text = "授權:顯示在其他應用程式上層"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        })
        root.addView(Button(this).apply {
            text = "開啟無障礙設定(用於斷線時關閉 App)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        root.addView(Button(this).apply {
            text = "儲存設定"
            setOnClickListener { save() }
        })
        root.addView(tvStatus)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun hasBtPermission(): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun loadLists() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // 藍牙裝置
        devices = if (hasBtPermission()) {
            try {
                val bm = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                bm.adapter?.bondedDevices?.toList() ?: emptyList()
            } catch (e: SecurityException) {
                emptyList()
            }
        } else emptyList()
        val devLabels = devices.map { d ->
            try { "${d.name ?: "未命名"} (${d.address})" } catch (e: SecurityException) { d.address }
        }
        spDevice.adapter = adapter(devLabels)
        val savedAddr = prefs.getString(KEY_ADDR, null)
        devices.indexOfFirst { it.address == savedAddr }.let { if (it >= 0) spDevice.setSelection(it) }

        // 已安裝 App
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { AppItem(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
        val appLabels = apps.map { it.label }
        spApp1.adapter = adapter(appLabels)
        spApp2.adapter = adapter(appLabels)
        apps.indexOfFirst { it.pkg == prefs.getString(KEY_PKG1, null) }.let { if (it >= 0) spApp1.setSelection(it) }
        apps.indexOfFirst { it.pkg == prefs.getString(KEY_PKG2, null) }.let { if (it >= 0) spApp2.setSelection(it) }
        etDelay.setText(prefs.getInt(KEY_DELAY, 5).toString())
    }

    private fun adapter(items: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)

    private fun save() {
        if (devices.isEmpty() || apps.isEmpty()) {
            Toast.makeText(this, "找不到藍牙裝置或 App,請確認已授權並已配對", Toast.LENGTH_LONG).show()
            return
        }
        val dev = devices[spDevice.selectedItemPosition]
        val delay = (etDelay.text.toString().toIntOrNull() ?: 5).coerceIn(0, 8)
        val name = try { dev.name ?: "" } catch (e: SecurityException) { "" }
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ADDR, dev.address)
            .putString(KEY_NAME, name)
            .putString(KEY_PKG1, apps[spApp1.selectedItemPosition].pkg)
            .putString(KEY_PKG2, apps[spApp2.selectedItemPosition].pkg)
            .putInt(KEY_DELAY, delay)
            .apply()
        etDelay.setText(delay.toString())
        Toast.makeText(this, "已儲存", Toast.LENGTH_SHORT).show()
        updateStatus()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val overlay = Settings.canDrawOverlays(this)
        tvStatus.text = buildString {
            append("\n狀態\n")
            append("藍牙權限:${if (hasBtPermission()) "已授權" else "未授權"}\n")
            append("顯示在其他應用程式上層:${if (overlay) "已授權" else "未授權"}\n")
            append("無障礙服務:${if (KillService.isEnabled()) "已啟用" else "未啟用"}\n")
            append("已儲存裝置:${prefs.getString(KEY_NAME, null) ?: "無"}\n")
        }
    }
}
