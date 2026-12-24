package pt.mataventuras.app.ui.home

import pt.mataventuras.domain.play.PlayCategory

/** Where home leads. */
internal class HomeActions(
    val onCategory: (PlayCategory) -> Unit,
    val onRewards: () -> Unit,
    val onParents: () -> Unit,
    val onSwitch: () -> Unit,
)
