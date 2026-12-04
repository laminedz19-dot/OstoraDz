package dz.ostoradz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationCodesTest {
    @Test fun `suffix has 12 chars in three groups`() {
        val s = ActivationCodes.newSuffix()
        assertTrue(s.matches(Regex("^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$")))
        assertEquals(14, s.length)
    }

    @Test fun `no ambiguous characters and codes are unique`() {
        val all = (1..500).map { ActivationCodes.newSuffix() }
        assertTrue(all.none { it.any { c -> c in "0O1I" } })
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun `full code fits the redemption regex`() {
        val code = "OST-ANN-" + ActivationCodes.newSuffix()
        assertTrue(code.matches(Regex("^[A-Z0-9_\\-]{6,32}$")))
    }
}
