package pt.mataventuras.app.ui.text

import pt.mataventuras.app.R
import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.parent.EssentialTopic
import pt.mataventuras.domain.parent.MasteryBand
import pt.mataventuras.domain.play.Paint
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode

/** Names of the categories. */
internal val CATEGORY_NAMES: Map<PlayCategory, Int> =
    mapOf(
        PlayCategory.YOUNG_NUMBERS to R.string.category_young_numbers,
        PlayCategory.YOUNG_SHAPES to R.string.category_young_shapes,
        PlayCategory.YOUNG_LOGIC to R.string.category_young_logic,
        PlayCategory.YOUNG_MEMORY to R.string.category_young_memory,
        PlayCategory.YOUNG_LETTERS to R.string.category_young_letters,
        PlayCategory.OLDER_NUMBERS to R.string.category_older_numbers,
        PlayCategory.OLDER_TIMES to R.string.category_older_times,
        PlayCategory.OLDER_LIFE to R.string.category_older_life,
        PlayCategory.OLDER_LOGIC to R.string.category_older_logic,
        PlayCategory.OLDER_WORDS to R.string.category_older_words,
    )

/** Names of the skills in the parent report. */
internal val SKILL_NAMES: Map<LearningModule, Int> =
    mapOf(
        LearningModule.COUNTING to R.string.module_counting,
        LearningModule.SHAPES to R.string.module_shapes,
        LearningModule.NUMBERS to R.string.module_numbers,
        LearningModule.ADDITION to R.string.module_addition,
        LearningModule.SUBTRACTION to R.string.module_subtraction,
        LearningModule.MULTIPLICATION to R.string.module_multiplication,
        LearningModule.DIVISION to R.string.module_division,
        LearningModule.LOGIC to R.string.module_logic,
        LearningModule.MEMORY to R.string.module_memory,
        LearningModule.LETTERS to R.string.module_letters,
        LearningModule.WORDS to R.string.module_words,
        LearningModule.ODD_ONE to R.string.module_odd_one,
        LearningModule.SIZE to R.string.module_size,
        LearningModule.PATTERNS to R.string.module_patterns,
        LearningModule.SORT to R.string.module_sort,
        LearningModule.DOTS to R.string.module_dots,
        LearningModule.CLAPS to R.string.module_claps,
        LearningModule.SHADOW to R.string.module_shadow,
        LearningModule.CLOCK to R.string.module_clock,
        LearningModule.MONEY to R.string.module_money,
        LearningModule.FRACTION to R.string.module_fraction,
        LearningModule.ORDER to R.string.module_order,
        LearningModule.WORD_PROBLEM to R.string.module_word_problem,
        LearningModule.TANGRAM to R.string.module_tangram,
        LearningModule.SPELL to R.string.module_spell,
    )

/** Names of the friends. */
internal val MASCOT_NAMES: Map<Mascot, Int> =
    mapOf(
        Mascot.SPEEDY_HEDGEHOG to R.string.mascot_speedy_hedgehog,
        Mascot.HERO_PUP to R.string.mascot_hero_pup,
        Mascot.PINK_PIGLET to R.string.mascot_pink_piglet,
        Mascot.BRAVE_PLUMBER to R.string.mascot_brave_plumber,
        Mascot.MISCHIEVOUS_ALIEN to R.string.mascot_mischievous_alien,
    )

/** Names of the badges. */
internal val BADGE_NAMES: Map<BadgeCode, Int> =
    mapOf(
        BadgeCode.FIRST_STEPS to R.string.badge_first_steps,
        BadgeCode.STAR_COUNTER to R.string.badge_star_counter,
        BadgeCode.SHAPE_MASTER to R.string.badge_shape_master,
        BadgeCode.QUICK_CALCULATOR to R.string.badge_quick_calculator,
        BadgeCode.STAR_OF_THE_DAY to R.string.badge_star_of_the_day,
        BadgeCode.MARATHONER to R.string.badge_marathoner,
    )

/** How to win each badge. */
internal val BADGE_HOW: Map<BadgeCode, Int> =
    mapOf(
        BadgeCode.FIRST_STEPS to R.string.badge_first_steps_how,
        BadgeCode.STAR_COUNTER to R.string.badge_star_counter_how,
        BadgeCode.SHAPE_MASTER to R.string.badge_shape_master_how,
        BadgeCode.QUICK_CALCULATOR to R.string.badge_quick_calculator_how,
        BadgeCode.STAR_OF_THE_DAY to R.string.badge_star_of_the_day_how,
        BadgeCode.MARATHONER to R.string.badge_marathoner_how,
    )

/** Names of the avatars. */
internal val AVATAR_NAMES: Map<AvatarCode, Int> =
    mapOf(
        AvatarCode.STARTER to R.string.avatar_starter,
        AvatarCode.RUNNER to R.string.avatar_runner,
        AvatarCode.ASTRONAUT to R.string.avatar_astronaut,
        AvatarCode.CAPTAIN to R.string.avatar_captain,
        AvatarCode.LEGEND to R.string.avatar_legend,
    )

/** Curriculum topics. */
internal val TOPIC_NAMES: Map<EssentialTopic, Int> =
    mapOf(
        EssentialTopic.NATURAL_NUMBERS to R.string.topic_natural_numbers,
        EssentialTopic.ADDITION to R.string.topic_addition,
        EssentialTopic.SUBTRACTION to R.string.topic_subtraction,
        EssentialTopic.MULTIPLICATION to R.string.topic_multiplication,
        EssentialTopic.DIVISION to R.string.topic_division,
        EssentialTopic.FRACTIONS to R.string.topic_fractions,
        EssentialTopic.SHAPES to R.string.topic_shapes,
        EssentialTopic.LENGTH to R.string.topic_length,
        EssentialTopic.TIME to R.string.topic_time,
        EssentialTopic.MONEY to R.string.topic_money,
        EssentialTopic.GEOMETRY to R.string.topic_geometry,
        EssentialTopic.PATTERNS to R.string.topic_patterns,
        EssentialTopic.SOUNDS to R.string.topic_sounds,
        EssentialTopic.READING to R.string.topic_reading,
        EssentialTopic.PROBLEMS to R.string.topic_problems,
    )

/** Mastery bands. */
internal val BAND_NAMES: Map<MasteryBand, Int> =
    mapOf(
        MasteryBand.BELOW_50 to R.string.band_below_50,
        MasteryBand.FROM_50_TO_79 to R.string.band_from_50_to_79,
        MasteryBand.FROM_80 to R.string.band_from_80,
    )

/** Names of the shapes. */
internal val SHAPE_NAMES: Map<GeometricShape, Int> =
    mapOf(
        GeometricShape.CIRCLE to R.string.shape_circle,
        GeometricShape.SQUARE to R.string.shape_square,
        GeometricShape.TRIANGLE to R.string.shape_triangle,
        GeometricShape.RECTANGLE to R.string.shape_rectangle,
        GeometricShape.STAR to R.string.shape_star,
        GeometricShape.HEART to R.string.shape_heart,
        GeometricShape.DIAMOND to R.string.shape_diamond,
        GeometricShape.PENTAGON to R.string.shape_pentagon,
        GeometricShape.HEXAGON to R.string.shape_hexagon,
        GeometricShape.OVAL to R.string.shape_oval,
    )

/** Names of the colours. */
internal val PAINT_NAMES: Map<Paint, Int> =
    mapOf(
        Paint.RED to R.string.paint_red,
        Paint.BLUE to R.string.paint_blue,
        Paint.YELLOW to R.string.paint_yellow,
        Paint.GREEN to R.string.paint_green,
        Paint.ORANGE to R.string.paint_orange,
        Paint.PURPLE to R.string.paint_purple,
        Paint.PINK to R.string.paint_pink,
        Paint.BROWN to R.string.paint_brown,
    )
