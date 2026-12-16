package ua.chynnist.text

/**
 * A quote from a document, with where it is from in the words a lawyer would write: "Частина друга статті 43
 * Кодексу законів про працю України", then the edition and a link to the same place on the Rada's site.
 *
 * Only the selected text is quoted, exactly as selected. Where it is from is found from the blocks it was
 * selected in: the article (an entry of the contents named "Стаття N") and its parts. A part is a paragraph that
 * starts with a capital letter and is not a point ("1)", "а)") or an editorial note ({…}).
 */
object Citation {
    /** The clipboard's name for a quote from Chynnist: "Erase all data" looks for it. */
    const val CLIP_LABEL = "Chynnist"

    /** What comes before the source on its own line. */
    const val SOURCE_MARK = "— "

    private val ARTICLE = Regex("^Стаття\\s+(\\d+(?:-\\d+)?)")
    private val POINT = Regex("^(\\d+(-\\d+)?|[а-яєіїґa-z])\\)")

    private val PARTS = listOf(
        "перша", "друга", "третя", "четверта", "п'ята", "шоста", "сьома", "восьма", "дев'ята", "десята",
        "одинадцята", "дванадцята", "тринадцята", "чотирнадцята", "п'ятнадцята", "шістнадцята", "сімнадцята",
        "вісімнадцята", "дев'ятнадцята", "двадцята",
    )

    /** "друга"; a part with no word here keeps its number. */
    fun partWord(n: Int): String = PARTS.getOrNull(n - 1) ?: n.toString()

    private fun list(items: List<String>): String =
        if (items.size == 1) items[0] else items.dropLast(1).joinToString(", ") + " та " + items.last()

    /**
     * The document's title as it stands after "статті 5 …" (in the genitive): "Конституції України", "Цивільного
     * кодексу України", "Закону України «Про освіту»". Any other document: its title in quotation marks.
     */
    fun titleOf(title: String, kinds: Collection<String>): String {
        val t = title.trim()
        return when {
            "216" in kinds || t == "Конституція України" -> "Конституції України"
            ("21" in kinds || "124" in kinds) && t.contains("кодекс", ignoreCase = true) -> codeGenitive(t)
            "21" in kinds && t.startsWith("Про ") -> "Кодексу України " + t.replaceFirstChar { it.lowercase() }
            "1" in kinds && t.startsWith("Про ") -> "Закону України «$t»"
            else -> "«$t»"
        }
    }

    /** "Цивільний процесуальний кодекс України" → "Цивільного процесуального кодексу України". */
    private fun codeGenitive(title: String): String {
        val words = title.split(' ')
        val at = words.indexOfFirst { it.equals("кодекс", ignoreCase = true) }
        if (at < 0) return "«$title»"
        return words.mapIndexed { i, w ->
            when {
                i < at && w.endsWith("ий") -> w.dropLast(2) + "ого"
                i < at && w.endsWith("ій") -> w.dropLast(2) + "ього"
                i == at -> (if (i == 0) "Кодексу" else "кодексу")
                else -> w
            }
        }.joinToString(" ")
    }

    private fun isPartStart(para: Para): Boolean {
        val t = para.text.trimStart('"', '“', '«', ' ')
        return !para.note && t.isNotEmpty() && t.first().isUpperCase() && !POINT.containsMatchIn(t) && !t.startsWith("{")
    }

    /**
     * Where [selected] blocks are, as the start of a citation: "Частина друга статті 43", "Стаття 5", "Статті 5 та
     * 6"; null if they are not in an article (then the document itself is cited).
     */
    fun place(reading: Reading, selected: List<Int>, constitution: Boolean): String? {
        if (selected.isEmpty()) return null
        val toc = reading.toc
        // Each article: its number and the blocks from its heading to the next entry of the contents
        data class Article(val number: String, val blocks: IntRange)
        val starts = toc.map { reading.anchorBlock.getValue(it.anchor) }
        val articles = toc.mapIndexedNotNull { i, e ->
            val number = ARTICLE.find(e.title)?.groupValues?.get(1) ?: return@mapIndexedNotNull null
            val end = (starts.drop(i + 1).firstOrNull { it > starts[i] } ?: reading.blocks.size) - 1
            Article(number, starts[i]..end)
        }
        val inArticles = selected.mapNotNull { b -> articles.firstOrNull { b in it.blocks } }.distinct()
        if (inArticles.isEmpty()) return null
        if (inArticles.size > 1) return "Статті " + list(inArticles.map { it.number })
        val article = inArticles.single()
        // The parts of the article. In the Constitution the heading's paragraph is also its first part
        // ("Стаття 3. Людина, її життя…"); in codes and laws the heading is only a title.
        val first = if (constitution) article.blocks.first else article.blocks.first + 1
        val partOf = HashMap<Int, Int>()
        var part = 0
        for (b in first..article.blocks.last) {
            val block = reading.blocks.getOrNull(b) ?: continue
            if (block is Block.Text && isPartStart(block.para)) part++
            if (part > 0) partOf[b] = part
        }
        val parts = selected.mapNotNull { partOf[it] }.distinct().sorted()
        val whole = parts.isEmpty() || part <= 1 || parts.size == part
        return if (whole) {
            "Стаття ${article.number}"
        } else {
            (if (parts.size == 1) "Частина " else "Частини ") + list(parts.map { partWord(it) }) + " статті ${article.number}"
        }
    }

    /**
     * The line under the quote: "Частина друга статті 43 Кодексу законів про працю України", or only the document
     * ("Закон України «Про освіту»" as a title, in the nominative) when no article is known.
     */
    fun source(reading: Reading, kinds: Collection<String>, selected: List<Int>): String {
        val constitution = "216" in kinds || reading.title.trim() == "Конституція України"
        val where = place(reading, selected, constitution)
        return if (where != null) "$where ${titleOf(reading.title, kinds)}" else nominative(reading.title, kinds)
    }

    private fun nominative(title: String, kinds: Collection<String>): String {
        val t = title.trim()
        return when {
            "1" in kinds && t.startsWith("Про ") -> "Закон України «$t»"
            "21" in kinds && t.startsWith("Про ") -> "Кодекс України " + t.replaceFirstChar { it.lowercase() }
            else -> t
        }
    }

    /** The anchor nearest the start of [selected]: where the link leads. */
    fun anchor(reading: Reading, selected: List<Int>): String? {
        val first = selected.minOrNull() ?: return null
        for (b in first downTo 0) reading.blocks[b].anchors.firstOrNull()?.let { return it }
        return null
    }

    /**
     * The whole text to copy or send: the quote in quotation marks, the source with the edition, and the link.
     * [edition] is already in words ("редакція від 04.11.2026"); [link] may be null.
     */
    fun text(quote: String, source: String, edition: String?, link: String?): String = buildString {
        append('«').append(quote.trim()).append('»').append('\n')
        append(SOURCE_MARK).append(source)
        if (edition != null) append(" (").append(edition).append(')')
        if (link != null) append('\n').append(link)
    }

    /**
     * The blocks [selection] was taken from, looked for in [near] first (the blocks on screen): each line of the
     * selection is matched to a block whose text holds it. Empty if none is found.
     */
    fun blocksOf(reading: Reading, selection: String, near: IntRange): List<Int> {
        val lines = selection.lines().map { it.trim() }.filter { it.length >= 2 }
        if (lines.isEmpty()) return emptyList()
        fun textOf(i: Int): String = when (val b = reading.blocks[i]) {
            is Block.Text -> b.para.text
            is Block.Table -> b.rows.joinToString("\n") { row -> row.joinToString("\n") { c -> c.paras.joinToString("\n") { it.text } } }
            is Block.Rule -> ""
        }
        val range = near.first.coerceAtLeast(0)..near.last.coerceAtMost(reading.blocks.size - 1)
        val found = sortedSetOf<Int>()
        for (line in lines) {
            val at = range.firstOrNull { textOf(it).contains(line) && it !in found }
                ?: range.firstOrNull { textOf(it).contains(line) }
            if (at != null) found += at
        }
        return found.toList()
    }
}
