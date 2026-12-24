package pt.mataventuras.app.ui.text

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.play.Paint
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.SessionDirector
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode
import pt.mataventuras.domain.text.TextId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhrasesTest {
    private val packs =
        requireNotNull(File("src/main/res").listFiles { file -> File(file, "strings.xml").exists() })
            .associate { it.name to strings(it) }

    /** Every translated string of a pack, by name. */
    private fun strings(folder: File): Map<String, String> =
        requireNotNull(folder.listFiles { file -> file.extension == "xml" })
            .flatMap { file ->
                val nodes =
                    DocumentBuilderFactory
                        .newInstance()
                        .newDocumentBuilder()
                        .parse(
                            file,
                        ).getElementsByTagName("string")
                List(nodes.length) { nodes.item(it) as Element }
            }.filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }

    @Test
    fun everyPackHasEveryText() {
        val base = packs.getValue("values")
        assertEquals(
            setOf("values", "values-pt-rPT", "values-pt-rBR", "values-en", "values-es", "values-fr"),
            packs.keys,
        )
        packs.forEach { (name, texts) -> assertEquals(name, base.keys, texts.keys) }
        assertEquals("the default pack is european portuguese", base, packs.getValue("values-pt-rPT"))
    }

    /** An ordinary space would let the mark start a line of its own. */
    @Test
    fun frenchKeepsItsMarksWithTheWord() {
        val loose = packs.getValue("values-fr").filterValues { Regex(" [?!:;%]( |$|%)").containsMatchIn(it) }
        assertEquals(emptyMap<String, String>(), loose)
    }

    /** The lessons of this pack pay in reais. */
    @Test
    fun theMoneySkillNamesTheMoneyOfThePack() {
        assertTrue(PlayLanguage.PT_BR.price(100).startsWith("R$"))
        assertTrue(packs.getValue("values-pt-rBR").getValue("module_money").startsWith("Reais"))
    }

    @Test
    fun everyTranslationTakesTheSameArguments() {
        val slot = Regex("%(\\d+\\$)?[sd]")
        packs.forEach { (name, texts) ->
            texts.forEach { (id, text) ->
                val wanted =
                    slot
                        .findAll(packs.getValue("values").getValue(id))
                        .map { it.value }
                        .sorted()
                        .toList()
                assertEquals(
                    "$name $id",
                    wanted,
                    slot
                        .findAll(text)
                        .map { it.value }
                        .sorted()
                        .toList(),
                )
            }
        }
    }

    @Test
    fun noPackKeepsTheTextOfAnother() {
        val base = packs.getValue("values")
        listOf("values-en", "values-es", "values-fr").forEach { name ->
            // A language is listed under its own name, and short Spanish lines can equal the Portuguese ones.
            val same =
                packs.getValue(name).filter { (id, text) ->
                    text == base[id] && text.count(Char::isLetter) > 24 && !id.startsWith("lang_")
                }
            assertEquals("$name still in Portuguese", emptyMap<String, String>(), same)
        }
    }

    @Test
    fun everyValueOfTheDomainHasAName() {
        assertEquals(TextId.entries.toSet(), PHRASES.keys)
        assertEquals(PlayCategory.entries.toSet(), CATEGORY_NAMES.keys)
        assertEquals(LearningModule.entries.toSet(), SKILL_NAMES.keys)
        assertEquals(Mascot.entries.toSet(), MASCOT_NAMES.keys)
        assertEquals(BadgeCode.entries.toSet(), BADGE_NAMES.keys)
        assertEquals(BadgeCode.entries.toSet(), BADGE_HOW.keys)
        assertEquals(AvatarCode.entries.toSet(), AVATAR_NAMES.keys)
        assertEquals(GeometricShape.entries.toSet(), SHAPE_NAMES.keys)
        assertEquals(Paint.entries.toSet(), PAINT_NAMES.keys)
    }

    @Test
    fun noQuestionShowsAnUnfilledSlotInAnyLanguage() {
        PlayLanguage.entries.forEach { language ->
            RuntimeEnvironment.setQualifiers("+" + QUALIFIERS.getValue(language))
            val resources = RuntimeEnvironment.getApplication().resources
            AgeBand.entries.flatMap(PlayCategory::forAge).forEach { category ->
                val director = SessionDirector(category, language)
                repeat(60) {
                    val question = director.next()
                    listOf(question.prompt, question.spoken).map(resources::phrase).forEach { line ->
                        assertTrue("$language ${question.game}: $line", line.isNotBlank() && '%' !in line)
                    }
                }
            }
        }
    }

    private companion object {
        val QUALIFIERS =
            mapOf(
                PlayLanguage.PT_PT to "pt-rPT",
                PlayLanguage.PT_BR to "pt-rBR",
                PlayLanguage.EN to "en",
                PlayLanguage.ES to "es",
                PlayLanguage.FR to "fr",
            )
    }
}
