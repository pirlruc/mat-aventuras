package pt.mataventuras.domain.parent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.domain.model.LearningModule

class ClassroomReportTest {
    @Test
    fun csvKeepsAnEmptyChildAndQuotesCommas() {
        val empty = ClassroomChild("Ana", emptyList())
        val played =
            ClassroomChild(
                "Rui, \"R\"",
                listOf(
                    MasteryCell(LearningModule.ADDITION, EssentialTopic.ADDITION, MasteryBand.FROM_80, 4, 1),
                ),
            )
        val csv = classroomCsv(listOf(empty, played))
        assertTrue(csv.startsWith("name,module,band,hits,misses\n"))
        assertTrue(csv.contains("Ana,,,0,0"))
        assertTrue(csv.contains("\"Rui, \"\"R\"\"\",ADDITION,FROM_80,4,1"))
        assertEquals(3, csv.lines().size)
    }

    @Test
    fun aNameThatStartsAFormulaIsNeutralised() {
        listOf("=1+1", "+351 912", "-5", "@SUM(A1)", "  =1", "\"=1", "'=1").forEach { name ->
            val field = csvField(name).removePrefix("\"")
            assertTrue("$name became $field", field.startsWith("'"))
        }
        listOf("\tAna", "\rAna", "\nAna", "\n=1").forEach { name ->
            assertTrue(csvField(name).removePrefix("\"").startsWith("'"))
        }
    }

    @Test
    fun anOrdinaryNameIsUntouchedAndALineBreakIsQuoted() {
        assertEquals("Ana-Rita", csvField("Ana-Rita"))
        assertEquals("", csvField(""))
        assertEquals("\"a\rb\"", csvField("a\rb"))
        assertEquals("\"a\nb\"", csvField("a\nb"))
    }

    @Test
    fun hitsAndMissesStayNumbers() {
        val cell = MasteryCell(LearningModule.ORDER, EssentialTopic.NATURAL_NUMBERS, MasteryBand.BELOW_50, 0, 12)
        assertTrue(classroomCsv(listOf(ClassroomChild("Ana", listOf(cell)))).endsWith("Ana,ORDER,BELOW_50,0,12"))
    }
}
