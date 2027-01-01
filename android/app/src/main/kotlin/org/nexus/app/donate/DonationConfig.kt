package org.nexus.app.donate

import org.nexus.app.BuildConfig

/** Where donations go. After a change, [DonationIntegrity] needs the new digest, or nothing is offered. */
object DonationConfig {
    /** From `donation.upiId` in android/local.properties, which is not in git. Without it nothing is offered. */
    const val UPI_ID = BuildConfig.UPI_ID
    const val PAYEE = "NEXUS"
    const val SPONSORS_URL = "https://github.com/sponsors/wwwdjgamer07-oss"
}
