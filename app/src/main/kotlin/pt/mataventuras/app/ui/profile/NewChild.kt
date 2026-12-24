package pt.mataventuras.app.ui.profile

import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot

/** What the child told about themself. */
internal data class NewChild(
    val name: String,
    val age: AgeBand,
    val mascot: Mascot,
)
