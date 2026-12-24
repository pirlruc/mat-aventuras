package pt.mataventuras.domain.play

/**
 * Picture words for each pack, one per line: the picture, then the word with a
 * dot between its syllables. A language that joins sounds in speech lists only
 * words whose spoken and written syllables agree, because children clap them.
 */
internal object WordPacks {
    private val packs: Map<PlayLanguage, List<PlayWord>> by lazy {
        mapOf(
            PlayLanguage.PT_PT to parse(PORTUGUESE + PORTUGAL_ONLY),
            PlayLanguage.PT_BR to parse(PORTUGUESE + BRAZIL_ONLY),
            PlayLanguage.EN to parse(ENGLISH),
            PlayLanguage.ES to parse(SPANISH),
            PlayLanguage.FR to parse(FRENCH),
        )
    }

    fun of(language: PlayLanguage): List<PlayWord> = packs.getValue(language)

    private fun parse(lines: String): List<PlayWord> =
        lines.trim().lines().map { line ->
            val (picture, word) = line.trim().split(' ')
            PlayWord(picture, word.split('.'))
        }

    private const val PORTUGUESE = """
        🐱 ga.to
        🐮 va.ca
        🐷 por.co
        🐴 ca.va.lo
        🐰 co.e.lho
        🦁 le.ão
        🐻 ur.so
        🐭 ra.to
        🐸 sa.po
        🦆 pa.to
        🐝 a.be.lha
        🦋 bor.bo.le.ta
        🐢 tar.ta.ru.ga
        🐟 pei.xe
        🐘 e.le.fan.te
        🐒 ma.ca.co
        🦒 gi.ra.fa
        🦓 ze.bra
        🐙 pol.vo
        🍎 ma.çã
        🍌 ba.na.na
        🍐 pe.ra
        🍊 la.ran.ja
        🍓 mo.ran.go
        🍇 u.va
        🍋 li.mão
        🥕 ce.nou.ra
        🍅 to.ma.te
        🧀 quei.jo
        🍞 pão
        🥚 o.vo
        🎂 bo.lo
        🏠 ca.sa
        🚪 por.ta
        🔑 cha.ve
        📖 li.vro
        ⚽ bo.la
        🚗 car.ro
        🚲 bi.ci.cle.ta
        🌞 sol
        🌙 lu.a
        ⭐ es.tre.la
        🌳 ár.vo.re
        🌸 flor
        👟 sa.pa.to
        🎩 cha.péu
        ✋ mão
        🦷 den.te
        💧 á.gua
        🥁 tam.bor
        🎈 ba.lão"""

    private const val PORTUGAL_ONLY = """
        🐶 cão
        🚂 com.boi.o
        🍦 ge.la.do
        🍍 a.na.nás"""

    private const val BRAZIL_ONLY = """
        🐶 ca.chor.ro
        🚂 trem
        🍦 sor.ve.te
        🍍 a.ba.ca.xi"""

    private const val ENGLISH = """
        🐱 cat
        🐶 dog
        🐮 cow
        🐷 pig
        🐴 horse
        🐰 rab.bit
        🦁 li.on
        🐻 bear
        🐭 mouse
        🐸 frog
        🦆 duck
        🐝 bee
        🦋 but.ter.fly
        🐢 tur.tle
        🐟 fish
        🐘 el.e.phant
        🐒 mon.key
        🦒 gi.raffe
        🦓 ze.bra
        🐙 oc.to.pus
        🍎 ap.ple
        🍌 ba.na.na
        🍐 pear
        🍓 straw.ber.ry
        🍇 grape
        🍋 lem.on
        🍉 wa.ter.mel.on
        🥕 car.rot
        🍅 to.ma.to
        🍞 bread
        🥚 egg
        🎂 cake
        🏠 house
        🚪 door
        🔑 key
        📖 book
        ✏️ pen.cil
        ⚽ ball
        🚗 car
        🌞 sun
        🌙 moon
        ⭐ star
        🌳 tree
        🌸 flow.er
        👟 shoe
        🎩 hat
        ✋ hand
        🦷 tooth
        💧 wa.ter
        🥁 drum
        🎈 bal.loon
        🚂 train
        🤖 ro.bot"""

    private const val SPANISH = """
        🐱 ga.to
        🐶 pe.rro
        🐮 va.ca
        🐷 cer.do
        🐴 ca.ba.llo
        🐰 co.ne.jo
        🦁 le.ón
        🐻 o.so
        🐭 ra.tón
        🐸 ra.na
        🦆 pa.to
        🐝 a.be.ja
        🦋 ma.ri.po.sa
        🐢 tor.tu.ga
        🐟 pez
        🐘 e.le.fan.te
        🐒 mo.no
        🦒 ji.ra.fa
        🦓 ce.bra
        🐙 pul.po
        🍎 man.za.na
        🍌 plá.ta.no
        🍐 pe.ra
        🍊 na.ran.ja
        🍓 fre.sa
        🍇 u.va
        🍋 li.món
        🍉 san.dí.a
        🥕 za.na.ho.ria
        🍅 to.ma.te
        🧀 que.so
        🍞 pan
        🥚 hue.vo
        🏠 ca.sa
        🚪 puer.ta
        🔑 lla.ve
        📖 li.bro
        ✏️ lá.piz
        ⚽ ba.lón
        🚗 co.che
        🚲 bi.ci.cle.ta
        🌞 sol
        🌙 lu.na
        ⭐ es.tre.lla
        🌳 ár.bol
        🌸 flor
        👟 za.pa.to
        🎩 som.bre.ro
        ✋ ma.no
        🦷 dien.te
        💧 a.gua
        🥁 tam.bor
        🎈 glo.bo
        🚂 tren
        🍦 he.la.do"""

    private const val FRENCH = """
        🐱 chat
        🐶 chien
        🐷 co.chon
        🐴 che.val
        🐰 la.pin
        🐻 ours
        🐭 sou.ris
        🦆 ca.nard
        🦋 pa.pi.llon
        🐟 pois.son
        🐘 é.lé.phant
        🐺 loup
        🦊 re.nard
        🐑 mou.ton
        🐬 dau.phin
        🦉 hi.bou
        🐍 ser.pent
        🦘 kan.gou.rou
        🐧 pin.gouin
        🦜 per.ro.quet
        🐌 es.car.got
        🍋 ci.tron
        🍍 a.na.nas
        🍇 rai.sin
        🍈 me.lon
        🥝 ki.wi
        🥑 a.vo.cat
        🥦 bro.co.li
        🍄 cham.pi.gnon
        🍞 pain
        🥚 œuf
        🎂 gâ.teau
        🏠 mai.son
        🏰 châ.teau
        🛏️ lit
        🔑 clé
        ✏️ cra.yon
        ⚽ bal.lon
        🚲 vé.lo
        ⛵ ba.teau
        🚂 train
        🌞 so.leil
        🎄 sa.pin
        🌸 fleur
        🎩 cha.peau
        👖 pan.ta.lon
        ✋ main
        🦷 dent
        💧 eau
        🥁 tam.bour
        🎁 ca.deau
        🤖 ro.bot
        ☂️ pa.ra.pluie"""
}
