package org.nexus.app.donate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode

/** From `docs/contributors/contributors.json`, which `scripts/calc_contributors.py` writes and the maintainer approves. */
data class Contributor(val github: String, val name: String, val role: String, val percent: BigDecimal, val qrFile: String, val qrSha256: String) {
    /** Paid with the official UPI code instead of a picture. */
    val isMaintainer get() = github == DonationConfig.SPONSORS_URL.substringAfterLast('/')
}

/** What [percent] of [amount] rupees is, to the paisa. */
fun shareOf(amount: String, percent: BigDecimal): String = (BigDecimal(amount) * percent).divide(BigDecimal(100), 2, RoundingMode.HALF_UP).toPlainString()

/** Verified people with a share, or null if the list is not the official one. */
fun Context.contributors(): List<Contributor>? = try {
    val bytes = assets.open("contributors.json").use { it.readBytes() }
    if (!DonationIntegrity.isOfficialList(bytes)) null
    else {
        val list = JSONObject(bytes.decodeToString()).getJSONArray("contributors")
        List(list.length(), list::getJSONObject).filter { it.getBoolean("isHumanVerified") && it.getDouble("sharePercent") > 0 }.map {
            Contributor(
                it.getString("github"), it.getString("displayName"), it.getString("role"), BigDecimal(it.getString("sharePercent")),
                it.optString("qrFile"), it.optString("qrSha256"),
            )
        }
    }
} catch (_: IOException) {
    null
} catch (_: JSONException) {
    null
}

/** The QR code they uploaded, or null if it is not the one that the maintainer approved. */
fun Context.paymentQr(contributor: Contributor): Bitmap? = try {
    val bytes = assets.open(contributor.qrFile).use { it.readBytes() }
    if (DonationIntegrity.sha256(bytes) == contributor.qrSha256) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
} catch (_: IOException) {
    null
}
