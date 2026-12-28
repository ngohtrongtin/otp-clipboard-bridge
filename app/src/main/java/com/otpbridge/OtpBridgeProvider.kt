package com.otpbridge

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle

/**
 * Narrow cross-process fallback for LSPosed hooks. The caller UID is checked
 * against the source package, so another installed app cannot spoof EXTRA_SOURCE.
 */
class OtpBridgeProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val result = Bundle().apply { putBoolean(OtpBus.EXTRA_ACCEPTED, false) }
        if (method != OtpBus.PROVIDER_METHOD_PUBLISH) return result

        val context = context ?: return result
        val source = extras?.getString(OtpBus.EXTRA_SOURCE).orEmpty()
        val code = extras?.getString(OtpBus.EXTRA_CODE).orEmpty()
        val sourcePackages = context.resources.getStringArray(R.array.xposed_scope).toSet()
        if (source !in sourcePackages || !isValidCode(code)) return result

        val callingUid = Binder.getCallingUid()
        val callerPackages = context.packageManager.getPackagesForUid(callingUid).orEmpty()
        if (source !in callerPackages) return result

        OtpBus.publish(context, code, source, allowBridge = false)
        result.putBoolean(OtpBus.EXTRA_ACCEPTED, true)
        return result
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    private fun isValidCode(code: String): Boolean =
        code.length in 4..8 &&
            code.all { it.isLetterOrDigit() && it.code < 128 } &&
            code.any { it.isDigit() } &&
            code.any { it != code.first() }
}
