package com.v2ray.ang.util

import android.content.Context
import android.content.pm.PackageManager
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import java.security.MessageDigest

internal object MobileTinaIntegrityGuard {
    @Volatile private var verified = false

    @Synchronized
    fun verify(context: Context) {
        if (!BuildConfig.MOBILETINA_HARDENED_BUILD || verified) return
        check(context.packageName == BuildConfig.APPLICATION_ID) { "Unexpected application ID" }

        val expected = BuildConfig.MOBILETINA_EXPECTED_CERT_SHA256.chunked(2)
            .map { it.toInt(16).toByte() }
            .toByteArray()
        if (!context.packageManager.hasSigningCertificate(context.packageName, expected, PackageManager.CERT_INPUT_SHA256)) {
            throw SecurityException("Application signing certificate validation failed")
        }
        verifyArtwork(context)
        verified = true
    }

    private fun verifyArtwork(context: Context) {
        val resources = context.resources
        val protectedArtwork = arrayOf(
            R.drawable.white to byteArrayOf(
                -115, 64, -1, -49, -115, -69, -36, 42, -82, 59, -18, -107, 118, 25, -109, 117,
                -12, -90, 65, 109, -23, -12, 4, -4, 117, -25, 12, 15, -9, 99, 42, 127
            ),
            R.drawable.yellow to byteArrayOf(
                75, -25, -74, -77, -26, -39, 91, -8, 85, 88, -100, 63, -77, -89, 6, 76,
                -25, -118, -118, 14, 55, -9, 96, -29, -99, 84, 29, -17, -4, 27, 8, -64
            ),
            R.drawable.blue to byteArrayOf(
                -28, 39, -72, -53, -90, -97, -72, 31, 39, -111, 78, -9, -3, 75, 60, 32,
                16, 8, -73, -48, -43, -27, -9, 73, 95, 109, -24, 18, 45, -91, -98, -106
            ),
            R.drawable.red to byteArrayOf(
                -55, 97, 22, -71, 87, -52, -5, -8, -33, -52, 89, 33, 125, 127, -17, -70,
                -79, -124, -96, 119, 30, 100, 74, 20, 3, 79, 71, 109, 70, 72, -70, -33
            ),
            R.drawable.stop to byteArrayOf(
                117, -69, 33, 6, -7, -107, -18, 84, -73, 30, -12, -86, 72, 3, 82, 71,
                97, -45, 17, 28, 17, -10, -31, -71, -117, -93, 68, 125, 78, 116, 54, 97
            ),
            R.drawable.fab to byteArrayOf(
                53, -51, 12, 79, -52, -56, 22, -93, -127, -45, -124, 68, -72, -34, 125, -74,
                -87, 70, -56, 116, -107, -120, 119, -63, -98, -32, -68, -68, -67, -18, -110, 70
            ),
            R.drawable.auto to byteArrayOf(
                5, 86, -105, -113, -42, -21, 122, 32, -79, -30, 61, 53, 90, -41, 12, -18,
                -75, 1, 22, 0, -38, -73, -18, 19, -54, -48, 90, 82, 4, -94, -19, 126
            ),
            R.drawable.nav to byteArrayOf(
                58, 100, -122, 81, -103, -123, -34, 93, -69, -44, -45, 110, 48, -46, 13, 66,
                -52, 15, -91, 70, 20, 118, 67, 109, 28, -56, 74, -106, -51, 38, 38, -12
            ),
            R.mipmap.mt_launcher_artwork to byteArrayOf(
                93, 28, 63, -95, 120, -59, 12, 73, 37, -83, -82, 104, -101, -8, 117, -81,
                -57, -4, 105, -60, -109, 107, 62, 89, 18, 45, 113, -102, -14, 98, -58, 100
            )
        )

        for ((resourceId, expected) in protectedArtwork) {
            val digest = MessageDigest.getInstance("SHA-256")
            resources.openRawResource(resourceId).use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            requireDigest(digest.digest(), expected)
        }
    }

    private fun requireDigest(actual: ByteArray, expected: ByteArray) {
        if (!MessageDigest.isEqual(actual, expected)) {
            throw SecurityException("Application artwork validation failed")
        }
    }
}
