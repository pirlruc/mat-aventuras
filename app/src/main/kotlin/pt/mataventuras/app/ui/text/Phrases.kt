package pt.mataventuras.app.ui.text

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import pt.mataventuras.app.R
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** String of each id. A test checks that none is missing in any pack. */
internal val PHRASES: Map<TextId, Int> =
    mapOf(
        TextId.PLAIN to R.string.play_plain,
        TextId.YES to R.string.play_yes,
        TextId.NO to R.string.play_no,
        TextId.EVEN to R.string.play_even,
        TextId.ODD to R.string.play_odd,
        TextId.COUNT_ASK to R.string.play_count_ask,
        TextId.COUNT_MATCH to R.string.play_count_match,
        TextId.COUNT_MATCH_ONE to R.string.play_count_match_one,
        TextId.COUNT_MORE to R.string.play_count_more,
        TextId.COUNT_FEWER to R.string.play_count_fewer,
        TextId.NUMBER_FIND to R.string.play_number_find,
        TextId.NUMBER_FIND_ALL to R.string.play_number_find_all,
        TextId.NUMBER_AFTER to R.string.play_number_after,
        TextId.NUMBER_BEFORE to R.string.play_number_before,
        TextId.NUMBER_BIGGEST to R.string.play_number_biggest,
        TextId.NUMBER_SMALLEST to R.string.play_number_smallest,
        TextId.SEQUENCE_NEXT to R.string.play_sequence_next,
        TextId.SEQUENCE_GAP to R.string.play_sequence_gap,
        TextId.ORDER_UP to R.string.play_order_up,
        TextId.ORDER_DOWN to R.string.play_order_down,
        TextId.ORDER_DOTS to R.string.play_order_dots,
        TextId.SORT_EVEN to R.string.play_sort_even,
        TextId.SUM_SAY to R.string.play_sum_say,
        TextId.SUM_PICTURE to R.string.play_sum_picture,
        TextId.PART_SAY to R.string.play_part_say,
        TextId.MINUS_SAY to R.string.play_minus_say,
        TextId.TAKE_AWAY to R.string.play_take_away,
        TextId.TIMES_SAY to R.string.play_times_say,
        TextId.FACTOR_SAY to R.string.play_factor_say,
        TextId.ARRAY_ASK to R.string.play_array_ask,
        TextId.DIVIDE_SAY to R.string.play_divide_say,
        TextId.SHARE_ASK to R.string.play_share_ask,
        TextId.TRUE_ASK to R.string.play_true_ask,
        TextId.HALF_OF to R.string.play_half_of,
        TextId.THIRD_OF to R.string.play_third_of,
        TextId.QUARTER_OF to R.string.play_quarter_of,
        TextId.PIE_HALF to R.string.play_pie_half,
        TextId.PIE_THIRD to R.string.play_pie_third,
        TextId.PIE_QUARTER to R.string.play_pie_quarter,
        TextId.PIE_THREE_QUARTERS to R.string.play_pie_three_quarters,
        TextId.PIE_MORE to R.string.play_pie_more,
        TextId.SUDOKU_ONE to R.string.play_sudoku_one,
        TextId.SUDOKU_FILL to R.string.play_sudoku_fill,
        TextId.PUZZLE_ASK to R.string.play_puzzle_ask,
        TextId.CIPHER_NUMBER to R.string.play_cipher_number,
        TextId.CIPHER_WORD to R.string.play_cipher_word,
        TextId.SOUP_WORDS to R.string.play_soup_words,
        TextId.SOUP_SHAPES to R.string.play_soup_shapes,
        TextId.PAIRS_SAME to R.string.play_pairs_same,
        TextId.PAIRS_QUANTITY to R.string.play_pairs_quantity,
        TextId.PAIRS_SHADOW to R.string.play_pairs_shadow,
        TextId.PAIRS_BELONG to R.string.play_pairs_belong,
        TextId.PAIRS_LETTER to R.string.play_pairs_letter,
        TextId.PAIRS_SUM to R.string.play_pairs_sum,
        TextId.PAIRS_WORD to R.string.play_pairs_word,
        TextId.BELONG_ASK to R.string.play_belong_ask,
        TextId.TAP_CIRCLE to R.string.play_tap_circle,
        TextId.TAP_SQUARE to R.string.play_tap_square,
        TextId.TAP_TRIANGLE to R.string.play_tap_triangle,
        TextId.TAP_RECTANGLE to R.string.play_tap_rectangle,
        TextId.TAP_STAR to R.string.play_tap_star,
        TextId.TAP_HEART to R.string.play_tap_heart,
        TextId.TAP_DIAMOND to R.string.play_tap_diamond,
        TextId.TAP_PENTAGON to R.string.play_tap_pentagon,
        TextId.TAP_HEXAGON to R.string.play_tap_hexagon,
        TextId.TAP_OVAL to R.string.play_tap_oval,
        TextId.SHAPE_SIDES to R.string.play_shape_sides,
        TextId.SHAPE_COUNT to R.string.play_shape_count,
        TextId.SHADOW_ASK to R.string.play_shadow_ask,
        TextId.PIECE_ASK to R.string.play_piece_ask,
        TextId.TAP_RED to R.string.play_tap_red,
        TextId.TAP_BLUE to R.string.play_tap_blue,
        TextId.TAP_YELLOW to R.string.play_tap_yellow,
        TextId.TAP_GREEN to R.string.play_tap_green,
        TextId.TAP_ORANGE to R.string.play_tap_orange,
        TextId.TAP_PURPLE to R.string.play_tap_purple,
        TextId.TAP_PINK to R.string.play_tap_pink,
        TextId.TAP_BROWN to R.string.play_tap_brown,
        TextId.SORT_COLOURS to R.string.play_sort_colours,
        TextId.SORT_SHAPES to R.string.play_sort_shapes,
        TextId.SIZE_BIG to R.string.play_size_big,
        TextId.SIZE_SMALL to R.string.play_size_small,
        TextId.SIZE_ORDER to R.string.play_size_order,
        TextId.PATTERN_GAP to R.string.play_pattern_gap,
        TextId.ODD_LOOK to R.string.play_odd_look,
        TextId.ODD_KIND to R.string.play_odd_kind,
        TextId.CLOCK_READ to R.string.play_clock_read,
        TextId.CLOCK_FIND to R.string.play_clock_find,
        TextId.CLOCK_HOUR_LATER to R.string.play_clock_hour_later,
        TextId.CLOCK_HALF_LATER to R.string.play_clock_half_later,
        TextId.MONEY_TOTAL to R.string.play_money_total,
        TextId.MONEY_ENOUGH to R.string.play_money_enough,
        TextId.MONEY_CHANGE to R.string.play_money_change,
        TextId.STORY_ADD_APPLES to R.string.play_story_add_apples,
        TextId.STORY_ADD_BIRDS to R.string.play_story_add_birds,
        TextId.STORY_ADD_CARS to R.string.play_story_add_cars,
        TextId.STORY_ADD_PAGES to R.string.play_story_add_pages,
        TextId.STORY_SUB_COINS to R.string.play_story_sub_coins,
        TextId.STORY_SUB_CAKES to R.string.play_story_sub_cakes,
        TextId.STORY_SUB_CARDS to R.string.play_story_sub_cards,
        TextId.STORY_SUB_BUS to R.string.play_story_sub_bus,
        TextId.STORY_MUL_BAGS to R.string.play_story_mul_bags,
        TextId.STORY_MUL_FROG to R.string.play_story_mul_frog,
        TextId.STORY_MUL_TABLES to R.string.play_story_mul_tables,
        TextId.STORY_DIV_COOKIES to R.string.play_story_div_cookies,
        TextId.STORY_DIV_TEAMS to R.string.play_story_div_teams,
        TextId.STORY_DIV_FROG to R.string.play_story_div_frog,
        TextId.LETTER_FIND to R.string.play_letter_find,
        TextId.LETTER_SMALL to R.string.play_letter_small,
        TextId.LETTER_FIRST to R.string.play_letter_first,
        TextId.LETTER_FIRST_SAY to R.string.play_letter_first_say,
        TextId.LETTER_HOLE to R.string.play_letter_hole,
        TextId.LETTER_HOLE_SAY to R.string.play_letter_hole_say,
        TextId.LETTER_AFTER to R.string.play_letter_after,
        TextId.WORD_NAME to R.string.play_word_name,
        TextId.WORD_WHERE to R.string.play_word_where,
        TextId.WORD_BUILD to R.string.play_word_build,
        TextId.SYLLABLE_FIRST to R.string.play_syllable_first,
        TextId.SYLLABLE_BUILD to R.string.play_syllable_build,
        TextId.CLAP_COUNT to R.string.play_clap_count,
        TextId.CLAP_MORE to R.string.play_clap_more,
    )

/** [phrase] in the language of these resources, to be spoken. */
internal fun Resources.phrase(phrase: Phrase): String = getString(PHRASES.getValue(phrase.id)).filled(phrase.args)

/** [phrase] in the active language, to be shown. */
@Composable
@ReadOnlyComposable
internal fun phraseText(phrase: Phrase): String = stringResource(PHRASES.getValue(phrase.id)).filled(phrase.args)

/** [points] with the noun in the right number. */
@Composable
@ReadOnlyComposable
internal fun pointsText(points: Int): String =
    if (points == 1) stringResource(R.string.points_one) else stringResource(R.string.points, points)

private fun String.filled(args: List<String>): String =
    args.foldIndexed(this) { index, text, value -> text.replace("%${index + 1}\$s", value) }
