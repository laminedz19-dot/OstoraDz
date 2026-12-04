package dz.ostoradz.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceRecordTest {
    @Test fun `perfect attendance`() {
        // attendance 20; raw = 16*0.4 + 14*0.4 + 20*0.2 = 16.0
        val r = AttendanceRecord(absencesCount = 0, latesCount = 0, participationPoints = 14, behaviorScore = 16)
        assertEquals(16.0, r.computeContinuousEvalScore(), 1e-9)
    }

    @Test fun `absences and lates lower the score and result is rounded to half points`() {
        // attendance = 20 - 2*1.5 - 2*0.5 = 16; raw = 6.4 + 5.6 + 3.2 = 15.2 -> 15.0
        val r = AttendanceRecord(absencesCount = 2, latesCount = 2, participationPoints = 14, behaviorScore = 16)
        assertEquals(15.0, r.computeContinuousEvalScore(), 1e-9)
    }

    @Test fun `score never goes below zero`() {
        val r = AttendanceRecord(absencesCount = 100, latesCount = 100, participationPoints = 0, behaviorScore = 0)
        assertEquals(0.0, r.computeContinuousEvalScore(), 1e-9)
    }
}
