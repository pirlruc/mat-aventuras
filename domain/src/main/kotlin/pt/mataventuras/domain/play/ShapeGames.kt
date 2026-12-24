package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Shapes, shadows, colours, and sizes. */
internal object ShapeGames {
    fun findShape(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val faces = deal.shapes(4)
        val answer = faces.first()
        return Exercise(
            skill = skill,
            game = GameType.FIND_SHAPE,
            key = "${answer.shape}${answer.paint}",
            prompt = Phrase(TextId.valueOf("TAP_${answer.shape.name}")),
            play = deal.choice(answer, faces.drop(1)),
        )
    }

    fun countSides(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val shape = deal.pick(GeometricShape.entries.filter { (it.sides ?: 0) > 0 })
        val paint = deal.pick(Paint.entries)
        return Exercise(
            skill = skill,
            game = GameType.COUNT_SIDES,
            key = "$shape$paint",
            prompt = Phrase(TextId.SHAPE_SIDES),
            play = deal.numbers(requireNotNull(shape.sides), 3..6),
            scene = Scene.Big(Face.Shape(shape, paint)),
        )
    }

    fun countShapes(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val columns = if (deal.young) 4 else 5
        val size = columns * (2 + deal.level / 2)
        val target = deal.pick(GeometricShape.entries)
        val count = deal.roll(2..size / 2)
        val others = GeometricShape.entries - target
        val cells =
            deal.mix(
                List(size) { Face.Shape(if (it < count) target else deal.pick(others), deal.pick(Paint.entries)) },
            )
        return Exercise(
            skill = skill,
            game = GameType.COUNT_SHAPES,
            key = "$target$count/$size",
            prompt = Phrase(TextId.SHAPE_COUNT),
            play = deal.numbers(count, 1..size),
            scene = Scene.Search(Face.Shape(target, shadow = true), cells, columns),
        )
    }

    /** Older children also have to turn the shape in their head. */
    fun shadow(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val faces = deal.some(GeometricShape.entries, 4)
        val paint = deal.pick(Paint.entries)
        val turn = if (deal.young) 0 else deal.pick(listOf(0, 45, 90, 135))
        val answer = Face.Shape(faces.first(), shadow = true)
        return Exercise(
            skill = skill,
            game = GameType.SHADOW,
            key = "${faces.first()}$paint$turn",
            prompt = Phrase(TextId.SHADOW_ASK),
            play = deal.choice(answer, faces.drop(1).map { Face.Shape(it, shadow = true) }),
            scene = Scene.Big(Face.Shape(faces.first(), paint, turn = turn)),
        )
    }

    /** The missing piece of a mosaic whose colours and shapes follow the rows and columns. */
    fun piece(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val shapes = deal.some(GeometricShape.entries, 3)
        val paints = deal.some(Paint.entries, 3)
        val hole = deal.roll(0..8)

        fun at(cell: Int) = Face.Shape(shapes[cell % 3], paints[cell / 3])
        val answer = at(hole)
        val wrong =
            listOf(
                answer.copy(shape = shapes[(hole + 1) % 3]),
                answer.copy(paint = paints[(hole / 3 + 1) % 3]),
                Face.Shape(shapes[(hole + 1) % 3], paints[(hole / 3 + 1) % 3]),
            )
        return Exercise(
            skill = skill,
            game = GameType.PIECE,
            key = "$shapes$paints$hole",
            prompt = Phrase(TextId.PIECE_ASK),
            play = deal.choice(answer, wrong),
            scene = Scene.Grid(List(9) { if (it == hole) null else at(it) }, 3),
        )
    }

    fun findColour(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val faces = deal.shapes(4)
        val answer = faces.first()
        return Exercise(
            skill = skill,
            game = GameType.FIND_COLOUR,
            key = "${answer.paint}${answer.shape}",
            prompt = Phrase(TextId.valueOf("TAP_${answer.paint.name}")),
            play = deal.choice(answer, faces.drop(1)),
        )
    }

    fun sortColours(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val paints = deal.some(Paint.entries, 2 + deal.level / 3)
        val home = homes(deal, paints.size)
        val items = home.map { Face.Shape(deal.pick(GeometricShape.entries), paints[it]) }
        return Exercise(
            skill = skill,
            game = GameType.SORT_COLOURS,
            key = "$paints$home",
            prompt = Phrase(TextId.SORT_COLOURS),
            play = Play.Sort(paints.map { Face.Swatch(it) }, items, home),
        )
    }

    fun sortShapes(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val shapes = deal.some(GeometricShape.entries, 2 + deal.level / 3)
        val home = homes(deal, shapes.size)
        val items = home.map { Face.Shape(shapes[it], deal.pick(Paint.entries)) }
        return Exercise(
            skill = skill,
            game = GameType.SORT_SHAPES,
            key = "$shapes$home",
            prompt = Phrase(TextId.SORT_SHAPES),
            play = Play.Sort(shapes.map { Face.Shape(it, shadow = true) }, items, home),
        )
    }

    /** A basket for each item. No basket stays empty. */
    private fun homes(
        deal: Deal,
        baskets: Int,
    ): List<Int> = deal.mix(List(SORTED) { if (it < baskets) it else deal.roll(0 until baskets) })

    fun pickSize(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val picture = deal.pick(COUNTABLE)
        val sizes = if (deal.level < 2) listOf(0.4f, 0.65f, 1f) else listOf(0.4f, 0.55f, 0.75f, 1f)
        val big = deal.coin()
        val answer = if (big) sizes.last() else sizes.first()
        return Exercise(
            skill = skill,
            game = GameType.PICK_SIZE,
            key = "$picture$big",
            prompt = Phrase(if (big) TextId.SIZE_BIG else TextId.SIZE_SMALL),
            play = deal.choice(Face.Picture(picture, answer), (sizes - answer).map { Face.Picture(picture, it) }),
        )
    }

    fun orderSizes(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val picture = deal.pick(COUNTABLE)
        val sizes = if (deal.level < 2) listOf(0.4f, 0.65f, 1f) else listOf(0.4f, 0.55f, 0.75f, 1f)
        val order = sizes.map { Face.Picture(picture, it) }
        return Exercise(
            skill = skill,
            game = GameType.ORDER_SIZES,
            key = "$picture${sizes.size}",
            prompt = Phrase(TextId.SIZE_ORDER),
            play = Play.Order(deal.mix(order), order),
        )
    }

    private const val SORTED = 5
}
