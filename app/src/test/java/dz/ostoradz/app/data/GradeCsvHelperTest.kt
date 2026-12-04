package dz.ostoradz.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GradeCsvHelperTest {
    private fun parse(text: String) = GradeCsvHelper.parseCsvText(text, "4م1", "4AM", "T1")

    @Test fun `compact semicolon format with decimal comma`() {
        val r = parse("سارة;12,5;13;15;ممتازة")
        assertEquals(1, r.size)
        with(r[0]) {
            assertEquals("سارة", studentName)
            assertEquals(12.5, continuousEval, 1e-9)
            assertEquals(13.0, testScore, 1e-9)
            assertEquals(15.0, examScore, 1e-9)
            assertEquals("ممتازة", observation)
            assertEquals("4م1", classGroup)
        }
    }

    @Test fun `header row and blank lines are skipped, BOM is removed`() {
        val r = parse("\uFEFFالاسم,التقويم,الفرض,الاختبار\n\nأحمد,10,11,12\n")
        assertEquals(1, r.size)
        assertEquals("أحمد", r[0].studentName)
    }

    @Test fun `scores are clamped to 0-20`() {
        val r = parse("x,25,-3,20")
        assertEquals(20.0, r[0].continuousEval, 1e-9)
        assertEquals(0.0, r[0].testScore, 1e-9)
        assertEquals(20.0, r[0].examScore, 1e-9)
    }

    @Test fun `full exported format keeps class and level`() {
        val r = parse("علي,3م2,3AM,T2,10,11,12,11.5,جيد")
        with(r[0]) {
            assertEquals("3م2", classGroup)
            assertEquals("3AM", level)
            assertEquals(12.0, examScore, 1e-9)
            assertEquals("جيد", observation)
        }
    }

    @Test fun `name only row is accepted with zero scores`() {
        val r = parse("مريم")
        assertEquals(1, r.size)
        assertEquals(0.0, r[0].continuousEval, 1e-9)
    }
}
