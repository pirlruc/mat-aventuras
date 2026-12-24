package pt.mataventuras.app.prize

/**
 * What a prize tells its host. [onPlay] comes each time the game starts or goes on, never
 * from the intro card. [onWon] comes with the win card and [onFinished] when the child leaves it.
 */
internal class PrizeCallbacks(
    val speak: (String) -> Unit = {},
    val onPlay: () -> Unit = {},
    val onWon: () -> Unit = {},
    val onExit: () -> Unit = {},
    val onFinished: () -> Unit = {},
)
