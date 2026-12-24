package pt.mataventuras.app.ui.art

import androidx.compose.ui.graphics.Color
import pt.mataventuras.domain.play.Paint

/** The colours a child names. They stay the same by day and by night. */
internal val PAINT_COLOURS: Map<Paint, Color> =
    mapOf(
        Paint.RED to Color(0xFFE0322E),
        Paint.BLUE to Color(0xFF2F6FE0),
        Paint.YELLOW to Color(0xFFFFCC1F),
        Paint.GREEN to Color(0xFF2FA04A),
        Paint.ORANGE to Color(0xFFF77F1B),
        Paint.PURPLE to Color(0xFF8549C9),
        Paint.PINK to Color(0xFFF58CB8),
        Paint.BROWN to Color(0xFF84543A),
    )
