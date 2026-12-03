package com.otpbridge

import android.app.AndroidAppHelper
import android.app.Notification
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Hook các API post notification trong từng app được chọn scope.
 *
 * Cách này không phụ thuộc vào class bị obfuscate của Zalo/Gmail: mọi app đều phải
 * post Notification khi có tin nhắn/mail mới, nên ta chỉ cần đọc nội dung Notification.
 *
 * Hook chạy ngay trong tiến trình app đang nhận tin, nên việc ghi ClipboardManager
 * hợp lệ ở phần lớn thiết bị.
 */
object NotificationHook {

    private val METHOD_NAMES = arrayOf(
        "notify",
        "notifyAsPackage",
        "notifyAsPackageNoManifestMutation"
    )

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        val clazz = XposedHelpers.findClass("android.app.NotificationManager", lpparam.classLoader)

        val callback = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                try {
                    val notification = param.args.firstOrNull { it is Notification } as? Notification
                        ?: return
                    val text = readNotificationText(notification) ?: return
                    val code = OtpParser.extract(text) ?: return

                    val context = AndroidAppHelper.currentApplication()
                    OtpBus.publish(context, code, lpparam.packageName)
                } catch (t: Throwable) {
                    XposedBridge.log("OtpBridge: lỗi notify hook (${lpparam.packageName}): ${t.message}")
                }
            }
        }

        // hookAllMethods không ném lỗi nếu tên method không tồn tại trên phiên bản Android đó.
        METHOD_NAMES.forEach { name ->
            runCatching { XposedBridge.hookAllMethods(clazz, name, callback) }
                .onFailure { XposedBridge.log("OtpBridge: hook $name lỗi: ${it.message}") }
        }
    }

    private fun readNotificationText(notification: Notification): String? {
        val extras = notification.extras ?: return null
        val parts = ArrayList<String>()

        extras.getCharSequence(Notification.EXTRA_TITLE)?.let { parts.add(it.toString()) }
        extras.getCharSequence(Notification.EXTRA_TEXT)?.let { parts.add(it.toString()) }
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { parts.add(it.toString()) }
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { lines ->
            lines.forEach { parts.add(it.toString()) }
        }

        return if (parts.isEmpty()) null else parts.joinToString("\n")
    }
}
