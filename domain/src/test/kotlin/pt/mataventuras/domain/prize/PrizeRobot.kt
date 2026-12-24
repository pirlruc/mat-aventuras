package pt.mataventuras.domain.prize

/** Plays any prize the right way, one move at a time. */
internal object PrizeRobot {
    fun move(board: PrizeBoard): PrizeMove =
        when (board) {
            is BalloonBoard -> PrizeMove.Choose(board.round.labels.indexOf(board.round.target))
            is FishBoard -> PrizeMove.Choose(board.target)
            is ColourBoard -> paint(board)
            is BubbleBoard -> PrizeMove.Choose(board.next)
            is SnakeBoard -> PrizeMove.Steer(steer(board))
            is BreakoutBoard -> PrizeMove.SlideTo(board.ball.x)
            is TowerBoard -> PrizeMove.Choose(board.answers.indexOf(board.visitors[board.front].sum.result))
            is RunnerBoard -> PrizeMove.Choose(board.right)
        }

    private fun paint(board: ColourBoard): PrizeMove =
        if (board.held == board.colour) {
            PrizeMove.Paint(board.part)
        } else {
            PrizeMove.Choose(board.pots.indexOf(board.colour))
        }

    /** The first step of the shortest way to the right apple that misses the wrong ones. */
    fun steer(board: SnakeBoard): PrizeDirection {
        val apple = board.apples[board.round.correct] ?: return board.heading
        val seen = (board.apples - board.round.correct).values.toMutableSet()
        seen += board.body.take(2)
        var ways = step(board.body.first(), seen)
        while (ways.isNotEmpty()) {
            ways.firstOrNull { it.second == apple }?.let { return it.first }
            ways = ways.flatMap { (way, cell) -> step(cell, seen).map { way to it.second } }
        }
        return board.heading
    }

    private fun step(
        from: SnakeCell,
        seen: MutableSet<SnakeCell>,
    ): List<Pair<PrizeDirection, SnakeCell>> =
        PrizeDirection.entries
            .map { it to SnakeCell(from.column + it.dx, from.row + it.dy) }
            .filter { (_, cell) -> SnakeBoard.inside(cell) && seen.add(cell) }

    /** Presses play and counts in. */
    fun begin(session: PrizeSession) {
        session.onEvent(PrizeUiEvent.Start)
        while (session.state.value.phase != PrizePhase.PLAYING) session.onEvent(PrizeUiEvent.Tick(50))
    }

    /** Ticks and plays until the win card. Returns the number of ticks. */
    fun playToTheEnd(
        session: PrizeSession,
        mostTicks: Int = 12_000,
    ): Int {
        begin(session)
        var ticks = 0
        while (session.state.value.phase != PrizePhase.WON && ticks < mostTicks) {
            session.onEvent(move(session.state.value.board))
            session.onEvent(PrizeUiEvent.Tick(50))
            ticks += 1
        }
        return ticks
    }
}
