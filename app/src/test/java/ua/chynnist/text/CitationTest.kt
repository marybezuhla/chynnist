package ua.chynnist.text

import io.github.marybezuhla.suvii.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/** Quotes and where they are from, as a lawyer would write it. */
class CitationTest {
    private fun constitution(): Reading {
        val loader = javaClass.classLoader!!
        val html = loader.getResource("screens/constitution.html")!!.readText()
        val toc = loader.getResource("screens/constitution-toc.tsv")!!.readText().lines().filter { it.isNotBlank() }.map {
            val (level, anchor, title) = it.split('\t')
            TocEntry(level.toInt(), anchor, title)
        }
        return Reading("laws/254к/96-вр", "Конституція України", "254к/96-вр", "in_force", "2020-01-01", Body.parse(html), toc, listOf("216"))
    }

    /** A code: the article's heading is a title of its own, then its parts and points. */
    private val code = Reading(
        "laws/322-08", "Кодекс законів про працю України", "322-08", "in_force", "2026-11-04",
        Body.parse(
            "<p id=\"n1\">Стаття 43. Розірвання трудового договору</p>\n" +
                "<p id=\"n2\">Розірвання трудового договору допускається лише за згодою:</p>\n" +
                "<p id=\"n3\">1) профспілки;</p>\n" +
                "<p id=\"n4\">{Частину першу доповнено}</p>\n" +
                "<p id=\"n5\">Виборний орган розглядає подання протягом п'ятнадцяти днів.</p>\n" +
                "<p id=\"n6\">Стаття 44. Вихідна допомога</p>\n" +
                "<p id=\"n7\">При припиненні трудового договору виплачується вихідна допомога.</p>",
        ),
        listOf(TocEntry(3, "n1", "Стаття 43. Розірвання трудового договору"), TocEntry(3, "n6", "Стаття 44. Вихідна допомога")),
        listOf("1", "21"),
    )

    private fun cite(r: Reading, selection: String): String {
        val blocks = Citation.blocksOf(r, selection, r.blocks.indices)
        return Citation.source(r, r.kinds, blocks)
    }

    @Test fun partOfAnArticleOfTheConstitution() {
        val c = constitution()
        assertEquals("Частина друга статті 3 Конституції України", cite(c, "Права і свободи людини"))
        // In the Constitution the heading's paragraph is the first part
        assertEquals("Частина перша статті 3 Конституції України", cite(c, "найвищою соціальною цінністю"))
        assertEquals("Стаття 3 Конституції України", cite(c, "соціальною цінністю.\nПрава і свободи людини"))
        assertEquals("Частина друга статті 2 Конституції України", cite(c, "Україна є унітарною державою."))
    }

    @Test fun partsOfACode() {
        assertEquals("Частина перша статті 43 Кодексу законів про працю України", cite(code, "1) профспілки;"))
        assertEquals("Частина друга статті 43 Кодексу законів про працю України", cite(code, "протягом п'ятнадцяти днів"))
        assertEquals("Стаття 43 Кодексу законів про працю України", cite(code, "Розірвання трудового договору допускається\n1) профспілки;\nВиборний орган"))
        assertEquals("Статті 43 та 44 Кодексу законів про працю України", cite(code, "Виборний орган розглядає\nСтаття 44. Вихідна допомога"))
        assertEquals("Стаття 44 Кодексу законів про працю України", cite(code, "вихідна допомога."))
    }

    @Test fun titlesInTheGenitive() {
        assertEquals("Цивільного процесуального кодексу України", Citation.titleOf("Цивільний процесуальний кодекс України", listOf("1", "21")))
        assertEquals("Житлового кодексу України", Citation.titleOf("Житловий Кодекс України", listOf("21")))
        assertEquals("Кодексу України про адміністративні правопорушення", Citation.titleOf("Кодекс України про адміністративні правопорушення", listOf("21")))
        assertEquals("Кодексу України про надра", Citation.titleOf("Про надра", listOf("21")))
        assertEquals("Закону України «Про освіту»", Citation.titleOf("Про освіту", listOf("1")))
        assertEquals("«Про затвердження Порядку»", Citation.titleOf("Про затвердження Порядку", listOf("2")))
    }

    @Test fun theWholeText() {
        val r = code
        val blocks = Citation.blocksOf(r, "протягом п'ятнадцяти днів", r.blocks.indices)
        assertEquals("n5", Citation.anchor(r, blocks))
        assertEquals(
            "«протягом п'ятнадцяти днів»\n— Частина друга статті 43 Кодексу законів про працю України (редакція від 04.11.2026)\n" +
                "https://zakon.rada.gov.ua/laws/show/322-08#n5",
            Citation.text(" протягом п'ятнадцяти днів ", Citation.source(r, r.kinds, blocks), "редакція від 04.11.2026", "https://zakon.rada.gov.ua/laws/show/322-08#n5"),
        )
    }

    @Test fun outsideAnyArticleTheDocumentIsCited() {
        val r = Reading("laws/1", "Про освіту", null, null, null, Body.parse("<p>Цей Закон визначає засади.</p>"), emptyList(), listOf("1"))
        assertEquals("Закон України «Про освіту»", cite(r, "засади"))
    }
}
