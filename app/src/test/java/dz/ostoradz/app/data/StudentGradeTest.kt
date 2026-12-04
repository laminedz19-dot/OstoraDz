package dz.ostoradz.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StudentGradeTest {
    @Test fun `term average follows official formula`() {
        // (10 + 12 + 2*14) / 4 = 12.5
        val g = StudentGrade(continuousEval = 10.0, testScore = 12.0, examScore = 14.0)
        assertEquals(12.5, g.computeTermAverage(), 1e-9)
    }

    @Test fun `exam counts double`() {
        val g = StudentGrade(continuousEval = 0.0, testScore = 0.0, examScore = 20.0)
        assertEquals(10.0, g.computeTermAverage(), 1e-9)
    }

    @Test fun `average is clamped to 0 and 20`() {
        assertEquals(20.0, StudentGrade(continuousEval = 40.0, testScore = 40.0, examScore = 40.0).computeTermAverage(), 1e-9)
        assertEquals(0.0, StudentGrade(continuousEval = -5.0, testScore = -5.0, examScore = -5.0).computeTermAverage(), 1e-9)
    }

    @Test fun `all zeros gives zero`() {
        assertEquals(0.0, StudentGrade().computeTermAverage(), 1e-9)
    }
}
