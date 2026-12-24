package pt.mataventuras.app.ui.profile

import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot

/** What the child told about themself. The name of their [friend] is used when they typed none. */
internal data class NewChild(
    val name: String,
    val age: AgeBand,
    val mascot: Mascot,
    val friend: String,
)
