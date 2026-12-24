package pt.mataventuras.domain.parent

/**
 * One child on the teacher dashboard. [cells] is that child's mastery grid.
 */
data class ClassroomChild(
    val name: String,
    val cells: List<MasteryCell>,
)

/**
 * CSV of every child's mastery cells. A child with no cells still gets a row.
 */
fun classroomCsv(children: List<ClassroomChild>): String {
    val header = "name,module,band,hits,misses"
    val rows =
        children.flatMap { child ->
            if (child.cells.isEmpty()) {
                listOf("${csvField(child.name)},,,0,0")
            } else {
                child.cells.map { cell ->
                    listOf(
                        csvField(child.name),
                        cell.module.name,
                        cell.band.name,
                        cell.hits.toString(),
                        cell.misses.toString(),
                    ).joinToString(",")
                }
            }
        }
    return (listOf(header) + rows).joinToString("\n")
}

/**
 * One CSV text field (APP-SHEET-001). A spreadsheet runs a cell that starts
 * with one of [FORMULA_STARTS], so such a value gets a leading apostrophe.
 */
internal fun csvField(value: String): String {
    val start = value.trimStart { it in SKIPPED_BEFORE_FORMULA }.firstOrNull()
    val broken = value.firstOrNull() in LINE_STARTS
    val safe = if (broken || start in FORMULA_STARTS) "'$value" else value
    if (safe.none { it in QUOTED }) return safe
    return safe.replace(QUOTE, QUOTE + QUOTE).let { QUOTE + it + QUOTE }
}

private const val QUOTE: String = """""""
private val FORMULA_STARTS: Set<Char> = setOf('=', '+', '-', '@')
private val LINE_STARTS: Set<Char> = setOf('\t', '\r', '\n')
private val SKIPPED_BEFORE_FORMULA: Set<Char> = setOf(' ', '"', '\'') + LINE_STARTS
private val QUOTED: Set<Char> = setOf(',', '"', '\r', '\n')
