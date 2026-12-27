package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

object AppSignatureHelper {

    fun getCurrentAppSha1(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val packageName = context.packageName
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val certBytesFromHistory = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners?.firstOrNull()?.toByteArray()
                } else {
                    signingInfo?.signingCertificateHistory?.lastOrNull()?.toByteArray()
                        ?: signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                }
                certBytesFromHistory
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return@runCatching ""
            formatSha1Bytes(certBytes)
        }.getOrDefault("")
    }

    internal fun formatSha1Bytes(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
