package org.nexus.app

import java.io.File
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.nexus.app.donate.Contributor
import org.nexus.app.donate.DonationConfig.PAYEE
import org.nexus.app.donate.DonationConfig.SPONSORS_URL
import org.nexus.app.donate.DonationConfig.UPI_ID
import org.nexus.app.donate.DonationIntegrity.isOfficialList
import org.nexus.app.donate.DonationIntegrity.isOfficialSigner
import org.nexus.app.donate.DonationIntegrity.isOfficialTarget
import org.nexus.app.donate.DonationIntegrity.sha256
import org.nexus.app.donate.shareOf
import org.nexus.app.donate.upiAmount
import org.nexus.app.donate.upiReference
import org.nexus.app.donate.upiUri

class DonationTest {
    /** Skipped where android/local.properties has no UPI ID. */
    @Test
    fun theRealTargetIsAccepted() {
        assumeTrue(UPI_ID.isNotEmpty())
        assertTrue(isOfficialTarget(UPI_ID, PAYEE, SPONSORS_URL))
    }

    @Test
    fun aChangedTargetOrSignerIsRejected() {
        assertFalse(isOfficialTarget("", PAYEE, SPONSORS_URL))
        assertFalse(isOfficialTarget("x$UPI_ID", PAYEE, SPONSORS_URL))
        assertFalse(isOfficialTarget(UPI_ID, "NEXU5", SPONSORS_URL))
        assertFalse(isOfficialTarget(UPI_ID, PAYEE, "$SPONSORS_URL-2"))
        assertFalse(isOfficialSigner(emptyList()))
        assertFalse(isOfficialSigner(listOf(ByteArray(900) { 1 })))
    }

    /** Fails if the list or a QR code changed without `scripts/calc_contributors.py`. */
    @Test
    fun onlyTheOfficialContributorsAreShown() {
        val folder = File("../../docs/contributors")
        val list = File(folder, "contributors.json").readBytes()
        assertTrue(isOfficialList(list))
        assertFalse(isOfficialList(list + 32))
        assertFalse(isOfficialList(list.decodeToString().replace("wwwdjgamer07-oss", "somebody-else").toByteArray()))
        fun values(key: String) = Regex("\"$key\": \"?([^\",\n]+)").findAll(list.decodeToString()).map { it.groupValues[1] }.toList()
        assertEquals(0, BigDecimal(100).compareTo(values("sharePercent").sumOf(::BigDecimal)))
        assertEquals(values("qrSha256"), values("qrFile").map { sha256(File(folder, it).readBytes()) })
        assertTrue(Contributor(values("github").first(), "", "", BigDecimal.TEN, "", "").isMaintainer)
    }

    @Test
    fun amountsFollowTheShare() {
        assertEquals("100.00", shareOf("500", BigDecimal("20.0")))
        assertEquals("33.30", shareOf("99.99", BigDecimal("33.3")))
        assertEquals("100000.00", shareOf("100000.00", BigDecimal("100.0")))
        assertNull("less than a paisa cannot be paid", upiAmount(shareOf("1", BigDecimal("0.1"))))
    }

    @Test
    fun everyPaymentHasItsOwnReference() {
        assertEquals(1_000, List(1_000) { upiReference(it.toLong()) }.toSet().size)
        assertTrue(Regex("NEX-5-[0-9a-f]{4}").matches(upiReference(5)))
        assertNotEquals(List(8) { upiReference(5) }.toSet().size, 1)
        assertEquals(
            "upi://pay?pa=$UPI_ID&pn=NEXUS&am=75.50&cu=INR&tr=NEX-5-abcd&tn=Thanks%20%26pa%3Dme%20%F0%9F%91%8B",
            upiUri(upiAmount("75.5")!!, " Thanks &pa=me 👋", "NEX-5-abcd"),
        )
        assertEquals("100000.00", upiAmount("100000"))
        for (bad in listOf("", "0", "0.00", "-5", "1.234", "100000.01", "1e3", "5,0", "५", "50&pa=x")) assertNull(bad, upiAmount(bad))
    }
}
