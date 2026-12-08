package com.example.carlauncher

import android.app.ActivityManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BtReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        val savedAddr = prefs.getString(MainActivity.KEY_ADDR, null) ?: return
        if (device?.address != savedAddr) return

        val pkg1 = prefs.getString(MainActivity.KEY_PKG1, null)
        val pkg2 = prefs.getString(MainActivity.KEY_PKG2, null)
        val delaySec = prefs.getInt(MainActivity.KEY_DELAY, 5).coerceIn(0, 8)
        val action = intent.action

        // 廣播只有約 10 秒可用,所以延遲上限為 8 秒
        val pending = goAsync()
        Thread {
            try {
                if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                    launch(context, pkg1)
                    Thread.sleep(delaySec * 1000L)
                    launch(context, pkg2)
                } else if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
                    closeApp(context, pkg1)
                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun launch(context: Context, pkg: String?) {
        if (pkg.isNullOrEmpty()) return
        val i = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    // 有開啟無障礙服務:開啟應用程式資訊頁,由服務點「強制停止」。否則盡力結束背景程序
    private fun closeApp(context: Context, pkg: String?) {
        if (pkg.isNullOrEmpty()) return
        val svc = KillService.instance
        if (svc != null) {
            svc.arm()
            val detail = Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:$pkg")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(detail)
            return
        }
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(home)
        Thread.sleep(1500)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.killBackgroundProcesses(pkg)
    }
}
