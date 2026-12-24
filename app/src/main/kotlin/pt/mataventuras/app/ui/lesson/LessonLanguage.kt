package pt.mataventuras.app.ui.lesson

import android.content.res.Resources
import pt.mataventuras.domain.play.PlayLanguage

/** The words that match the texts on the screen. */
internal fun Resources.playLanguage(): PlayLanguage = PlayLanguage.of(configuration.locales[0].toLanguageTag())
