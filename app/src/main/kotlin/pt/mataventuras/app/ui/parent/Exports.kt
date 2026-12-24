package pt.mataventuras.app.ui.parent

import android.content.Context
import android.content.res.Resources
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import pt.mataventuras.app.R
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.ui.lesson.board.faceName
import pt.mataventuras.app.ui.lesson.playLanguage
import pt.mataventuras.app.ui.parts.Section
import pt.mataventuras.app.ui.text.BAND_NAMES
import pt.mataventuras.app.ui.text.SKILL_NAMES
import pt.mataventuras.app.ui.text.phrase
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.parent.ClassroomChild
import pt.mataventuras.domain.parent.classroomCsv
import pt.mataventuras.domain.parent.masteryGrid
import pt.mataventuras.domain.play.Exercise
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.Scene
import pt.mataventuras.domain.play.Worksheets

private const val PDF = "application/pdf"
private const val CSV = "text/csv"

/** Every child on one list, to take to a teacher. */
@Composable
internal fun ClassSection(
    container: AppContainer,
    children: List<ChildProfile>,
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val files = remember(resources, children) { ClassFiles(resources, container, children) }
    val csv = rememberExport(CSV, files.csv)
    val pdf = rememberExport(PDF, files.pdf)
    var asked by remember { mutableStateOf<ManagedActivityResultLauncher<String, Uri?>?>(null) }
    val title = stringResource(R.string.parent_classroom)
    Section(title) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ asked = csv }, Modifier.heightIn(min = 48.dp).testTag("class-csv")) {
                Text(stringResource(R.string.class_csv))
            }
            OutlinedButton({ asked = pdf }, Modifier.heightIn(min = 48.dp).testTag("class-pdf")) {
                Text(stringResource(R.string.class_pdf))
            }
        }
    }
    val launcher = asked ?: return
    AskFirst(
        title = stringResource(R.string.export_title),
        text = stringResource(R.string.export_warning),
        action = stringResource(R.string.export_yes),
        onCancel = { asked = null },
    ) {
        asked = null
        scope.launch { launcher.launch(if (launcher == csv) "$title.csv" else "$title.pdf") }
    }
}

/** A sheet to solve with a pencil. It holds no name and no result. */
@Composable
internal fun WorksheetButton(child: ChildProfile) {
    val resources = LocalResources.current
    val title = stringResource(R.string.worksheet_title)
    val export =
        rememberExport(PDF) { stream ->
            val sheet = Worksheets.build(child.ageGroup, System.currentTimeMillis(), resources.playLanguage())
            PdfPages.write(worksheetLines(resources, sheet), stream)
        }
    OutlinedButton({ export.launch("$title.pdf") }, Modifier.heightIn(min = 48.dp).testTag("worksheet")) {
        Text(stringResource(R.string.parent_worksheet))
    }
}

/** Asks where to save a file of type [mime] and then runs [write] away from the screen. */
@Composable
private fun rememberExport(
    mime: String,
    write: suspend (OutputStream) -> Unit,
): ManagedActivityResultLauncher<String, Uri?> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri != null) export(scope, context, uri, write)
    }
}

private fun export(
    scope: CoroutineScope,
    context: Context,
    uri: Uri,
    write: suspend (OutputStream) -> Unit,
) {
    scope.launch(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { write(it) }
    }
}

/** The two files of a class. Both read the sessions when they are written. */
private class ClassFiles(
    private val resources: Resources,
    private val container: AppContainer,
    private val children: List<ChildProfile>,
) {
    val csv: suspend (OutputStream) -> Unit = { it.write(classroomCsv(list()).toByteArray()) }
    val pdf: suspend (OutputStream) -> Unit = { PdfPages.write(classLines(resources, list()), it) }

    private suspend fun list(): List<ClassroomChild> =
        children.map { child ->
            val sessions = container.repository.sessionsFor(child.id)
            ClassroomChild(child.name, masteryGrid(container.analytics.summarise(child.id, sessions)))
        }
}

/** One line for each child and skill. */
internal fun classLines(
    resources: Resources,
    children: List<ClassroomChild>,
): List<String> =
    listOf(resources.getString(R.string.parent_classroom), "") +
        children.flatMap { child ->
            val rows =
                child.cells.map { cell ->
                    val skill = resources.getString(SKILL_NAMES.getValue(cell.module))
                    val band = resources.getString(BAND_NAMES.getValue(cell.band))
                    "    $skill: $band (${cell.hits} / ${cell.misses})"
                }
            listOf(child.name) + rows.ifEmpty { listOf("    " + resources.getString(R.string.parent_no_play)) } + ""
        }

/** The questions with a box in front of every answer. */
internal fun worksheetLines(
    resources: Resources,
    sheet: List<Exercise>,
): List<String> =
    listOf(resources.getString(R.string.worksheet_title), "") +
        sheet.flatMapIndexed { index, exercise ->
            val picture =
                when (val scene = exercise.scene) {
                    is Scene.Big -> resources.faceName(scene.face)
                    is Scene.Grid -> scene.cells.joinToString("   ") { cell -> cell?.let(resources::faceName) ?: "___" }
                    else -> null
                }
            val answers =
                (exercise.play as Play.Choice).options.joinToString(
                    "      ",
                ) { "☐ " + resources.faceName(it) }
            listOfNotNull(
                "${index + 1}. ${resources.phrase(exercise.prompt)}",
                picture?.let { "    $it" },
                "    $answers",
                "",
            )
        }
