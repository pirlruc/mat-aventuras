package pt.mataventuras.app.ui.art

import pt.mataventuras.app.R
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode

/** Picture on each category tile. */
internal val CATEGORY_PICTURES: Map<PlayCategory, Int> =
    mapOf(
        PlayCategory.YOUNG_NUMBERS to R.drawable.category_young_numbers,
        PlayCategory.YOUNG_SHAPES to R.drawable.category_young_shapes,
        PlayCategory.YOUNG_LOGIC to R.drawable.category_young_logic,
        PlayCategory.YOUNG_MEMORY to R.drawable.category_young_memory,
        PlayCategory.YOUNG_LETTERS to R.drawable.category_young_letters,
        PlayCategory.OLDER_NUMBERS to R.drawable.category_older_numbers,
        PlayCategory.OLDER_TIMES to R.drawable.category_older_times,
        PlayCategory.OLDER_LIFE to R.drawable.category_older_life,
        PlayCategory.OLDER_LOGIC to R.drawable.category_older_logic,
        PlayCategory.OLDER_WORDS to R.drawable.category_older_words,
    )

/** Picture of each friend. */
internal val MASCOT_PICTURES: Map<Mascot, Int> =
    mapOf(
        Mascot.SPEEDY_HEDGEHOG to R.drawable.mascot_speedy_hedgehog,
        Mascot.HERO_PUP to R.drawable.mascot_hero_pup,
        Mascot.PINK_PIGLET to R.drawable.mascot_pink_piglet,
        Mascot.BRAVE_PLUMBER to R.drawable.mascot_brave_plumber,
        Mascot.MISCHIEVOUS_ALIEN to R.drawable.mascot_mischievous_alien,
    )

/** Picture of each badge. */
internal val BADGE_PICTURES: Map<BadgeCode, Int> =
    mapOf(
        BadgeCode.FIRST_STEPS to R.drawable.badge_first_steps,
        BadgeCode.STAR_COUNTER to R.drawable.badge_star_counter,
        BadgeCode.SHAPE_MASTER to R.drawable.badge_shape_master,
        BadgeCode.QUICK_CALCULATOR to R.drawable.badge_quick_calculator,
        BadgeCode.STAR_OF_THE_DAY to R.drawable.badge_star_of_the_day,
        BadgeCode.MARATHONER to R.drawable.badge_marathoner,
    )

/** Picture of each avatar. */
internal val AVATAR_PICTURES: Map<AvatarCode, Int> =
    mapOf(
        AvatarCode.STARTER to R.drawable.avatar_starter,
        AvatarCode.RUNNER to R.drawable.avatar_runner,
        AvatarCode.ASTRONAUT to R.drawable.avatar_astronaut,
        AvatarCode.CAPTAIN to R.drawable.avatar_captain,
        AvatarCode.LEGEND to R.drawable.avatar_legend,
    )
