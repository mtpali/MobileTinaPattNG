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
                -51, 0, -44, 46, -19, 33, -60, 121, 14, -108, -50, 125, -67, 98, 116, 3,
                4, -37, -50, 49, -62, 91, -56, -53, 42, -60, -110, -67, 74, -107, -45, -77
            ),
            R.drawable.yellow to byteArrayOf(
                33, 57, -104, -118, 126, 34, -125, -110, -104, -10, 121, -111, -58, 107, -12, -33,
                -2, 14, 126, 57, -65, 39, 106, -13, 57, -34, 127, 122, -54, 62, -35, 103
            ),
            R.drawable.blue to byteArrayOf(
                99, -19, 87, -14, -118, 102, -29, 97, -38, -89, 71, 19, 82, 83, -40, -48,
                122, -74, 18, -97, 70, -58, 123, 35, -47, 74, -113, -45, -105, -12, -83, -72
            ),
            R.drawable.red to byteArrayOf(
                -71, 50, 80, -58, -60, 37, -70, 7, 34, -8, 48, 125, 19, 94, -75, 48,
                -11, -43, 77, -38, -5, -126, 96, -32, 111, 60, 42, 36, 124, -17, 28, 84
            ),
            R.drawable.stop to byteArrayOf(
                -121, -20, 80, 76, -36, 60, 122, -61, 40, 126, 50, 20, 15, 58, 86, 73,
                -33, -115, 33, 98, -25, 49, 46, 117, 42, -121, 72, -52, 80, -125, 28, 46
            ),
            R.drawable.fab to byteArrayOf(
                -35, 66, -58, 2, 50, -60, 94, -121, -53, 0, -101, 31, 65, -107, -97, 120,
                89, 88, -32, -14, 126, 24, 11, -119, -66, 70, -1, -122, 53, -97, -28, -108
            ),
            R.drawable.auto to byteArrayOf(
                5, 86, -105, -113, -42, -21, 122, 32, -79, -30, 61, 53, 90, -41, 12, -18,
                -75, 1, 22, 0, -38, -73, -18, 19, -54, -48, 90, 82, 4, -94, -19, 126
            ),
            R.drawable.nav to byteArrayOf(
                -71, 62, -92, -108, -21, 81, 125, -97, -23, 64, -25, 120, 13, -46, -22, -75,
                -114, -43, -3, 57, -108, -10, -35, -121, 97, 20, -72, -92, -37, 64, 57, -56
            ),
            R.mipmap.mt_launcher_artwork to byteArrayOf(
                -59, -68, 85, 22, 18, 43, 41, 65, -63, 70, 31, -86, -26, 61, 87, 38,
                41, 52, -31, 33, -55, -42, -15, -79, -61, 61, 76, -64, -57, -66, 44, -97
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
