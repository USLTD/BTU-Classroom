package ge.usltd.btu_classroom.core.portal

import java.util.Locale
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Exact labels observed in the Georgian and English portal captures.
 * Canonical Georgian interface labels keep cached structures independent of UI locale.
 * Course titles, official values and other user content are never translated here.
 */
internal object PortalMarkup {
  private val whitespace = Regex("\\s+")
  private val aliases = mapOf(
    "faculty" to "ფაკულტეტი",
    "program" to "პროგრამა",
    "number" to "ნომერი",
    "title" to "სათაური",
    "date of calendar" to "თარიღი",
    "answer" to "პასუხი",
    "comment" to "კომენტარი",
    "courses" to "კურსის დასახელება",
    "credits" to "კრედიტი",
    "points" to "ქულა",
    "major programme" to "ძირითადი სპეციალობა",
    "minor programme" to "დამატებითი სპეციალობა",
    "average point" to "საშუალო ქულა",
    "rating" to "რეიტინგი",
    "average point of passed study courses until current semester" to
      "მიმდინარე სემესტრამდე გავლილი სასწავლო კურსების საშუალო ქულა",
    "english level" to "ინგლისური ენის დონე",
    "admitted credits" to "აღიარებული კრედიტები",
  )
  private val emptyNotices = setOf("ინფორმაცია არ მოიძებნა", "information not found")
  private val englishSemester = Regex("(fall|autumn|spring) semester (\\d{4}\\s*[-–]\\s*\\d{4})", RegexOption.IGNORE_CASE)
  private val georgianSemester = Regex("\\d{4}\\s*[-–]\\s*\\d{4} წლის (შემოდგომის|გაზაფხულის|ზაფხულის) სემესტრი")

  fun normalize(value: String): String = value.replace('\u00a0', ' ').replace(whitespace, " ").trim()

  fun label(value: String): String = normalize(value).let { aliases[it.lowercase(Locale.ROOT)] ?: it }

  fun cells(row: Element): List<Element> =
    row.children().filter { it.tagName() == "td" || it.tagName() == "th" }

  fun hasMergedCells(cells: List<Element>): Boolean = cells.any {
    (if (it.hasAttr("colspan")) it.attr("colspan").toIntOrNull() else 1) != 1 ||
      (if (it.hasAttr("rowspan")) it.attr("rowspan").toIntOrNull() else 1) != 1
  }

  fun isExplicitEmpty(document: Document): Boolean {
    val main = document.selectFirst(".col-md-18") ?: return false
    val copy = main.clone().apply { select("script,style,.promo-ads").remove() }
    return copy.select("table").isEmpty() && normalize(copy.text()).lowercase(Locale.ROOT) in emptyNotices
  }

  fun semester(value: String): String? {
    val text = normalize(value)
    if (georgianSemester.matches(text)) return text
    val match = englishSemester.matchEntire(text) ?: return null
    val season = if (match.groupValues[1].equals("spring", true)) "გაზაფხულის" else "შემოდგომის"
    return "${match.groupValues[2]} წლის $season სემესტრი"
  }
}
