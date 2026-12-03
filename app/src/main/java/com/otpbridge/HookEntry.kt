package com.otpbridge

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Entry point được LSPosed gọi qua assets/xposed_init.
 */
class HookEntry : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        // Không tự hook chính module để tránh vòng lặp.
        if (lpparam.packageName == MODULE_PACKAGE) return

        try {
            NotificationHook.install(lpparam)
        } catch (t: Throwable) {
            XposedBridge.log("OtpBridge: không cài được hook cho ${lpparam.packageName}: ${t.message}")
        }
    }

    private companion object {
        const val MODULE_PACKAGE = "com.otpbridge"
    }
}
