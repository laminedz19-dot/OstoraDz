package dz.ostoradz.app.data

import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeacherProfileTrialTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun profile(status: String, createdAgoMs: Long) = TeacherProfile(
        subscriptionStatus = status,
        createdAt = Timestamp(Date(now - createdAgoMs))
    )

    @Test fun `fresh trial has 7 days`() {
        assertEquals(7, profile("TRIAL", 0).trialDaysRemaining(now))
    }

    @Test fun `partial days round up`() {
        assertEquals(4, profile("TRIAL", 3 * day + 3_600_000).trialDaysRemaining(now))
    }

    @Test fun `trial expires after 7 days`() {
        val p = profile("TRIAL", 7 * day)
        assertEquals(0, p.trialDaysRemaining(now))
        assertFalse(p.isTrialActive(now))
        assertFalse(profile("TRIAL", 30 * day).hasProAccess(isAdmin = false, nowMillis = now))
    }

    @Test fun `missing createdAt defaults to full trial`() {
        assertEquals(TeacherProfile.TRIAL_DAYS, TeacherProfile(subscriptionStatus = "TRIAL").trialDaysRemaining(now))
    }

    @Test fun `free profile never gets trial access`() {
        val p = profile("FREE", 0)
        assertFalse(p.isTrialActive(now))
        assertFalse(p.hasProAccess(isAdmin = false, nowMillis = now))
    }

    @Test fun `active subscription and admin always have pro access`() {
        assertTrue(profile("ACTIVE", 100 * day).hasProAccess(isAdmin = false, nowMillis = now))
        assertTrue(profile("FREE", 100 * day).hasProAccess(isAdmin = true, nowMillis = now))
    }
}
