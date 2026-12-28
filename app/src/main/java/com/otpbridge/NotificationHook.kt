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
 * Cách này không phụ thuộc vào class bị obfuscate của Zalo/Gmail/Telegram/WhatsApp:
 * mọi app đều phải post Notification khi có tin nhắn/mail mới, nên ta chỉ cần đọc
 * nội dung Notification.
 *
 * Ngoài extras chuẩn, module còn:
 *  - đọc MessagingStyle + historic messages + wearable pages (xem NotificationText)
 *  - bắt text từ RemoteViews để lấy nội dung Gmail không nằm trong extras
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

    private val REMOTE_VIEW_TEXT_METHODS = arrayOf(
        "setTextViewText",
        "setCharSequence",
        "setCharSequenceText",
        "setStringText"
    )

    private val REMOTE_METHOD_NAME_REGEX = Regex("set[A-Z]\\w*")

    @Volatile
    private var lastSkipLogAt = 0L

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        installRemoteViewsHook(lpparam)

        val clazz = XposedHelpers.findClass("android.app.NotificationManager", lpparam.classLoader)

        val callback = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                try {
                    val notification = param.args.firstOrNull { it is Notification } as? Notification
                        ?: return
                    val text = collectText(notification)
                    if (text.isBlank()) return

                    val code = OtpParser.extract(text, lpparam.packageName)
                    if (code == null) {
                        // Log thưa (3 giây/lần) để biết hook có chạy nhưng parser không khớp.
                        val now = System.currentTimeMillis()
                        if (now - lastSkipLogAt > 3000) {
                            lastSkipLogAt = now
                            XposedBridge.log(
                                "OtpBridge: ${lpparam.packageName} có thông báo nhưng không khớp OTP"
                            )
                        }
                        return
                    }

                    val context = AndroidAppHelper.currentApplication() ?: return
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

    /** Ghép nội dung từ Notification + text RemoteViews vừa dựng (dành cho Gmail). */
    private fun collectText(notification: Notification): String {
        val fromNotification = NotificationText.extract(notification).orEmpty()
        val fromRemoteViews = RemoteViewsText.consumeRecent()

        return when {
            fromNotification.isBlank() -> fromRemoteViews
            fromRemoteViews.isBlank() -> fromNotification
            else -> fromNotification + "\n" + fromRemoteViews
        }
    }

    private fun installRemoteViewsHook(lpparam: XC_LoadPackage.LoadPackageParam) {
        runCatching {
            val clazz = XposedHelpers.findClass("android.widget.RemoteViews", lpparam.classLoader)
            val callback = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    runCatching {
                        for (arg in param.args) {
                            if (arg !is CharSequence) continue
                            val raw = arg.toString()
                            // Bỏ qua tên method dạng "setText" của setCharSequence(viewId, methodName, value).
                            if (REMOTE_METHOD_NAME_REGEX.matches(raw)) continue
                            RemoteViewsText.record(arg)
                        }
                    }
                }
            }

            REMOTE_VIEW_TEXT_METHODS.forEach { name ->
                runCatching { XposedBridge.hookAllMethods(clazz, name, callback) }
            }
        }.onFailure {
            XposedBridge.log("OtpBridge: hook RemoteViews lỗi: ${it.message}")
        }
    }
}
