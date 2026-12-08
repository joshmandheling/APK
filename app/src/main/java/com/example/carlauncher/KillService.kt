package com.example.carlauncher

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 斷線時,由 BtReceiver 開啟目標 App 的「應用程式資訊」頁並呼叫 arm()。
 * 本服務只在 arm() 後的 20 秒內動作:點「強制停止」,再點確認,最後回桌面。
 */
class KillService : AccessibilityService() {

    companion object {
        @Volatile var instance: KillService? = null
        private const val WINDOW_MS = 20_000L

        private val STOP_TEXTS = listOf(
            "強制停止", "強制結束", "結束運行", "結束執行", "强行停止", "结束运行", "Force stop"
        )
        private val CONFIRM_TEXTS = listOf("確定", "確認", "OK", "強制停止", "結束")

        fun isEnabled(): Boolean = instance != null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var armedUntil = 0L
    private var stage = 0 // 0=找強制停止, 1=找確認, 2=完成

    fun arm() {
        stage = 0
        armedUntil = System.currentTimeMillis() + WINDOW_MS
        // 逾時保險:時間到仍回桌面
        handler.postDelayed({ if (armedUntil != 0L) finish() }, WINDOW_MS)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (armedUntil == 0L || System.currentTimeMillis() > armedUntil) return
        if (stage >= 2) return
        val root = rootInActiveWindow ?: return

        if (stage == 0) {
            val btn = findClickable(root, STOP_TEXTS) ?: return
            if (!btn.isEnabled) {
                // 按鈕反灰:App 本來就沒在執行
                finish()
                return
            }
            btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            stage = 1
        } else if (stage == 1) {
            val btn = findClickable(root, CONFIRM_TEXTS) ?: return
            btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            stage = 2
            handler.postDelayed({ finish() }, 800)
        }
    }

    private fun findClickable(root: AccessibilityNodeInfo, texts: List<String>): AccessibilityNodeInfo? {
        for (t in texts) {
            val nodes = root.findAccessibilityNodeInfosByText(t) ?: continue
            for (n in nodes) {
                var c: AccessibilityNodeInfo? = n
                while (c != null && !c.isClickable) c = c.parent
                if (c != null) return c
            }
        }
        return null
    }

    private fun finish() {
        armedUntil = 0L
        stage = 2
        performGlobalAction(GLOBAL_ACTION_HOME)
    }
}
