package pt.mataventuras.app.ui.parent

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.parent.ClassroomChild
import pt.mataventuras.domain.parent.masteryGrid
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.Worksheets

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class ExportsTest {
    @get:Rule
    val compose = createComposeRule()

    private val file = ByteArrayOutputStream()
    private val asked = mutableListOf<String>()
    private var answer: Uri? = Uri.parse("content://test/file")

    /** A file picker that answers at once. */
    private val picker =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        asked += "$input"
                        dispatchResult(requestCode, if (answer == null) 0 else -1, Intent().setData(answer))
                    }
                }
        }

    @After
    fun clear() = container().database.clearAllTables()

    private fun open(content: @Composable () -> Unit) {
        shadowOf(RuntimeEnvironment.getApplication().contentResolver)
            .registerOutputStream(Uri.parse("content://test/file"), file)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                MatAventurasTheme(AgeBand.SIX_TO_EIGHT, content = content)
            }
        }
    }

    @Test
    fun theClassListIsWrittenOnlyAfterTheWarning() {
        val child = child("Ana")
        runBlocking {
            container().repository.saveSession(LearningSession(0, child.id, LearningModule.COUNTING, 9, 1, 1_000, 1))
        }
        open { ClassSection(container(), listOf(child)) }
        compose.onNodeWithTag("class-csv").performClick()
        compose.onNodeWithTag("ask-no").performClick()
        assertEquals(emptyList<String>(), asked)
        compose.onNodeWithTag("class-csv").performClick()
        compose.onNodeWithTag("ask-yes").performClick()
        compose.waitUntil(10_000) { "Ana" in file.toString() }
        assertTrue(asked.single().endsWith(".csv"))
    }

    @Test
    fun theClassListIsAlsoAPdf() {
        answer = null
        open { ClassSection(container(), listOf(child("Ana"))) }
        compose.onNodeWithTag("class-pdf").performClick()
        compose.onNodeWithTag("ask-yes").performClick()
        compose.waitForIdle()
        assertTrue(asked.single().endsWith(".pdf"))
    }

    @Test
    fun aClosedFilePickerWritesNothing() {
        answer = null
        open { WorksheetButton(child()) }
        compose.onNodeWithTag("worksheet").performClick()
        compose.waitForIdle()
        assertEquals(1, asked.size)
        assertEquals(0, file.size())
    }

    @Test
    fun aWorksheetHasEveryQuestionAndNoAnswerMarked() {
        val resources = RuntimeEnvironment.getApplication().resources
        AgeBand.entries.forEach { age ->
            val sheet = Worksheets.build(age, 9L, PlayLanguage.PT_PT)
            val lines = worksheetLines(resources, sheet)
            assertEquals(sheet.size, lines.count { it.firstOrNull()?.isDigit() == true })
            assertEquals(sheet.size, lines.count { it.trim().startsWith("☐") })
        }
    }

    @Test
    fun aChildWhoHasNotPlayedIsStillOnTheList() {
        val resources = RuntimeEnvironment.getApplication().resources
        val lines = classLines(resources, listOf(ClassroomChild("Rui", emptyList())))
        assertTrue("Rui" in lines)
        val played = listOf(LearningSession(0, 1, LearningModule.COUNTING, 9, 1, 1_000, 1))
        val cells = masteryGrid(container().analytics.summarise(1, played))
        assertTrue(classLines(resources, listOf(ClassroomChild("Ana", cells))).any { it.endsWith("(9 / 1)") })
        assertTrue(lines.any { it.startsWith("    ") })
    }

    @Test
    fun longLinesWrapAndAFullPageStartsAnother() {
        val fits = { line: String -> line.length <= 12 }
        val pages = PdfPages.pagesOf(listOf("    one two three four", "x".repeat(20)), fits)
        assertEquals(listOf("    one two", "    three", "    four", "x".repeat(20)), pages.single())
        assertEquals(2, PdfPages.pagesOf(List(PdfPages.linesPerPage + 1) { "$it" }, fits).size)
    }
}
