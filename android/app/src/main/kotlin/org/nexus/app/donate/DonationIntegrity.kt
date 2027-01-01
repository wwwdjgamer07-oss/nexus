package org.nexus.app.donate

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.nexus.app.BuildConfig
import java.security.MessageDigest

/**
 * Keeps official signed releases from being repackaged with somebody else's donation target by changing one string.
 * It cannot stop everybody: the source is open (AGPLv3), and whoever rebuilds the app can remove this check too.
 * Only the signature of the APK proves where it came from, so get Nexus from GitHub Releases.
 */
object DonationIntegrity {
    /** SHA-256 of "upiId|payee|sponsorsUrl". */
    private const val TARGET = "6d58812ad6766acd98d8eeb9b87509984c7a01c406171be2b79fb96f90aac61e"

    /** SHA-256 of the certificate that signs official releases. */
    private const val CERTIFICATE = "6d619ed3b56b66411af0bd71962fcf4363f28661ddd9a07d0d7375cc6e563dce"

    fun isIntact(context: Context) =
        isOfficialTarget(DonationConfig.UPI_ID, DonationConfig.PAYEE, DonationConfig.SPONSORS_URL) &&
            (BuildConfig.DEBUG || isOfficialSigner(signers(context)))

    fun isOfficialTarget(upiId: String, payee: String, sponsorsUrl: String) = sha256("$upiId|$payee|$sponsorsUrl".toByteArray()) == TARGET

    /** Exactly one: a second signature could hide behind the real one. */
    fun isOfficialSigner(certificates: List<ByteArray>) = certificates.map(::sha256) == listOf(CERTIFICATE)

    @SuppressLint("PackageManagerGetSignatures") // All signatures are compared, and there is nothing else before Android 9.
    @Suppress("DEPRECATION")
    private fun signers(context: Context): List<ByteArray> = try {
        val packages = context.packageManager
        val found = if (Build.VERSION.SDK_INT >= 28) packages.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners
        else packages.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        found.orEmpty().map { it.toByteArray() }
    } catch (_: PackageManager.NameNotFoundException) {
        emptyList()
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}
